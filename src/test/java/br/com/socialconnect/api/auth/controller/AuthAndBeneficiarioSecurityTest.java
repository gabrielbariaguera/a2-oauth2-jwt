package br.com.socialconnect.api.auth.controller;

import br.com.socialconnect.api.auth.dto.LoginRequestDTO;
import br.com.socialconnect.api.auth.dto.RefreshTokenRequestDTO;
import br.com.socialconnect.api.auth.dto.TokenResponseDTO;
import br.com.socialconnect.api.beneficiarios.dto.BeneficiarioRequestDTO;
import br.com.socialconnect.api.beneficiarios.repository.BeneficiarioRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Testes de integração end-to-end do Mini-Laboratório (Tema 2: OAuth2 e JWT na Prática):
 * valida fluxo de Login JWT, Refresh Token Rotation, Revogação (Logout), detecção de Replay
 * e controle de acesso baseado em papéis (@PreAuthorize) nos endpoints de Beneficiários.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndBeneficiarioSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BeneficiarioRepository beneficiarioRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void limparBeneficiarios() {
        beneficiarioRepository.deleteAll();
    }

    @Test
    @DisplayName("1. Login válido deve retornar 200 OK com Access Token JWT e Refresh Token")
    void deveRealizarLoginComSucesso() throws Exception {
        String payload = objectMapper.writeValueAsString(new LoginRequestDTO("admin@socialconnect.org", "Admin@123"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.usuario.role").value("ADMIN"));
    }

    @Test
    @DisplayName("2. Login com senha incorreta deve retornar 401 Unauthorized com Problem Details")
    void deveRetornar401ParaCredenciaisInvalidas() throws Exception {
        String payload = objectMapper.writeValueAsString(new LoginRequestDTO("admin@socialconnect.org", "SenhaIncorreta"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.type").value("https://socialconnect.api/errors/credenciais-invalidas"));
    }

    @Test
    @DisplayName("3. Acesso a /api/v1/beneficiarios sem token JWT deve retornar 401 Unauthorized")
    void deveNegarAcessoSemTokenJwt() throws Exception {
        mockMvc.perform(get("/api/v1/beneficiarios"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("4. VOLUNTARIO pode cadastrar e listar beneficiários, mas recebe 403 Forbidden ao tentar PUT ou DELETE")
    void deveAplicarPreAuthorizePorRoleCorretamente() throws Exception {
        // 1. Login como VOLUNTARIO
        TokenResponseDTO tokenVoluntario = autenticar("voluntario@socialconnect.org", "Volunt@123");

        // 2. VOLUNTARIO cadastra um beneficiário (POST permitido -> 201 Created)
        BeneficiarioRequestDTO novoBeneficiario = new BeneficiarioRequestDTO(
                "Maria da Silva",
                "52998224725",
                "17999990000",
                "Rua das Flores, 123",
                "Família em vulnerabilidade alimentar"
        );
        MvcResult criadoResult = mockMvc.perform(post("/api/v1/beneficiarios")
                        .header("Authorization", "Bearer " + tokenVoluntario.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(novoBeneficiario)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode criadoJson = objectMapper.readTree(criadoResult.getResponse().getContentAsString());
        long idBeneficiario = criadoJson.get("idBeneficiario").asLong();

        // 3. VOLUNTARIO tenta atualizar (PUT exige ADMIN ou COORDENADOR -> 403 Forbidden)
        mockMvc.perform(put("/api/v1/beneficiarios/" + idBeneficiario)
                        .header("Authorization", "Bearer " + tokenVoluntario.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(novoBeneficiario)))
                .andExpect(status().isForbidden());

        // 4. VOLUNTARIO tenta excluir (DELETE exige ADMIN -> 403 Forbidden)
        mockMvc.perform(delete("/api/v1/beneficiarios/" + idBeneficiario)
                        .header("Authorization", "Bearer " + tokenVoluntario.accessToken()))
                .andExpect(status().isForbidden());

        // 5. COORDENADOR consegue atualizar (PUT -> 200 OK), mas recebe 403 Forbidden no DELETE
        TokenResponseDTO tokenCoordenador = autenticar("coordenador@socialconnect.org", "Coord@123");
        BeneficiarioRequestDTO atualizadoDto = new BeneficiarioRequestDTO(
                "Maria da Silva Santos",
                "52998224725",
                "17999991111",
                "Rua das Flores, 456",
                "Acompanhamento CRAS atualizado"
        );

        mockMvc.perform(put("/api/v1/beneficiarios/" + idBeneficiario)
                        .header("Authorization", "Bearer " + tokenCoordenador.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(atualizadoDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Maria da Silva Santos"));

        mockMvc.perform(delete("/api/v1/beneficiarios/" + idBeneficiario)
                        .header("Authorization", "Bearer " + tokenCoordenador.accessToken()))
                .andExpect(status().isForbidden());

        // 6. ADMIN consegue consultar /api/v1/auth/me e excluir o beneficiário (DELETE -> 204 No Content)
        TokenResponseDTO tokenAdmin = autenticar("admin@socialconnect.org", "Admin@123");

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + tokenAdmin.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@socialconnect.org"))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        mockMvc.perform(delete("/api/v1/beneficiarios/" + idBeneficiario)
                        .header("Authorization", "Bearer " + tokenAdmin.accessToken()))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("5. Refresh Token Rotation e Revogação: deve emitir novo par e rejeitar reuso do token antigo")
    void deveRotacionarERevogarRefreshToken() throws Exception {
        // 1. Login inicial
        TokenResponseDTO loginInicial = autenticar("admin@socialconnect.org", "Admin@123");
        String primeiroRefresh = loginInicial.refreshToken();

        // 2. Usa o Refresh Token para obter novos tokens (200 OK)
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequestDTO(primeiroRefresh))))
                .andExpect(status().isOk())
                .andReturn();

        TokenResponseDTO renovado = objectMapper.readValue(
                refreshResult.getResponse().getContentAsString(),
                TokenResponseDTO.class
        );
        String segundoRefresh = renovado.refreshToken();
        Assertions.assertNotEquals(primeiroRefresh, segundoRefresh);

        // 3. Tentativa de Replay (reutilizar o primeiroRefresh já rotacionado) -> 401 Unauthorized
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequestDTO(primeiroRefresh))))
                .andExpect(status().isUnauthorized());

        // 4. Verifica que o segundoRefresh também foi invalidado pela detecção de replay
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequestDTO(segundoRefresh))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("6. Logout deve revogar o Refresh Token impedindo renovação futura")
    void deveRevogarRefreshTokenNoLogout() throws Exception {
        TokenResponseDTO login = autenticar("coordenador@socialconnect.org", "Coord@123");

        // Realiza logout (204 No Content)
        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequestDTO(login.refreshToken()))))
                .andExpect(status().isNoContent());

        // Tenta usar o refresh token após logout -> 401 Unauthorized
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequestDTO(login.refreshToken()))))
                .andExpect(status().isUnauthorized());
    }

    private TokenResponseDTO autenticar(String email, String senha) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequestDTO(email, senha))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), TokenResponseDTO.class);
    }
}
