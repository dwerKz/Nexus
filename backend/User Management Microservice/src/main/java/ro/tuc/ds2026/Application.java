package ro.tuc.ds2026;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import ro.tuc.ds2026.entities.Role;
import ro.tuc.ds2026.entities.User;
import ro.tuc.ds2026.repositories.UserRepository;

@SpringBootApplication
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

    @Bean
    CommandLineRunner seedAdminProfile(UserRepository repository, Environment env) {
        return args -> {
            String username = env.getProperty("ADMIN_USERNAME", "admin");
            if (repository.existsByUsername(username)) {
                return;
            }
            String email = env.getProperty("ADMIN_EMAIL", "admin@example.com");
            User admin = new User(username, email, Role.ADMIN);
            admin.setId(UUID.nameUUIDFromBytes(("ds2026-admin:" + username).getBytes(StandardCharsets.UTF_8)));
            repository.save(admin);
        };
    }
}
