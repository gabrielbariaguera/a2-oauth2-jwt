package br.com.socialconnect.api.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@SecurityScheme(
        name = OpenApiConfig.BEARER_AUTH_SCHEME,
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Insira o Access Token JWT obtido em POST /api/v1/auth/login"
)
public class OpenApiConfig {

    public static final String BEARER_AUTH_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI socialConnectOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("SocialConnect API — Mini-Lab A2 (OAuth2 e JWT na Prática)")
                        .version("2.0.0")
                        .description("""
                                API RESTful de gestão para instituições sociais com autenticação OAuth2 Resource Server (JWT), \
                                Refresh Token Rotation, revogação de tokens e controle de acesso baseado em papéis (@PreAuthorize).
                                
                                **Usuários padrão para teste:**
                                - **ADMIN**: `admin@socialconnect.org` / `Admin@123` (Acesso total, inclusive DELETE de beneficiários)
                                - **COORDENADOR**: `coordenador@socialconnect.org` / `Coord@123` (Leitura, cadastro e edição; sem DELETE)
                                - **VOLUNTARIO**: `voluntario@socialconnect.org` / `Volunt@123` (Leitura e cadastro inicial; sem PUT/PATCH/DELETE)
                                """)
                        .contact(new Contact()
                                .name("Grupo Tema 2 — OAuth2 e JWT na Prática")
                                .email("seguranca@socialconnect.org")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH_SCHEME));
    }
}
