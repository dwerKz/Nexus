package ro.tuc.ds2026;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import ro.tuc.ds2026.entities.Credential;
import ro.tuc.ds2026.entities.Role;
import ro.tuc.ds2026.repositories.CredentialRepository;

@SpringBootApplication
@EnableScheduling
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

    @Bean
    CommandLineRunner seedAdmin(CredentialRepository repository, PasswordEncoder encoder, Environment env) {
        return args -> {
            String username = env.getProperty("security.admin.username", "admin");
            if (repository.existsByUsername(username)) {
                return;
            }
            String password = env.getRequiredProperty("security.admin.password");
            UUID adminId = UUID.nameUUIDFromBytes(("ds2026-admin:" + username).getBytes(StandardCharsets.UTF_8));
            repository.save(new Credential(adminId, username, encoder.encode(password), Role.ADMIN));
        };
    }
}
