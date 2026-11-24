package br.com.socialconnect.api.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Requisição para renovação ou revogação de Refresh Token")
public record RefreshTokenRequestDTO(
        @Schema(description = "Refresh token opaco emitido no login ou na última renovação",
                example = "d9b2d63d-a233-4123-847a-76838923a511.8f9d2a1b4c")
        @NotBlank(message = "{auth.refreshToken.obrigatorio}")
        String refreshToken
) {
}
