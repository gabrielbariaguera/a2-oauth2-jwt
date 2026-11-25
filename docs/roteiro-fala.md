# Roteiro de Fala — Tema 2: OAuth2 e JWT na Prática

O edital define **dois momentos de apresentação**:

| Momento | Onde | Duração | Formato |
|---------|------|---------|---------|
| **1. Jigsaw — Fase 2 (Grupos Mistos)** | Cada integrante vai sozinho para um grupo misto | **5 a 7 min** | Ensinar o tema para colegas de outros temas |
| **2. Debate Técnico** | Grupo inteiro na frente da turma | **25 min** | 10 min apresentação + demo · 5 min perguntas · 5 min respostas · 5 min debate aberto |

> [!IMPORTANT]
> No Jigsaw **todo integrante precisa saber o tema inteiro sozinho**, porque cada um vai para um grupo diferente. No Debate, a fala é **dividida** entre os integrantes (o edital avalia participação de todos — quem não falar pode ficar com nota 0).

---

# PARTE 1 — Jigsaw (Fase 2): Explicação Individual de 5 a 7 minutos

**Objetivo:** ensinar o tema para quem **nunca estudou segurança**. Linguagem simples, analogias, sem decorar código. Pode mostrar os slides no celular/notebook ou desenhar no papel.

### ⏱️ 0:00 – 1:00 · O problema (gancho)

> "Pessoal, meu tema é **OAuth2 e JWT na prática**, que é basicamente: *como a API sabe quem você é e o que você pode fazer*.
>
> Pensa na SocialConnect: ela guarda dados de **famílias em vulnerabilidade** — CPF, endereço, telefone e a situação social da família. Antes do nosso trabalho, a API estava **completamente aberta**. Qualquer pessoa com o Postman podia listar todos os CPFs ou mandar um `DELETE` e apagar um beneficiário. Isso é violação direta da **LGPD**.
>
> Então a gente precisava resolver duas coisas: **autenticação** — saber *quem* é você — e **autorização** — saber *o que* você pode fazer."

### ⏱️ 1:00 – 2:30 · O que é JWT (analogia do crachá)

> "A solução foi usar **JWT**, que é um token. Pensa num **crachá de evento**.
>
> Quando você faz login com e-mail e senha, o servidor te entrega um crachá. Nesse crachá está escrito: *'Seu e-mail, seu perfil (ADMIN, COORDENADOR ou VOLUNTÁRIO) e até que horas ele vale'*.
>
> E ele tem uma **assinatura digital**. Se alguém pegar o crachá de voluntário e tentar riscar e escrever 'ADMIN', a assinatura não bate mais e o servidor recusa na hora.
>
> A grande vantagem: o servidor **não precisa consultar o banco** a cada requisição. Ele só confere a assinatura. Isso é o que chamamos de **stateless**.
>
> **Cuidado importante:** o conteúdo do JWT **não é criptografado**, é só codificado em Base64. Qualquer um consegue ler. Por isso **nunca** se coloca senha ou CPF dentro do token."

### ⏱️ 2:30 – 4:00 · Access Token vs. Refresh Token

> "Só que tem um problema: se o crachá vale para sempre e alguém rouba, a pessoa tem acesso para sempre. Se vale só 15 minutos, o usuário tem que digitar a senha a cada 15 minutos. Chato.
>
> A solução do OAuth2 é usar **dois tokens**:
> - O **Access Token** é o crachá: dura **15 minutos** e é enviado em toda requisição.
> - O **Refresh Token** é tipo uma **senha de troca**: dura **7 dias**, fica salvo no banco, e só serve para pegar um crachá novo quando o antigo vence.
>
> E a gente fez uma coisa a mais, chamada **Refresh Token Rotation**: cada refresh token só pode ser usado **uma vez**. Usou, ele é queimado e vem um novo. Se alguém tentar usar um refresh token que já foi usado — o que indica que ele foi **roubado** — a API derruba **todas as sessões** daquele usuário na hora."

### ⏱️ 4:00 – 5:30 · Permissões com @PreAuthorize

> "Agora a parte de autorização. Criamos três perfis:
> - **Voluntário**: pode consultar e cadastrar famílias.
> - **Coordenador**: pode também editar.
> - **Admin**: é o **único** que pode excluir um beneficiário.
>
> No Spring isso é uma linha só em cima do método: `@PreAuthorize("hasRole('ADMIN')")`.
>
> E aí aparecem dois erros diferentes que vale a pena guardar:
> - **401 Unauthorized** = *'Não sei quem você é'* — sem token ou token vencido.
> - **403 Forbidden** = *'Sei quem você é, mas você não pode fazer isso'* — o voluntário tentando excluir."

### ⏱️ 5:30 – 7:00 · Armazenamento seguro + fechamento

> "Última coisa: onde o front-end guarda esses tokens?
> - **localStorage** é o mais fácil, mas é perigoso: se tiver um ataque **XSS**, qualquer script lê o token.
> - O recomendado é: **Access Token em memória** e **Refresh Token em cookie HttpOnly**, que o JavaScript não consegue ler.
>
> **Resumindo em uma frase:** *JWT é um crachá assinado de curta duração, o refresh token renova esse crachá e é de uso único, e o @PreAuthorize decide o que cada perfil pode fazer.*
>
> Alguma dúvida?"

### 🧠 Perguntas prováveis no grupo misto (respostas curtas)

| Pergunta | Resposta |
|----------|----------|
| "Qual a diferença de OAuth2 e JWT?" | OAuth2 é o **protocolo** (as regras do fluxo). JWT é o **formato** do token. |
| "Por que não usar sessão normal?" | Sessão guarda estado no servidor. JWT escala melhor e funciona bem com front separado (React) e mobile. |
| "E se roubarem o access token?" | Ele vale só 15 minutos. Para casos críticos dá para usar uma lista de bloqueio no Redis. |
| "Isso conecta com meu tema?" | Swagger (Tema 1): botão **Authorize**. OWASP (Tema 10): resolve *Broken Authentication* e *Broken Function Level Authorization*. Testcontainers/Redis (Tema 9): blocklist de tokens. |

---

# PARTE 2 — Debate Técnico (25 minutos)

## 2.1 · Apresentação + Demo (10 min) — divisão por integrante

| Integrante | Slides | Tempo | Conteúdo |
|------------|--------|-------|----------|
| **Integrante 1** | 1 e 2 | 2 min | Abertura, problema e impacto social |
| **Integrante 2** | 3 e 4 | 2 min | Anatomia do JWT e Access vs. Refresh |
| **Integrante 3** | 5, 6 e 7 | 2,5 min | Rotação, armazenamento seguro e `@PreAuthorize` |
| **Integrante 4** *(ou 1 se forem 3)* | 8 + Demo | 3,5 min | Demonstração ao vivo no Swagger |

> [!TIP]
> Deixe **antes** de começar: a API rodando (`.\mvnw.cmd spring-boot:run`), o Swagger aberto em `http://localhost:8080/swagger-ui.html` em outra aba e os JSONs de login copiados num bloco de notas.

---

### 🎤 Integrante 1 — Slides 1 e 2 (≈ 2 min)

**Slide 1 — Capa**
> "Bom dia, professor e turma. Nosso grupo ficou com o **Tema 2: OAuth2 e JWT na Prática**, da trilha de Segurança.
>
> A gente implementou autenticação e autorização na SocialConnect API usando **Java 21, Spring Boot 4 e Spring Security 7**, com o módulo oficial **OAuth2 Resource Server**."

**Slide 2 — Por que proteger a SocialConnect?**
> "E por que isso importa? A SocialConnect guarda dados de **beneficiários**: CPF, endereço e a situação de vulnerabilidade da família. São dados **pessoais sensíveis** pela LGPD.
>
> Antes, a API estava 100% aberta: qualquer pessoa listava CPFs ou apagava um registro com um `DELETE`. Isso cai direto em dois itens do **OWASP API Top 10**: *Broken Authentication* e *Broken Function Level Authorization*.
>
> Depois do nosso trabalho, toda requisição exige um **token JWT** e cada perfil tem permissões diferentes: **voluntário** cadastra e consulta, **coordenador** edita e só o **admin** pode excluir. Vou passar para o [Integrante 2] explicar como o token funciona."

---

### 🎤 Integrante 2 — Slides 3 e 4 (≈ 2 min)

**Slide 3 — OAuth 2.0 vs. JWT**
> "Primeiro, uma confusão comum: **OAuth2 e JWT não são a mesma coisa**. O OAuth2 é o **protocolo**, define como os tokens são emitidos e usados. O JWT é o **formato** do token.
>
> O JWT tem três partes separadas por ponto:
> - O **Header**, que diz o algoritmo — no nosso caso **HS256**.
> - O **Payload**, com os *claims*: quem emitiu, o e-mail do usuário, a role e a expiração.
> - E a **Signature**, que é um HMAC do header e do payload com uma chave secreta que só o servidor conhece.
>
> Ponto de atenção: o payload é só **Base64**, qualquer um lê. A assinatura garante que **ninguém altera**, mas não esconde nada. Por isso nunca colocamos dados sensíveis no token."

**Slide 4 — Access Token vs. Refresh Token**
> "Agora o dilema: token longo é perigoso se for roubado, token curto obriga login toda hora.
>
> A solução são dois tokens. O **Access Token** é o JWT, dura **15 minutos** e é validado em memória, sem ir ao banco — é *stateless*. O **Refresh Token** é uma string aleatória, dura **7 dias**, fica **salvo no banco** e só é usado no endpoint `/auth/refresh` para gerar um novo par.
>
> Assim a gente tem performance no dia a dia e controle de revogação. O [Integrante 3] vai mostrar como fizemos essa revogação."

---

### 🎤 Integrante 3 — Slides 5, 6 e 7 (≈ 2,5 min)

**Slide 5 — Refresh Token Rotation**
> "A gente implementou o **Refresh Token Rotation**, que é recomendado pela RFC 9700 de boas práticas do OAuth.
>
> Funciona assim: o cliente manda o refresh token 1, o servidor **revoga** ele no banco e devolve um refresh token 2. Cada refresh token é de **uso único**.
>
> E o diferencial: se alguém tentar usar o token 1 de novo — o que significa que provavelmente ele foi **roubado** — o servidor detecta o reuso e **revoga todos os tokens daquele usuário**. Ou seja, o atacante perde o acesso e o usuário legítimo precisa logar de novo."

**Slide 6 — Armazenamento seguro**
> "E do lado do front-end, onde guardar os tokens? O `localStorage` é vulnerável a **XSS**: qualquer script injetado lê o token. A recomendação é guardar o **Access Token em memória** e o **Refresh Token num cookie `HttpOnly`, `Secure` e `SameSite=Strict`**, que o JavaScript não consegue acessar."

**Slide 7 — @PreAuthorize**
> "Por fim, a autorização. No `BeneficiarioController` cada método tem uma anotação `@PreAuthorize`:
> - `GET` e `POST` liberados para os três perfis;
> - `PUT` e `PATCH` só para **admin e coordenador**;
> - e o `DELETE`, que é a operação sensível citada no edital, **só para admin**.
>
> O Spring lê a claim `roles` do JWT e converte em `ROLE_ADMIN`, `ROLE_COORDENADOR` e `ROLE_VOLUNTARIO`.
>
> E padronizamos os erros no formato **Problem Details**, que a API já usava: **401** quando não está autenticado e **403** quando está autenticado mas não tem permissão. Agora o [Integrante 4] vai mostrar isso funcionando."

---

### 🎤 Integrante 4 — Slide 8 + Demo ao vivo (≈ 3,5 min)

> "Vou mostrar no Swagger. Repara que já tem o botão **Authorize** aqui em cima, que configuramos para aceitar o token JWT."

| Passo | Ação no Swagger | Fala |
|-------|-----------------|------|
| 1 | `GET /api/v1/beneficiarios` sem token | "Sem token, a API responde **401**. Ninguém anônimo vê os dados." |
| 2 | `POST /api/v1/auth/login` com `voluntario@socialconnect.org` / `Volunt@123` | "Faço login como voluntário. Recebo o **accessToken**, o **refreshToken** e o `expiresIn` de 900 segundos." |
| 3 | Colar o token em **Authorize** e fazer `POST /api/v1/beneficiarios` | "Com o token de voluntário, eu consigo **cadastrar**: **201 Created**." |
| 4 | `DELETE /api/v1/beneficiarios/1` | "Mas se o voluntário tentar excluir... **403 Forbidden**. Ele está autenticado, mas o `@PreAuthorize` barrou." |
| 5 | Login como `admin@socialconnect.org` / `Admin@123`, trocar token, repetir `DELETE` | "Agora como admin, o mesmo `DELETE` retorna **204 No Content**." |
| 6 | `POST /api/v1/auth/refresh` com o refresh do admin, **duas vezes** | "A primeira vez renova e devolve um refresh **novo**. Se eu mandar o **mesmo** de novo, simulando um roubo... **401**, e todas as sessões do admin foram derrubadas." |

> "Além da demo, deixamos **37 testes automatizados passando**, incluindo testes de integração que cobrem exatamente esse fluxo. Obrigado, estamos abertos às perguntas."

---

## 2.2 · Perguntas da turma (5 min) + Respostas do grupo (5 min)

> [!TIP]
> Anotem as perguntas durante os 5 minutos e **dividam quem responde** antes de começar a responder. Responda sempre em 3 passos: **resposta direta → justificativa → exemplo na SocialConnect**.

| Pergunta provável | Quem responde | Resposta |
|-------------------|---------------|----------|
| **"Qual a principal desvantagem do JWT?"** | Integrante 2 | Não dá para revogar um access token antes de expirar sem adicionar estado no servidor. Mitigamos com token curto (15 min) e rotação do refresh token no banco. |
| **"Por que HS256 e não RS256?"** | Integrante 3 | HS256 usa uma chave só para assinar e validar — ideal para uma API única como a SocialConnect. RS256 usa chave privada para assinar e pública para validar, ideal quando vários microsserviços validam o token. |
| **"Em que cenário você NÃO usaria JWT?"** | Integrante 1 | Aplicação monolítica com páginas renderizadas no servidor, ou sistema que exige revogação instantânea de 100% das requisições. Ali sessão tradicional é mais simples. |
| **"Se o refresh token está no banco, não perdeu o stateless?"** | Integrante 2 | Só parcialmente: o banco é consultado **apenas** no refresh, a cada 15 minutos. Todas as outras requisições continuam stateless. |
| **"E se roubarem o access token?"** | Integrante 3 | Ele vale no máximo 15 minutos. Para revogação imediata, guardaríamos o `jti` do token numa blocklist no Redis com TTL igual ao tempo restante. |
| **"Onde fica a chave secreta?"** | Integrante 4 | No `application.properties` com fallback, mas lida da variável de ambiente `JWT_SECRET`. Em produção ela **nunca** fica no código. |
| **"Como a senha é guardada?"** | Integrante 1 | Com hash **BCrypt**, que tem salt e é lento de propósito, dificultando ataque de força bruta. |
| **"Isso é OAuth2 completo?"** | Integrante 4 | Implementamos o papel de **Resource Server** e um login próprio que emite tokens. Num cenário maior, usaríamos um Authorization Server dedicado (Keycloak, Spring Authorization Server) com o fluxo *Authorization Code + PKCE*. |

---

## 2.3 · Debate Aberto (5 min) — mediação pelo grupo

O edital pede que o grupo **medie** o debate. Use estas perguntas provocativas para puxar a turma:

1. **(Integrante 1)** *"Se o JWT é assinado, por que não podemos colocar o CPF do beneficiário dentro dele?"*
   → Esperado: assinado ≠ criptografado; o payload é legível.
2. **(Integrante 2)** *"Vocês preferem JWT stateless com risco de 15 minutos, ou sessão no servidor com revogação instantânea? Para a SocialConnect, qual faz mais sentido?"*
   → Puxa trade-off performance × controle.
3. **(Integrante 3)** *"Grupo do Tema 10 (OWASP): quais vulnerabilidades do Top 10 vocês acham que ainda sobraram na SocialConnect depois da nossa implementação?"*
   → Ex.: BOLA (API1), rate limiting no login (API4).
4. **(Integrante 4)** *"Grupo do Tema 1 (Swagger): faz sentido o Swagger ficar público em produção, sendo que ele mostra todas as rotas protegidas?"*

### Conexões com outros temas (para citar no debate e no fechamento)

| Tema | Conexão |
|------|---------|
| **1 — Swagger** | Configuramos `@SecurityScheme` Bearer JWT → botão **Authorize** |
| **5/6 — React / Formulários** | Front precisa guardar o access token em memória e renovar com interceptor do Axios |
| **9 — Testcontainers + Redis** | Redis seria a blocklist de `jti` para revogação imediata |
| **10 — OWASP API Top 10** | Mitigamos *API2 Broken Authentication* e *API5 Broken Function Level Authorization* |

### Fala de encerramento (Integrante 1)

> "Para fechar: a lição principal é que **segurança é sempre trade-off**. O JWT dá performance e escala, mas exige token curto e rotação para compensar a dificuldade de revogar. Na SocialConnect, isso significa proteger famílias vulneráveis garantindo que **só quem deve** consiga ver ou apagar os dados delas. Obrigado!"

---

## ✅ Checklist do dia

- [ ] API rodando antes de começar (`.\mvnw.cmd spring-boot:run`)
- [ ] `slides.html` aberto em tela cheia (`F11`) e Swagger em outra aba
- [ ] JSONs de login copiados num bloco de notas
- [ ] Cada integrante sabe explicar o tema **sozinho** (Jigsaw)
- [ ] Combinado quem responde cada tipo de pergunta
- [ ] Nomes e RAs preenchidos no `README.md` e assinatura no `AI_USAGE.md`
