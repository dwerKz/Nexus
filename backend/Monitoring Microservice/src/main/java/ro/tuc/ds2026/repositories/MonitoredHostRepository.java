package ro.tuc.ds2026.repositories;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.tuc.ds2026.entities.MonitoredHost;

public interface MonitoredHostRepository extends JpaRepository<MonitoredHost, UUID> {
    long countByStatus(String status);

    List<MonitoredHost> findByStatusAndLastSeenBefore(String status, Instant before);
}
