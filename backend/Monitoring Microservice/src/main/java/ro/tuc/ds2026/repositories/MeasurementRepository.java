package ro.tuc.ds2026.repositories;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.tuc.ds2026.entities.Measurement;

public interface MeasurementRepository extends JpaRepository<Measurement, UUID> {

    boolean existsByDeviceIdAndMeasuredAt(UUID deviceId, Instant measuredAt);

    void deleteByDeviceId(UUID deviceId);
}
