# A2 - Tema 2: OAuth2 e JWT na Prática

> **Avaliação A2 — Seminários Técnicos e Estudo de Caso**  
> **Disciplina:** ITE005 — Tópicos Especiais em Sistemas para Internet III | **Fatec Jales**  
> **Projeto Base:** SocialConnect API (Java 21 · Spring Boot 4.1.1 · Spring Security 7 / OAuth2 Resource Server)

---

## Integrantes
- Arthur Risso Pereira Rodovalho
- Gabriel Aguera Baria
- João Pedro Rodrigues Monção
- Murilo Brandini Zague

---

## Tema
**Tema 2 — OAuth2 e JWT na Prática (`Segurança`)**

Investigação aprofundada e implementação prática do fluxo de autenticação e autorização moderna em APIs RESTful com **OAuth2 Resource Server** e **JSON Web Tokens (JWT)** no ecossistema Spring Boot / Spring Security, cobrindo:
1. **Fluxo de Tokens**: separação entre **Access Token JWT** (curta duração, _stateless_, assinado com HMAC-SHA256) e **Refresh Token** (longa duração, opaco, persistido em banco).
2. **OAuth2 com Spring Security**: configuração de `SecurityFilterChain` _stateless_, `NimbusJwtEncoder`, `NimbusJwtDecoder` e `JwtAuthenticationConverter`.
3. **Armazenamento Seguro de Tokens**: comparativo técnico entre `HttpOnly Secure Cookies`, `Memória (JS)` e `localStorage/sessionStorage` (riscos de XSS e CSRF).
4. **Revogação e Rotação de Tokens**: implementação de **Refresh Token Rotation** com **detecção automática de Replay/Reuso** (revogação em cascata da família de tokens do usuário) e endpoint de Logout.

---

## Objetivo
Demonstrar, na prática e aplicada à **SocialConnect API**, como proteger dados sensíveis de famílias em situação de vulnerabilidade social por meio de:
- Autenticação JWT (`POST /api/v1/auth/login`)
- Renovação segura com rotação (`POST /api/v1/auth/refresh`)
- Revogação explícita no logout (`POST /api/v1/auth/logout`)
- Inspeção do perfil autenticado via token (`GET /api/v1/auth/me`)
- Controle de acesso baseado em papéis com `@PreAuthorize` no módulo de **Beneficiários** (`/api/v1/beneficiarios`), garantindo que apenas administradores (`ROLE_ADMIN`) possam excluir registros (`DELETE`).

---

## Matriz de Permissões (`@PreAuthorize`) e Usuários de Teste

Ao subir a aplicação, o componente `AuthDataInitializer` cria automaticamente 3 usuários com perfis distintos:

| Perfil (`Role`) | E-mail | Senha | Permissões em `/api/v1/beneficiarios` |
|-----------------|--------|-------|---------------------------------------|
| **ADMIN** | `admin@socialconnect.org` | `Admin@123` | `GET`, `POST`, `PUT`, `PATCH` e **`DELETE`** (Acesso total) |
| **COORDENADOR** | `coordenador@socialconnect.org` | `Coord@123` | `GET`, `POST`, `PUT` e `PATCH` (`DELETE` bloqueado com **403 Forbidden**) |
| **VOLUNTARIO** | `voluntario@socialconnect.org` | `Volunt@123` | `GET` e `POST` (`PUT`, `PATCH` e `DELETE` bloqueados com **403 Forbidden**) |

---

## Como Executar

### Pré-requisitos
- **Java 21 LTS**
- **Maven 3.9+** (ou wrapper `./mvnw` / `mvnw.cmd`)
- **Docker** *(opcional — necessário apenas se quiser rodar os testes de integração legados com Testcontainers PostgreSQL)*

### Passos

1. **Clone o repositório e acesse a pasta:**
   ```bash
   git clone <url-do-repositorio>
   cd minilab-a2
   ```

2. **Execute os testes automatizados do Mini-Laboratório (H2 em memória, sem precisar de Docker):**
   ```bash
   ./mvnw test -Dtest=AuthServiceTest,AuthAndBeneficiarioSecurityTest
   ```

3. **Inicie a aplicação:**
   ```bash
   ./mvnw spring-boot:run
   ```

4. **Acesse o Swagger UI interativo (já configurado com suporte a Bearer Token JWT):**
   - **Swagger UI:** http://localhost:8080/swagger-ui.html
   - **OpenAPI JSON:** http://localhost:8080/api-docs
   - **Console H2:** http://localhost:8080/h2-console (`jdbc:h2:mem:socialconnectdb`, usuário `postgres`, senha `1234`)

---

## Roteiro Prático de Teste (5 Minutos — Swagger UI ou cURL)

### Passo 1: Tentar acessar Beneficiários sem Token (Esperado: `401 Unauthorized`)
```bash
curl -i http://localhost:8080/api/v1/beneficiarios
```

### Passo 2: Fazer Login como `VOLUNTARIO` (`200 OK`)
```bash
curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email": "voluntario@socialconnect.org", "senha": "Volunt@123"}'
```
> Copie o `accessToken` retornado (ou clique no botão **Authorize 🔓** no topo do Swagger UI e cole o `accessToken`).

### Passo 3: Cadastrar um Beneficiário como `VOLUNTARIO` (Esperado: `201 Created`)
```bash
curl -i -X POST http://localhost:8080/api/v1/beneficiarios \
  -H "Authorization: Bearer <ACCESS_TOKEN_VOLUNTARIO>" \
  -H "Content-Type: application/json" \
  -d '{
    "nome": "Maria da Silva",
    "cpf": "52998224725",
    "telefone": "17999990000",
    "endereco": "Rua das Flores, 123",
    "situacaoVulnerabilidade": "Insegurança alimentar"
  }'
```

### Passo 4: Tentar Excluir o Beneficiário como `VOLUNTARIO` (Esperado: `403 Forbidden`)
```bash
curl -i -X DELETE http://localhost:8080/api/v1/beneficiarios/1 \
  -H "Authorization: Bearer <ACCESS_TOKEN_VOLUNTARIO>"
```
> O `@PreAuthorize("hasRole('ADMIN')")` bloqueia a operação e retorna um `ProblemDetail` RFC 7807 com status `403`.

### Passo 5: Fazer Login como `ADMIN` e Excluir o Beneficiário (Esperado: `204 No Content`)
```bash
# 1. Login como ADMIN
curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email": "admin@socialconnect.org", "senha": "Admin@123"}'

# 2. DELETE com o token de ADMIN
curl -i -X DELETE http://localhost:8080/api/v1/beneficiarios/1 \
  -H "Authorization: Bearer <ACCESS_TOKEN_ADMIN>"
```

### Passo 6: Testar Rotação e Revogação de Refresh Token
```bash
# Renova o par de tokens (invalida o refreshToken antigo e devolve um novo)
curl -i -X POST http://localhost:8080/api/v1/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{"refreshToken": "<REFRESH_TOKEN_ATUAL>"}'

# Se tentar reutilizar o MESMO refreshToken antigo (ataque de Replay):
# Retorna 401 Unauthorized e revoga todas as sessões ativas do usuário!
```

---

## Estrutura do Repositório

```text
minilab-a2/
├── README.md                 # Instruções completas de execução e roteiro de testes
├── src/
│   ├── main/
│   │   ├── java/br/com/socialconnect/api/
│   │   │   ├── auth/         # Módulo OAuth2/JWT (config, controller, dto, model, repository, service)
│   │   │   ├── beneficiarios/# Endpoints protegidos com @PreAuthorize
│   │   │   ├── config/       # OpenApiConfig com SecurityScheme Bearer JWT
│   │   │   └── exception/    # GlobalExceptionHandler com Problem Details (401/403)
│   │   └── resources/
│   │       └── db/migration/ # V5__create_auth_tables.sql (tabelas usuarios e refresh_tokens)
│   └── test/                 # Testes unitários (AuthServiceTest) e de integração (AuthAndBeneficiarioSecurityTest)
├── docs/
│   ├── relatorio.md          # Relatório técnico completo + Roteiro Jigsaw e Debate Técnico
│   ├── slides.html           # Apresentação interativa de slides (pronta para imprimir/salvar como slides.pdf)
│   └── postman_collection.json # Coleção pronta para importar no Postman / Insomnia
├── AI_USAGE.md               # Declaração de transparência no uso de IA Generativa
└── .gitignore
```

---

## Documentação e Apresentação
- **Relatório Técnico e Guia do Debate:** [`docs/relatorio.md`](docs/relatorio.md)
- **Slides da Apresentação (HTML/PDF):** [`docs/slides.html`](docs/slides.html) *(abra no navegador e pressione `Ctrl+P` -> "Salvar como PDF" para gerar `docs/slides.pdf`)*
- **Coleção Postman:** [`docs/postman_collection.json`](docs/postman_collection.json)
- **Declaração de Uso de IA:** [`AI_USAGE.md`](AI_USAGE.md)
