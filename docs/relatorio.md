# Relatório Técnico — Tema 2: OAuth2 e JWT na Prática

**Disciplina:** Tópicos Especiais em Sistemas para Internet III (ITE005) — Fatec Jales  
**Avaliação:** A2 — Seminários Técnicos e Estudo de Caso (Metodologia Jigsaw)  
**Contexto:** SocialConnect API  

---

## 1. Introdução e Conexão com a SocialConnect API

A **SocialConnect API** gerencia entidades altamente sensíveis de assistência social: **Beneficiários** (que incluem CPF, endereço, telefone e descrição detalhada da situação de vulnerabilidade socioeconômica), **Doadores**, **Doações** e **Produtos**.

Antes deste estudo de caso, todos os endpoints da API estavam abertos publicamente: qualquer cliente HTTP podia listar CPFs de famílias vulneráveis ou executar um `DELETE /api/v1/beneficiarios/{id}` sem qualquer identificação ou rastreabilidade — configurando falhas críticas segundo a **LGPD (Lei Geral de Proteção de Dados - Lei nº 13.709/2018)** e o **OWASP API Security Top 10** (`API1:2023 Broken Object Level Authorization`, `API2:2023 Broken Authentication` e `API5:2023 Broken Function Level Authorization`).

Neste trabalho, investigamos e implementamos uma arquitetura de autenticação e autorização baseada em **OAuth2 Resource Server** e **JSON Web Tokens (JWT)** com **Spring Security 7 / Spring Boot 4**, integrando:
1. Emissão de **Access Tokens JWT** de curta duração e **Refresh Tokens** opacos persistidos.
2. Controle de acesso granular em nível de método com `@PreAuthorize` (RBAC — *Role-Based Access Control*).
3. **Refresh Token Rotation** com detecção automática de reuso (*Replay Attack Detection*) e revogação em banco de dados.

---

## 2. Investigação Técnica

### 2.1. OAuth2 vs. JWT: Papel de Cada Tecnologia

Uma confusão frequente no mercado é tratar OAuth2 e JWT como sinônimos ou concorrentes. Na realidade:
- **OAuth 2.0 (RFC 6749 / RFC 6750)** é um **framework/protocolo de autorização** que define *fluxos* e *papéis* (*Resource Owner*, *Client*, *Authorization Server*, *Resource Server*) para emissão e apresentação de tokens de acesso (`Bearer Tokens`).
- **JWT (JSON Web Token — RFC 7519)** é um **formato de token autocontido** composto por três partes codificadas em Base64URL separadas por ponto (`Header.Payload.Signature`).

```mermaid
flowchart LR
    subgraph JWT["Estrutura de um Access Token JWT (RFC 7519)"]
        H["Header\n{\n  'alg': 'HS256',\n  'typ': 'JWT'\n}"]
        P["Payload (Claims)\n{\n  'iss': 'https://socialconnect.api',\n  'sub': 'admin@socialconnect.org',\n  'roles': ['ADMIN'],\n  'exp': 1763938500\n}"]
        S["Signature\nHMACSHA256(\n  base64Url(Header) + '.' +\n  base64Url(Payload),\n  secret_key\n)"]
    end
    H --> P --> S
```

- **Importante:** O payload do JWT é apenas **codificado** em Base64URL (não é criptografado em um JWS). Qualquer pessoa pode decodificá-lo e ler os *claims*, mas ninguém consegue **alterar** os *claims* (por exemplo, trocar `"VOLUNTARIO"` por `"ADMIN"`) sem invalidar a assinatura criptográfica! Por isso, **nunca se deve colocar senhas ou dados sigilosos (como situação de vulnerabilidade ou dados bancários) dentro do payload do JWT**.

---

### 2.2. Fluxo de Tokens: Access Token vs. Refresh Token

Se um Access Token JWT é *stateless* (o servidor valida apenas a assinatura e a data de expiração sem consultar o banco a cada requisição), surge um dilema clássico:
- Se o Access Token durar **muito tempo** (ex.: 30 dias) e for roubado, o atacante terá acesso prolongado e o servidor não saberá que ele foi revogado sem abrir mão da natureza *stateless*.
- Se o Access Token durar **pouco tempo** (ex.: 15 minutos), o usuário seria forçado a digitar e-mail e senha a cada 15 minutos.

A solução padrão do OAuth 2.0 é combinar **dois tokens com naturezas complementares**:

| Característica | Access Token (JWT) | Refresh Token (Opaco + Persistido) |
|----------------|--------------------|------------------------------------|
| **Finalidade** | Acessar endpoints protegidos (`/api/v1/beneficiarios`) | Obter um novo par de tokens em `/api/v1/auth/refresh` |
| **Formato** | JWT assinado (`HS256` ou `RS256`) | String aleatória criptograficamente segura (`UUID + SecureRandom`) |
| **Tempo de Vida (TTL)** | Curto (**15 minutos** = 900s na SocialConnect) | Longo (**7 dias** = 604.800s na SocialConnect) |
| **Validação** | *Stateless* em memória (assinatura + `exp`) | *Stateful* no banco de dados (`tabela refresh_tokens`) |
| **Tráfego na Rede** | Enviado em **toda** requisição (`Authorization: Bearer`) | Enviado **apenas** ao endpoint `/api/v1/auth/refresh` ou `/logout` |

```mermaid
sequenceDiagram
    autonumber
    actor U as Usuário / Front-end
    participant A as AuthController (/api/v1/auth)
    participant R as Resource Server (/api/v1/beneficiarios)
    participant DB as Banco de Dados (H2 / PostgreSQL)

    U->>A: POST /api/v1/auth/login (email, senha)
    A->>DB: Busca usuário + valida hash BCrypt
    A->>DB: Persiste RefreshToken (TTL 7 dias, revogado=false)
    A-->>U: 200 OK { accessToken (JWT 15min), refreshToken }

    U->>R: DELETE /api/v1/beneficiarios/1 (Authorization: Bearer <JWT>)
    Note over R: Valida assinatura HS256, exp e claim roles=['ADMIN']\nSEM consultar o banco para autenticação!
    R->>DB: Exclui beneficiário ID 1
    R-->>U: 204 No Content

    Note over U,A: Após 15 minutos (Access Token expira)
    U->>A: POST /api/v1/auth/refresh { refreshToken }
    A->>DB: Verifica se refreshToken existe, não expirou e revogado=false
    A->>DB: Marca refreshToken antigo como revogado=true e salva NOVO refreshToken
    A-->>U: 200 OK { novoAccessToken, novoRefreshToken }
```

---

### 2.3. Como Implementar OAuth2 Resource Server com Spring Security

No Spring Security moderno (Spring Security 6/7 e Spring Boot 3/4), em vez de adicionar bibliotecas externas não oficiais (`jjwt` antigo) e criar filtros `OncePerRequestFilter` manuais propensos a falhas, utilizamos o módulo oficial **`spring-boot-starter-oauth2-resource-server`** (baseado no **Nimbus JOSE + JWT**):

1. **`SecurityFilterChain` (`SecurityConfig.java`)**:
   - Desabilita sessões HTTP (`SessionCreationPolicy.STATELESS`).
   - Configura `.oauth2ResourceServer(oauth2 -> oauth2.jwt(...))`.
   - Personaliza `AuthenticationEntryPoint` (`401 Unauthorized`) e `AccessDeniedHandler` (`403 Forbidden`) para retornar o padrão **Problem Details (RFC 7807)** adotado na SocialConnect API.
2. **`JwtEncoder` e `JwtDecoder`**:
   - `NimbusJwtEncoder` assina tokens com chave simétrica `HmacSHA256` (ou par de chaves RSA em arquiteturas distribuídas).
   - `NimbusJwtDecoder` valida assinatura, algoritmo e janela temporal (`exp`, `nbf`).
3. **`JwtAuthenticationConverter`**:
   - Extrai o claim `"roles"` do JWT e converte cada item para `ROLE_<PERFIL>` (`ROLE_ADMIN`, `ROLE_COORDENADOR`, `ROLE_VOLUNTARIO`).
4. **`@EnableMethodSecurity` e `@PreAuthorize`**:
   - Permite declarar regras expressivas diretamente nos métodos dos controllers:
     - `@PreAuthorize("hasAnyRole('ADMIN', 'COORDENADOR', 'VOLUNTARIO')")` em `GET` e `POST`
     - `@PreAuthorize("hasAnyRole('ADMIN', 'COORDENADOR')")` em `PUT` e `PATCH`
     - `@PreAuthorize("hasRole('ADMIN')")` no `DELETE /api/v1/beneficiarios/{id}`

---

### 2.4. Armazenamento Seguro de Tokens no Front-end

Onde o Front-end (React / Mobile) da SocialConnect deve guardar os tokens recebidos no login?

| Estratégia de Armazenamento | Vulnerável a XSS? | Vulnerável a CSRF? | Persiste ao dar F5? | Recomendação Técnica |
|-----------------------------|-------------------|--------------------|---------------------|----------------------|
| `localStorage` / `sessionStorage` | **SIM (Alto Risco)** — qualquer script injetado lê `localStorage.getItem('token')` | Não | Sim | **Evitar em produção para tokens sensíveis** (especialmente Refresh Tokens). |
| **Memória da Aplicação** (Variável React State / Context) | **Não** para leitura direta de storage | Não | Não (perde ao recarregar a aba) | **Excelente para o Access Token** (de curta duração). |
| **Cookie `HttpOnly; Secure; SameSite=Strict`** | **Não** — JavaScript (`document.cookie`) não consegue ler o cookie | Mitigado com `SameSite=Strict/Lax` + CORS restrito | Sim | **Padrão Ouro para o Refresh Token**. |

> **Arquitetura Recomendada para a SocialConnect (Front-end React + API):**
> Manter o **Access Token em memória** (no estado do cliente HTTP Axios/Fetch) e armazenar o **Refresh Token em um Cookie `HttpOnly`, `Secure` e `SameSite=Strict`**. Quando o usuário recarrega a página (`F5`), o Front-end chama silenciosamente `/api/v1/auth/refresh` para obter um novo Access Token em memória.

---

### 2.5. Revogação de Tokens e Refresh Token Rotation

Como revogar o acesso de um usuário se o JWT é *stateless*? Existem três estratégias complementares:

1. **Access Token de Curta Duração + Revogação do Refresh Token no Banco (Implementado no Mini-Lab)**:
   - O Access Token expira em poucos minutos (15 min) e o Refresh Token é armazenado na tabela `refresh_tokens` com a flag `revogado`.
   - No logout (`POST /api/v1/auth/logout`), o Refresh Token é marcado como `revogado = true`.
2. **Refresh Token Rotation com Detecção de Reuso / Replay (Implementado no Mini-Lab)**:
   - Conforme a *OAuth 2.0 Security Best Current Practice (RFC 9700)*, cada vez que um Refresh Token é usado em `/api/v1/auth/refresh`, ele é **imediatamente invalidado** e substituído por um novo.
   - **Detecção de Roubo:** Se um atacante roubar um Refresh Token e tentar usá-lo depois que o usuário legítimo já o rotacionou (ou vice-versa), o servidor detecta uma tentativa de uso de um token com `revogado = true`. Nesse instante, o `RefreshTokenService` **revoga automaticamente todos os Refresh Tokens ativos daquele usuário** (`revogarTodosDoUsuario`), forçando novo login e bloqueando o invasor!
3. **Denylist / Blocklist em Cache Distribuído (Redis) por `jti` (JWT ID)**:
   - Para cenários onde mesmo os 15 minutos restantes do Access Token precisam ser cortados instantaneamente (ex.: demissão imediata de um operador), armazena-se o claim `jti` do Access Token no Redis com TTL igual ao tempo restante até o `exp` do token.

---

## 3. Guia para a Dinâmica Jigsaw e Debate Técnico

### 3.1. Resumo de 5 Minutos para os Grupos Mistos (Fase 2 do Jigsaw)

Use este roteiro de 4 pontos para ensinar seu tema aos colegas dos outros grupos em 5 a 7 minutos:
1. **O Problema na SocialConnect (1 min):** Sem autenticação, qualquer pessoa na internet podia apagar beneficiários (`DELETE /api/v1/beneficiarios/{id}`) ou vazar CPFs e situações de vulnerabilidade (violação da LGPD).
2. **A Dupla Access Token + Refresh Token (1,5 min):** O Access Token é um **crachá digital temporário (JWT de 15 min)** que o servidor valida instantaneamente pela assinatura criptográfica sem ir ao banco. O Refresh Token é o **passaporte guardado no banco (7 dias)** usado apenas para trocar por um crachá novo quando o de 15 min vence.
3. **Rotação e Detecção de Roubo (1,5 min):** Mostre que nosso Refresh Token é de **uso único**. Se alguém tentar usar um Refresh Token já usado (ataque de replay), nossa API percebe a fraude e derruba todas as sessões do usuário na hora.
4. **Autorização por Papel com `@PreAuthorize` (1 min):** Mostre no `BeneficiarioController` como 1 linha (`@PreAuthorize("hasRole('ADMIN')")`) garante que um `VOLUNTARIO` possa cadastrar uma família (`201 Created`), mas receba `403 Forbidden` se tentar apagá-la.

---

### 3.2. Perguntas Provocativas para o Debate Coletivo (Fase 3)

#### Perguntas que nosso grupo pode fazer para provocar a turma:
1. *"Se o JWT é assinado criptograficamente, por que não podemos colocar o CPF ou a senha do usuário dentro do payload do JWT?"*
   - **Resposta esperada:** Porque o JWT padrão (JWS) é apenas **assinado** (garante integridade e autenticidade), e não **criptografado** (JWE). O payload está apenas em Base64URL e pode ser lido por qualquer pessoa que intercepte o token.
2. *"Em qual cenário vocês NÃO usariam JWT stateless e prefeririam sessões tradicionais no servidor?"*
   - **Resposta esperada:** Aplicações monolíticas renderizadas no servidor (SSR tradicional) ou sistemas bancários/governamentais que exigem revogação instantânea de 100% das requisições sem tolerância de janela de expiração e sem querer manter uma blocklist em Redis.
3. *"Conexão com o Tema 1 (Swagger), Tema 9 (Testcontainers/Redis) e Tema 10 (OWASP Top 10): Como nossos temas se conectam?"*
   - **Conexão:**
     - **Tema 1 (Swagger):** Configuramos `@SecurityScheme(type = HTTP, scheme = "bearer", bearerFormat = "JWT")` para habilitar o cadeado `Authorize` no Swagger UI.
     - **Tema 9 (Redis/Testcontainers):** O Redis é a ferramenta ideal para implementar uma *Denylist* de `jti` de Access Tokens com TTL automático.
     - **Tema 10 (OWASP API Top 10):** Nossa implementação mitiga diretamente `API2:2023 Broken Authentication` e `API5:2023 Broken Function Level Authorization`.

#### Respostas preparadas para perguntas difíceis do professor ou da turma:
- **Pergunta:** *"Qual a principal desvantagem do JWT stateless?"*
  - **Resposta:** A impossibilidade de revogar um Access Token já emitido antes do seu tempo de expiração (`exp`) sem introduzir estado no servidor (como uma blocklist no Redis). Por isso adotamos Access Tokens curtos (15 min) combinados com Refresh Token Rotation no banco.
- **Pergunta:** *"Qual a diferença entre `401 Unauthorized` e `403 Forbidden` na prática?"*
  - **Resposta:** `401 Unauthorized` significa **"Não sei quem você é"** (token ausente, assinatura inválida ou expirado). `403 Forbidden` significa **"Eu sei quem você é, mas você não tem permissão para fazer isso"** (ex.: `VOLUNTARIO` autenticado tentando executar `DELETE /api/v1/beneficiarios/1` que exige `ROLE_ADMIN`).
- **Pergunta:** *"Qual a diferença entre assinar o JWT com HS256 (chave simétrica) e RS256 (chave assimétrica)?"*
  - **Resposta:** No `HS256`, a mesma chave secreta assina e valida o token (ideal para um monolito ou serviço único como a SocialConnect API atual). No `RS256`, o Authorization Server assina com a **Chave Privada** e múltiplos microsserviços validam com a **Chave Pública** (via endpoint JWKS), sem nunca compartilhar a chave privada.

---

## 4. Referências Bibliográficas

1. **IETFs / RFCs Oficiais:**
   - RFC 6749 — *The OAuth 2.0 Authorization Framework*.
   - RFC 6750 — *The OAuth 2.0 Authorization Framework: Bearer Token Usage*.
   - RFC 7519 — *JSON Web Token (JWT)*.
   - RFC 9700 — *OAuth 2.0 Security Best Current Practice (Refresh Token Rotation)*.
2. **Documentação Oficial Spring:**
   - *Spring Security Reference — OAuth 2.0 Resource Server JWT & Method Security (`@PreAuthorize`)*.
3. **OWASP Foundation:**
   - *OWASP API Security Top 10 (2023)* & *OWASP JSON Web Token (JWT) Cheat Sheet for Java*.
