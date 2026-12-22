package ro.tuc.ds2026.repositories;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.tuc.ds2026.entities.SecurityEvent;

public interface SecurityEventRepository extends JpaRepository<SecurityEvent, UUID> {
    boolean existsByEventId(UUID eventId);

    List<SecurityEvent> findTop100ByHostIdOrderByOccurredAtDesc(UUID hostId);

    List<SecurityEvent> findTop100ByOrderByOccurredAtDesc();

    @Query("select count(e) from SecurityEvent e where e.hostId = :hostId " +
            "and upper(e.eventType) in :eventTypes and e.occurredAt >= :after")
    long countAuthenticationFailures(@Param("hostId") UUID hostId,
                                     @Param("eventTypes") List<String> eventTypes,
                                     @Param("after") Instant after);

    @Query("select count(e) from SecurityEvent e where e.hostId = :hostId and e.username = :username " +
            "and upper(e.eventType) in :eventTypes and e.occurredAt >= :after")
    long countAuthenticationFailuresForUser(@Param("hostId") UUID hostId,
                                            @Param("username") String username,
                                            @Param("eventTypes") List<String> eventTypes,
                                            @Param("after") Instant after);

    @Query("select count(distinct e.sourceIp) from SecurityEvent e where e.hostId = :hostId " +
            "and upper(e.eventType) in :eventTypes and e.occurredAt >= :after and e.sourceIp is not null")
    long countDistinctSourceIps(@Param("hostId") UUID hostId,
                                @Param("eventTypes") List<String> eventTypes,
                                @Param("after") Instant after);

    @Modifying
    @Query("delete from SecurityEvent e where e.occurredAt < :before")
    int deleteOlderThan(@Param("before") Instant before);

    @Modifying
    @Query("delete from SecurityEvent e where e.hostId = :hostId")
    void deleteAllForHost(@Param("hostId") UUID hostId);
}
