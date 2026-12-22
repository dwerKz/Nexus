package ro.tuc.ds2026.repositories;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.tuc.ds2026.entities.MaintenanceWindow;

public interface MaintenanceWindowRepository extends JpaRepository<MaintenanceWindow, UUID> {
    @Query("select count(w) from MaintenanceWindow w where (w.hostId is null or w.hostId = :hostId) " +
            "and w.startsAt <= :now and w.endsAt > :now")
    long countActive(@Param("hostId") UUID hostId, @Param("now") Instant now);

    List<MaintenanceWindow> findByEndsAtAfterOrderByStartsAtAsc(Instant after);
}
