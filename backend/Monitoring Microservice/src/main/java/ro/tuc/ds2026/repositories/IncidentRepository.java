package ro.tuc.ds2026.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.tuc.ds2026.entities.Incident;

public interface IncidentRepository extends JpaRepository<Incident, UUID> {
    Optional<Incident> findFirstByAffectedHostAndCategoryAndStatusInOrderByCreatedAtDesc(UUID affectedHost, String category, Collection<String> statuses);

    long countByStatusNotIn(Collection<String> statuses);

    List<Incident> findByAffectedHost(UUID affectedHost);
}
