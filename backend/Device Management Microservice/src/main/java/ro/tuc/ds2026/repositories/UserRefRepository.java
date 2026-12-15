package ro.tuc.ds2026.repositories;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.tuc.ds2026.entities.UserRef;

public interface UserRefRepository extends JpaRepository<UserRef, UUID> {
}
