package ro.tuc.ds2026.repositories;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.tuc.ds2026.entities.MonitoredDevice;

public interface MonitoredDeviceRepository extends JpaRepository<MonitoredDevice, UUID> {

    List<MonitoredDevice> findByUserId(UUID userId);
}
