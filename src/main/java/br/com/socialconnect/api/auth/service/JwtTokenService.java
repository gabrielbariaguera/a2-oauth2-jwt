package br.com.socialconnect.api.auth.service;

import br.com.socialconnect.api.auth.config.JwtProperties;
import br.com.socialconnect.api.auth.model.Usuario;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Serviço responsável pela geração e assinatura de Access Tokens JWT
 * utilizando o {@link JwtEncoder} padrão do Spring Security OAuth2 Resource Server (Nimbus JOSE + JWT).
 */
@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final JwtProperties jwtProperties;

    public JwtTokenService(JwtEncoder jwtEncoder, JwtProperties jwtProperties) {
        this.jwtEncoder = jwtEncoder;
        this.jwtProperties = jwtProperties;
    }

    public String gerarAccessToken(Usuario usuario) {
        Instant agora = Instant.now();
        Instant expiracao = agora.plusSeconds(jwtProperties.accessTokenExpirationSeconds());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.issuer())
                .issuedAt(agora)
                .expiresAt(expiracao)
                .id(UUID.randomUUID().toString())
                .subject(usuario.getEmail())
                .claim("userId", usuario.getIdUsuario())
                .claim("nome", usuario.getNome())
                .claim("role", usuario.getRole().name())
                .claim("roles", List.of(usuario.getRole().name()))
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256)
                .type("JWT")
                .build();

        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public long getAccessTokenExpirationSeconds() {
        return jwtProperties.accessTokenExpirationSeconds();
    }
}
