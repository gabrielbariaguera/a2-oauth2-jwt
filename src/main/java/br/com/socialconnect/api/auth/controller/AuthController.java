package br.com.socialconnect.api.auth.controller;

import br.com.socialconnect.api.auth.dto.LoginRequestDTO;
import br.com.socialconnect.api.auth.dto.RefreshTokenRequestDTO;
import br.com.socialconnect.api.auth.dto.TokenResponseDTO;
import br.com.socialconnect.api.auth.dto.UsuarioResponseDTO;
import br.com.socialconnect.api.auth.service.AuthService;
import br.com.socialconnect.api.config.OpenApiConfig;
import br.com.socialconnect.api.exception.ProblemDetail;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticação (OAuth2 / JWT)", description = "Endpoints de login, renovação (Refresh Token Rotation), revogação (Logout) e perfil autenticado")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(
            summary = "Autentica usuário e emite Access Token JWT + Refresh Token",
            description = "Valida as credenciais (e-mail e senha) e retorna um par de tokens: Access Token JWT assinado (HS256) de curta duração e Refresh Token opaco persistido."
    )
    @ApiResponse(responseCode = "200", description = "Autenticação realizada com sucesso")
    @ApiResponse(responseCode = "400", description = "Dados de login malformados",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Credenciais inválidas",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<TokenResponseDTO> login(@Valid @RequestBody LoginRequestDTO dto) {
        return ResponseEntity.ok(authService.autenticar(dto));
    }

    @PostMapping("/refresh")
    @Operation(
            summary = "Renova o Access Token usando um Refresh Token válido (Refresh Token Rotation)",
            description = "Invalida o Refresh Token enviado e emite um novo Access Token JWT e um novo Refresh Token. Caso um Refresh Token já utilizado seja reenviado (ataque de replay), todos os tokens do usuário são revogados automaticamente."
    )
    @ApiResponse(responseCode = "200", description = "Tokens renovados com sucesso")
    @ApiResponse(responseCode = "400", description = "Requisição inválida",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Refresh Token inválido, expirado ou já revogado",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<TokenResponseDTO> refresh(@Valid @RequestBody RefreshTokenRequestDTO dto) {
        return ResponseEntity.ok(authService.renovarToken(dto));
    }

    @PostMapping("/logout")
    @Operation(
            summary = "Revoga um Refresh Token (Logout)",
            description = "Marca o Refresh Token informado como revogado no banco de dados, impedindo futuras renovações de sessão."
    )
    @ApiResponse(responseCode = "204", description = "Refresh Token revogado com sucesso")
    @ApiResponse(responseCode = "401", description = "Refresh Token não encontrado",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequestDTO dto) {
        authService.logout(dto);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
    @Operation(
            summary = "Retorna os dados do usuário autenticado",
            description = "Extrai o subject (e-mail) diretamente do JWT validado pelo OAuth2 Resource Server."
    )
    @ApiResponse(responseCode = "200", description = "Perfil do usuário retornado com sucesso")
    @ApiResponse(responseCode = "401", description = "Token JWT ausente ou inválido",
            content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<UsuarioResponseDTO> me(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(authService.buscarPerfilPorEmail(jwt.getSubject()));
    }
}
