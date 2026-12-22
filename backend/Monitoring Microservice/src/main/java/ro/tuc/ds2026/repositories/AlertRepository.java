package ro.tuc.ds2026.repositories;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.tuc.ds2026.entities.Alert;

public interface AlertRepository extends JpaRepository<Alert, UUID> {
    boolean existsByHostIdAndCategoryAndCreatedAtAfter(UUID hostId, String category, Instant after);

    List<Alert> findBySourceEventIdIn(Collection<UUID> sourceEventIds);

    long countByCategory(String category);

    long countByStatus(String status);

    @Modifying
    @Query("delete from Alert a where a.hostId = :hostId")
    void deleteAllForHost(@Param("hostId") UUID hostId);
}
