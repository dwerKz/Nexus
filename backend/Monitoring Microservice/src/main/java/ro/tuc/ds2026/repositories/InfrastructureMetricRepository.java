package ro.tuc.ds2026.repositories;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.tuc.ds2026.entities.InfrastructureMetric;

public interface InfrastructureMetricRepository extends JpaRepository<InfrastructureMetric, UUID> {
    boolean existsByEventId(UUID eventId);

    List<InfrastructureMetric> findTop100ByHostIdOrderByMeasuredAtDesc(UUID hostId);

    List<InfrastructureMetric> findTop100ByOrderByMeasuredAtDesc();

    List<InfrastructureMetric> findByMeasuredAtGreaterThanEqual(Instant since, Pageable pageable);

    List<InfrastructureMetric> findByHostIdAndMeasuredAtGreaterThanEqual(UUID hostId, Instant since, Pageable pageable);

    @Modifying
    @Query("delete from InfrastructureMetric m where m.measuredAt < :before")
    int deleteOlderThan(@Param("before") Instant before);

    @Modifying
    @Query("delete from InfrastructureMetric m where m.hostId = :hostId")
    void deleteAllForHost(@Param("hostId") UUID hostId);
}
