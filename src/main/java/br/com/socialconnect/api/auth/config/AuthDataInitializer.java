package br.com.socialconnect.api.auth.config;

import br.com.socialconnect.api.auth.model.RoleUsuario;
import br.com.socialconnect.api.auth.model.Usuario;
import br.com.socialconnect.api.auth.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Inicializa os usuários padrão do Mini-Laboratório de OAuth2 e JWT na inicialização
 * caso ainda não existam no banco de dados.
 */
@Component
public class AuthDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AuthDataInitializer.class);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthDataInitializer(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        criarUsuarioSeNaoExistir(
                "Administrador SocialConnect",
                "admin@socialconnect.org",
                "Admin@123",
                RoleUsuario.ADMIN
        );
        criarUsuarioSeNaoExistir(
                "Coordenadora Social",
                "coordenador@socialconnect.org",
                "Coord@123",
                RoleUsuario.COORDENADOR
        );
        criarUsuarioSeNaoExistir(
                "Voluntário de Atendimento",
                "voluntario@socialconnect.org",
                "Volunt@123",
                RoleUsuario.VOLUNTARIO
        );
    }

    private void criarUsuarioSeNaoExistir(String nome, String email, String senhaPura, RoleUsuario role) {
        if (!usuarioRepository.existsByEmailIgnoreCase(email)) {
            Usuario usuario = Usuario.builder()
                    .nome(nome)
                    .email(email)
                    .senhaHash(passwordEncoder.encode(senhaPura))
                    .role(role)
                    .ativo(true)
                    .dataCadastro(LocalDate.now())
                    .build();
            usuarioRepository.save(usuario);
            log.info("[OAuth2/JWT Mini-Lab] Usuário padrão criado: {} (Role: {})", email, role);
        }
    }
}
