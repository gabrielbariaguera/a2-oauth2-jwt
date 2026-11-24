package br.com.socialconnect.api.auth.dto;

import br.com.socialconnect.api.auth.model.RoleUsuario;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resposta padrão OAuth2 com Access Token JWT e Refresh Token rotacionável")
public record TokenResponseDTO(
        @Schema(description = "Access Token JWT assinado (curta duração)", example = "eyJhbGciOiJIUzI1NiJ9...")
        String accessToken,

        @Schema(description = "Refresh Token opaco persistido para renovação e revogação", example = "550e8400-e29b-41d4-a716-446655440000")
        String refreshToken,

        @Schema(description = "Tipo do token conforme RFC 6750", example = "Bearer")
        String tokenType,

        @Schema(description = "Tempo de expiração do Access Token em segundos", example = "900")
        long expiresIn,

        @Schema(description = "Dados resumidos do usuário autenticado")
        UsuarioResumoDTO usuario
) {
    public record UsuarioResumoDTO(
            Long idUsuario,
            String nome,
            String email,
            RoleUsuario role
    ) {
    }
}
