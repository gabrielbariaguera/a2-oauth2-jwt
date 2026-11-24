package br.com.socialconnect.api.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Credenciais de autenticação para emissão de tokens JWT")
public record LoginRequestDTO(
        @Schema(description = "E-mail do usuário cadastrado", example = "admin@socialconnect.org")
        @NotBlank(message = "{auth.email.obrigatorio}")
        @Email(message = "{auth.email.invalido}")
        String email,

        @Schema(description = "Senha do usuário", example = "Admin@123")
        @NotBlank(message = "{auth.senha.obrigatoria}")
        String senha
) {
}
