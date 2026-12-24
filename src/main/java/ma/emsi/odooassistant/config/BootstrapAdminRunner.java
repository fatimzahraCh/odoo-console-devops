package ma.emsi.odooassistant.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ma.emsi.odooassistant.entity.Role;
import ma.emsi.odooassistant.entity.UserEntity;
import ma.emsi.odooassistant.repository.UserRepository;

@Component
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public BootstrapAdminRunner(UserRepository repository,
                                PasswordEncoder passwordEncoder,
                                @Value("${app.bootstrap-admin.email:}") String email,
                                @Value("${app.bootstrap-admin.password:}") String password) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim();
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (repository.countByRole(Role.ADMIN) > 0 || email.isBlank() || password.isBlank()) {
            return;
        }
        UserEntity entity = repository.findByEmail(email).orElseGet(UserEntity::new);
        entity.setNom(entity.getNom() == null || entity.getNom().isBlank() ? "Administrateur" : entity.getNom());
        entity.setEmail(email);
        entity.setMotDePasseHash(passwordEncoder.encode(password));
        entity.setRole(Role.ADMIN);
        repository.save(entity);
        log.info("Compte administrateur initial cree pour {}.", email);
    }
}
