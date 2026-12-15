package ro.tuc.ds2026.repositories;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.tuc.ds2026.entities.User;

public interface UserRepository extends JpaRepository<User, UUID> {

    boolean existsByUsername(String username);
}
