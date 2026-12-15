package ro.tuc.ds2026.repositories;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import ro.tuc.ds2026.entities.HourlyConsumption;

import jakarta.persistence.LockModeType;

public interface HourlyConsumptionRepository extends JpaRepository<HourlyConsumption, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<HourlyConsumption> findByDeviceIdAndHourStart(UUID deviceId, Instant hourStart);

    List<HourlyConsumption> findByDeviceIdInAndHourStartGreaterThanEqualAndHourStartLessThan(
            Collection<UUID> deviceIds, Instant from, Instant to);

    void deleteByDeviceId(UUID deviceId);
}
