package br.com.socialconnect.api.auth.service;

import br.com.socialconnect.api.auth.config.JwtProperties;
import br.com.socialconnect.api.auth.model.RefreshToken;
import br.com.socialconnect.api.auth.model.Usuario;
import br.com.socialconnect.api.auth.repository.RefreshTokenRepository;
import br.com.socialconnect.api.exception.RefreshTokenInvalidoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * Gerencia o ciclo de vida dos Refresh Tokens:
 * criação, validação, rotação (Refresh Token Rotation) e revogação (Logout / detecção de reuso).
 */
@Service
public class RefreshTokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties jwtProperties;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, JwtProperties jwtProperties) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtProperties = jwtProperties;
    }

    @Transactional
    public RefreshToken criarRefreshToken(Usuario usuario) {
        Instant agora = Instant.now();
        RefreshToken refreshToken = RefreshToken.builder()
                .token(gerarValorTokenSeguro())
                .usuario(usuario)
                .dataCriacao(agora)
                .dataExpiracao(agora.plusSeconds(jwtProperties.refreshTokenExpirationSeconds()))
                .revogado(false)
                .build();
        return refreshTokenRepository.save(refreshToken);
    }

    /**
     * Valida e consome o refresh token atual, aplicando Refresh Token Rotation:
     *<ul>
     *  <li>Se o token não existir → 401</li>
     *  <li>Se o token já estiver revogado (tentativa de replay/reuso) → revoga todos os tokens do usuário por segurança e lança 401</li>
     *  <li>Se o token estiver expirado → marca como revogado e lança 401</li>
     *  <li>Se válido → revoga o token atual e emite um novo RefreshToken</li>
     *</ul>
     */
    @Transactional(noRollbackFor = RefreshTokenInvalidoException.class)
    public RefreshToken rotacionarRefreshToken(String tokenValue) {
        RefreshToken tokenAtual = refreshTokenRepository.findByTokenWithUsuario(tokenValue)
                .orElseThrow(() -> new RefreshTokenInvalidoException("Refresh token inválido ou não encontrado."));

        if (tokenAtual.isRevogado()) {
            // Detecção de reuso de Refresh Token (RFC 6819 / OAuth 2.0 Security Best Current Practice):
            // invalida toda a família de tokens ativos desse usuário
            refreshTokenRepository.revogarTodosDoUsuario(tokenAtual.getUsuario());
            throw new RefreshTokenInvalidoException("Refresh token já foi utilizado ou revogado. Por segurança, todas as sessões foram encerradas.");
        }

        if (tokenAtual.isExpirado()) {
            tokenAtual.setRevogado(true);
            refreshTokenRepository.save(tokenAtual);
            throw new RefreshTokenInvalidoException("Refresh token expirado. Realize login novamente.");
        }

        if (!tokenAtual.getUsuario().isAtivo()) {
            tokenAtual.setRevogado(true);
            refreshTokenRepository.save(tokenAtual);
            throw new RefreshTokenInvalidoException("Usuário inativo.");
        }

        // Revoga o token utilizado (rotação) e emite um novo
        tokenAtual.setRevogado(true);
        refreshTokenRepository.save(tokenAtual);

        return criarRefreshToken(tokenAtual.getUsuario());
    }

    @Transactional
    public void revogarToken(String tokenValue) {
        RefreshToken token = refreshTokenRepository.findByTokenWithUsuario(tokenValue)
                .orElseThrow(() -> new RefreshTokenInvalidoException("Refresh token inválido ou não encontrado."));
        token.setRevogado(true);
        refreshTokenRepository.save(token);
    }

    private String gerarValorTokenSeguro() {
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        String sufixo = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        return UUID.randomUUID() + "." + sufixo;
    }
}
