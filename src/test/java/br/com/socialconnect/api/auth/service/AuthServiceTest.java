package br.com.socialconnect.api.auth.service;

import br.com.socialconnect.api.auth.config.JwtProperties;
import br.com.socialconnect.api.auth.dto.LoginRequestDTO;
import br.com.socialconnect.api.auth.dto.RefreshTokenRequestDTO;
import br.com.socialconnect.api.auth.dto.TokenResponseDTO;
import br.com.socialconnect.api.auth.model.RefreshToken;
import br.com.socialconnect.api.auth.model.RoleUsuario;
import br.com.socialconnect.api.auth.model.Usuario;
import br.com.socialconnect.api.auth.repository.RefreshTokenRepository;
import br.com.socialconnect.api.auth.repository.UsuarioRepository;
import br.com.socialconnect.api.exception.CredenciaisInvalidasException;
import br.com.socialconnect.api.exception.RefreshTokenInvalidoException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private JwtTokenService jwtTokenService;

    private PasswordEncoder passwordEncoder;
    private RefreshTokenService refreshTokenService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        JwtProperties props = new JwtProperties(
                "socialconnect-test-jwt-secret-key-minimum-32-bytes-long-2026",
                "https://socialconnect.api",
                900L,
                604800L
        );
        refreshTokenService = new RefreshTokenService(refreshTokenRepository, props);
        authService = new AuthService(usuarioRepository, passwordEncoder, jwtTokenService, refreshTokenService);
    }

    @Test
    @DisplayName("Deve autenticar usuário válido e retornar Access Token JWT + Refresh Token")
    void deveAutenticarComSucesso() {
        // ARRANGE
        Usuario admin = Usuario.builder()
                .idUsuario(1L)
                .nome("Admin")
                .email("admin@socialconnect.org")
                .senhaHash(passwordEncoder.encode("Admin@123"))
                .role(RoleUsuario.ADMIN)
                .ativo(true)
                .dataCadastro(LocalDate.now())
                .build();

        Mockito.when(usuarioRepository.findByEmailIgnoreCase("admin@socialconnect.org"))
                .thenReturn(Optional.of(admin));
        Mockito.when(jwtTokenService.gerarAccessToken(admin)).thenReturn("jwt-access-token-simulado");
        Mockito.when(jwtTokenService.getAccessTokenExpirationSeconds()).thenReturn(900L);
        Mockito.when(refreshTokenRepository.save(Mockito.any(RefreshToken.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        // ACT
        TokenResponseDTO resposta = authService.autenticar(new LoginRequestDTO("admin@socialconnect.org", "Admin@123"));

        // ASSERT
        Assertions.assertNotNull(resposta);
        Assertions.assertEquals("jwt-access-token-simulado", resposta.accessToken());
        Assertions.assertNotNull(resposta.refreshToken());
        Assertions.assertEquals("Bearer", resposta.tokenType());
        Assertions.assertEquals(900L, resposta.expiresIn());
        Assertions.assertEquals(RoleUsuario.ADMIN, resposta.usuario().role());
    }

    @Test
    @DisplayName("Deve lançar CredenciaisInvalidasException quando a senha estiver incorreta")
    void deveRejeitarSenhaIncorreta() {
        // ARRANGE
        Usuario admin = Usuario.builder()
                .idUsuario(1L)
                .nome("Admin")
                .email("admin@socialconnect.org")
                .senhaHash(passwordEncoder.encode("Admin@123"))
                .role(RoleUsuario.ADMIN)
                .ativo(true)
                .dataCadastro(LocalDate.now())
                .build();

        Mockito.when(usuarioRepository.findByEmailIgnoreCase("admin@socialconnect.org"))
                .thenReturn(Optional.of(admin));

        // ACT & ASSERT
        Assertions.assertThrows(CredenciaisInvalidasException.class, () ->
                authService.autenticar(new LoginRequestDTO("admin@socialconnect.org", "SenhaErrada")));
    }

    @Test
    @DisplayName("Deve rotacionar Refresh Token válido (invalidar antigo e emitir novo par)")
    void deveRotacionarRefreshTokenValido() {
        // ARRANGE
        Usuario coord = Usuario.builder()
                .idUsuario(2L)
                .nome("Coordenadora")
                .email("coordenador@socialconnect.org")
                .senhaHash("hash")
                .role(RoleUsuario.COORDENADOR)
                .ativo(true)
                .dataCadastro(LocalDate.now())
                .build();

        RefreshToken tokenAntigo = RefreshToken.builder()
                .idRefreshToken(10L)
                .token("token-antigo-valido")
                .usuario(coord)
                .dataCriacao(Instant.now().minusSeconds(60))
                .dataExpiracao(Instant.now().plusSeconds(3600))
                .revogado(false)
                .build();

        Mockito.when(refreshTokenRepository.findByTokenWithUsuario("token-antigo-valido"))
                .thenReturn(Optional.of(tokenAntigo));
        Mockito.when(refreshTokenRepository.save(Mockito.any(RefreshToken.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        Mockito.when(jwtTokenService.gerarAccessToken(coord)).thenReturn("novo-jwt-access-token");
        Mockito.when(jwtTokenService.getAccessTokenExpirationSeconds()).thenReturn(900L);

        // ACT
        TokenResponseDTO resposta = authService.renovarToken(new RefreshTokenRequestDTO("token-antigo-valido"));

        // ASSERT
        Assertions.assertTrue(tokenAntigo.isRevogado(), "O token antigo deve ser marcado como revogado na rotação");
        Assertions.assertEquals("novo-jwt-access-token", resposta.accessToken());
        Assertions.assertNotEquals("token-antigo-valido", resposta.refreshToken(), "Um novo refresh token deve ser gerado");
    }

    @Test
    @DisplayName("Deve revogar todas as sessões do usuário ao detectar reuso de Refresh Token já revogado")
    void deveDetectarReusoDeRefreshTokenRevogado() {
        // ARRANGE
        Usuario admin = Usuario.builder()
                .idUsuario(1L)
                .nome("Admin")
                .email("admin@socialconnect.org")
                .senhaHash("hash")
                .role(RoleUsuario.ADMIN)
                .ativo(true)
                .dataCadastro(LocalDate.now())
                .build();

        RefreshToken tokenJaRevogado = RefreshToken.builder()
                .idRefreshToken(11L)
                .token("token-ja-usado")
                .usuario(admin)
                .dataCriacao(Instant.now().minusSeconds(120))
                .dataExpiracao(Instant.now().plusSeconds(3600))
                .revogado(true)
                .build();

        Mockito.when(refreshTokenRepository.findByTokenWithUsuario("token-ja-usado"))
                .thenReturn(Optional.of(tokenJaRevogado));

        // ACT & ASSERT
        Assertions.assertThrows(RefreshTokenInvalidoException.class, () ->
                authService.renovarToken(new RefreshTokenRequestDTO("token-ja-usado")));

        Mockito.verify(refreshTokenRepository, Mockito.times(1)).revogarTodosDoUsuario(admin);
    }
}
