package ro.tuc.ds2026.repositories;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.tuc.ds2026.entities.Credential;

public interface CredentialRepository extends JpaRepository<Credential, UUID> {

    Optional<Credential> findByUsername(String username);

    Optional<Credential> findByUserId(UUID userId);

    boolean existsByUsername(String username);
}
