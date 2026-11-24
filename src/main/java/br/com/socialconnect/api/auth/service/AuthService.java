package br.com.socialconnect.api.auth.service;

import br.com.socialconnect.api.auth.dto.LoginRequestDTO;
import br.com.socialconnect.api.auth.dto.RefreshTokenRequestDTO;
import br.com.socialconnect.api.auth.dto.TokenResponseDTO;
import br.com.socialconnect.api.auth.dto.UsuarioResponseDTO;
import br.com.socialconnect.api.auth.model.RefreshToken;
import br.com.socialconnect.api.auth.model.Usuario;
import br.com.socialconnect.api.auth.repository.UsuarioRepository;
import br.com.socialconnect.api.exception.CredenciaisInvalidasException;
import br.com.socialconnect.api.exception.RecursoNaoEncontradoException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(UsuarioRepository usuarioRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenService jwtTokenService,
                       RefreshTokenService refreshTokenService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public TokenResponseDTO autenticar(LoginRequestDTO dto) {
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(dto.email())
                .orElseThrow(() -> new CredenciaisInvalidasException("E-mail ou senha inválidos."));

        if (!usuario.isAtivo() || !passwordEncoder.matches(dto.senha(), usuario.getSenhaHash())) {
            throw new CredenciaisInvalidasException("E-mail ou senha inválidos.");
        }

        String accessToken = jwtTokenService.gerarAccessToken(usuario);
        RefreshToken refreshToken = refreshTokenService.criarRefreshToken(usuario);

        return construirTokenResponse(usuario, accessToken, refreshToken.getToken());
    }

    @Transactional(noRollbackFor = br.com.socialconnect.api.exception.RefreshTokenInvalidoException.class)
    public TokenResponseDTO renovarToken(RefreshTokenRequestDTO dto) {
        RefreshToken novoRefreshToken = refreshTokenService.rotacionarRefreshToken(dto.refreshToken());
        Usuario usuario = novoRefreshToken.getUsuario();
        String novoAccessToken = jwtTokenService.gerarAccessToken(usuario);

        return construirTokenResponse(usuario, novoAccessToken, novoRefreshToken.getToken());
    }

    @Transactional
    public void logout(RefreshTokenRequestDTO dto) {
        refreshTokenService.revogarToken(dto.refreshToken());
    }

    @Transactional(readOnly = true)
    public UsuarioResponseDTO buscarPerfilPorEmail(String email) {
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário autenticado não encontrado."));
        return UsuarioResponseDTO.fromEntity(usuario);
    }

    private TokenResponseDTO construirTokenResponse(Usuario usuario, String accessToken, String refreshToken) {
        return new TokenResponseDTO(
                accessToken,
                refreshToken,
                "Bearer",
                jwtTokenService.getAccessTokenExpirationSeconds(),
                new TokenResponseDTO.UsuarioResumoDTO(
                        usuario.getIdUsuario(),
                        usuario.getNome(),
                        usuario.getEmail(),
                        usuario.getRole()
                )
        );
    }
}
