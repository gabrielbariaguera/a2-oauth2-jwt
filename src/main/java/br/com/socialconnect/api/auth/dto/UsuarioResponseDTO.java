package br.com.socialconnect.api.auth.dto;

import br.com.socialconnect.api.auth.model.RoleUsuario;
import br.com.socialconnect.api.auth.model.Usuario;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

@Schema(description = "Perfil completo do usuário autenticado")
public record UsuarioResponseDTO(
        @Schema(example = "1") Long idUsuario,
        @Schema(example = "Administrador SocialConnect") String nome,
        @Schema(example = "admin@socialconnect.org") String email,
        @Schema(example = "ADMIN") RoleUsuario role,
        @Schema(example = "true") boolean ativo,
        @Schema(example = "2026-11-23") LocalDate dataCadastro
) {
    public static UsuarioResponseDTO fromEntity(Usuario usuario) {
        return new UsuarioResponseDTO(
                usuario.getIdUsuario(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getRole(),
                usuario.isAtivo(),
                usuario.getDataCadastro()
        );
    }
}
