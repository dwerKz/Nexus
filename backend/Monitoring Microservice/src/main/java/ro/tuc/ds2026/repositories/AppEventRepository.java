package ro.tuc.ds2026.repositories;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.tuc.ds2026.entities.AppEvent;

public interface AppEventRepository extends JpaRepository<AppEvent, UUID> {
    boolean existsByEventId(UUID eventId);

    @Modifying
    @Query("delete from AppEvent e where e.occurredAt < :before")
    int deleteOlderThan(@Param("before") Instant before);

    @Modifying
    @Query("delete from AppEvent e where e.hostId = :hostId")
    void deleteAllForHost(@Param("hostId") UUID hostId);
}
