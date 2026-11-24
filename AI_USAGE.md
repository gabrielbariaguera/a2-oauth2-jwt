# Declaração de Uso de IA - Avaliação A2

## Ferramentas utilizadas:
- [ ] ChatGPT / GPT-4
- [ ] Claude (Anthropic)
- [ ] GitHub Copilot
- [ ] Codeium
- [x] Gemini (Google Antigravity)
- [ ] Nenhuma ferramenta de IA foi utilizada

## Como utilizei:
- Utilizei o assistente Gemini (Antigravity) para estruturar o Mini-Laboratório do **Tema 2: OAuth2 e JWT na Prática** sobre a base da **SocialConnect API** (Spring Boot 4.1.1 / Spring Security 7).
- Apoio na configuração do `spring-boot-starter-oauth2-resource-server` (`NimbusJwtEncoder`, `NimbusJwtDecoder`, `JwtAuthenticationConverter`) e integração com o padrão `ProblemDetail` (RFC 7807) já utilizado pela API nos status `401 Unauthorized` e `403 Forbidden`.
- Implementação da estratégia de **Refresh Token Rotation** com detecção automática de reuso (revogação em cascata de todos os tokens do usuário em caso de tentativa de *Replay Attack*).
- Elaboração dos testes automatizados (`AuthServiceTest` com Mockito e `AuthAndBeneficiarioSecurityTest` com `MockMvc`), além da organização do relatório técnico (`docs/relatorio.md`), slides (`docs/slides.html`) e coleção Postman (`docs/postman_collection.json`).

## O que eu entendo 100%:
- O fluxo completo de autenticação com JWT (Header, Payload/Claims e Signature HMAC-SHA256).
- Como funciona e como aplicar `@PreAuthorize` (`hasRole` e `hasAnyRole`) no Spring Security para proteger operações sensíveis como `DELETE /api/v1/beneficiarios/{id}`.
- A diferença prática e arquitetural entre **Access Token** (curta duração, *stateless*) e **Refresh Token** (longa duração, *stateful* persistido no banco de dados).
- A diferença entre os códigos HTTP `401 Unauthorized` (falha de autenticação) e `403 Forbidden` (falha de autorização / papel insuficiente).
- Os riscos de armazenar tokens em `localStorage` (vulnerável a XSS) em comparação com memória e cookies `HttpOnly; Secure; SameSite=Strict`.

## O que precisei estudar mais:
- A configuração nativa do OAuth2 Resource Server no Spring Boot 4 / Spring Security 7 (`JwtGrantedAuthoritiesConverter` para mapear o claim `roles` para o prefixo `ROLE_`).
- Como revogar tokens manualmente e implementar **Refresh Token Rotation** com detecção de reuso sem reverter a transação que grava a revogação (`noRollbackFor = RefreshTokenInvalidoException.class`).

## Prompts Utilizados (Exemplos):

**Prompt 1:**
> "Com base no edital A2, implemente o Tema 2 (OAuth2 e JWT na Prática) na SocialConnect API com endpoint de login, proteção de endpoints de Beneficiários com @PreAuthorize, rotação/revogação de refresh token e testes automatizados."

**Prompt 2:**
> "Explique como configurar o JwtAuthenticationConverter no Spring Security OAuth2 Resource Server para extrair o claim 'roles' do JWT e permitir o uso de @PreAuthorize(\"hasRole('ADMIN')\") nos controllers."

**Prompt 3:**
> "Estruture o relatório técnico e os slides comparando armazenamento de tokens (HttpOnly Cookie vs localStorage), fluxo Access/Refresh Token e estratégias de revogação para o debate técnico no formato Jigsaw."

## Declaração de Autenticidade:
Declaro que:
1. Todo o código entregue foi revisado e compreendido por mim.
2. Sou capaz de explicar cada linha do código em uma arguição oral.
3. O uso de IA foi complementar ao meu aprendizado, não substituto.
4. Não copiei código de colegas ou de fontes não autorizadas.

**Assinatura:** _________________________  
**Data:** 23/11/2026
