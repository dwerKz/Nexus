package ro.tuc.ds2026.repositories;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.tuc.ds2026.entities.IncidentHistory;

public interface IncidentHistoryRepository extends JpaRepository<IncidentHistory, UUID> {
    List<IncidentHistory> findByIncidentIdOrderByChangedAtDesc(UUID incidentId);

    @Modifying
    @Query("delete from IncidentHistory h where h.incidentId in :ids")
    void deleteByIncidentIds(@Param("ids") Collection<UUID> ids);
}
