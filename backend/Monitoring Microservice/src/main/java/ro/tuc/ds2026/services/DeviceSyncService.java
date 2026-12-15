package ro.tuc.ds2026.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.tuc.ds2026.entities.MonitoredDevice;
import ro.tuc.ds2026.messaging.SyncEvent;
import ro.tuc.ds2026.messaging.SyncTopology;
import ro.tuc.ds2026.repositories.HourlyConsumptionRepository;
import ro.tuc.ds2026.repositories.MeasurementRepository;
import ro.tuc.ds2026.repositories.MonitoredDeviceRepository;

@Service
public class DeviceSyncService {
    private static final Logger LOGGER = LoggerFactory.getLogger(DeviceSyncService.class);

    private final MonitoredDeviceRepository devices;
    private final MeasurementRepository measurements;
    private final HourlyConsumptionRepository hourly;

    public DeviceSyncService(MonitoredDeviceRepository devices, MeasurementRepository measurements,
                             HourlyConsumptionRepository hourly) {
        this.devices = devices;
        this.measurements = measurements;
        this.hourly = hourly;
    }

    @Transactional
    public void apply(SyncEvent event) {
        if (event.getType() == null || event.getEntityId() == null) {
            throw new IllegalArgumentException("Event without type or id");
        }
        switch (event.getType()) {
            case SyncTopology.DEVICE_CREATED, SyncTopology.DEVICE_UPDATED -> {
                devices.save(new MonitoredDevice(event.getEntityId(), event.getUserId(),
                        event.getName(), event.getMaxConsumption()));
                LOGGER.info("Synchronized device {} (owner {})", event.getEntityId(), event.getUserId());
            }
            case SyncTopology.DEVICE_DELETED -> {
                measurements.deleteByDeviceId(event.getEntityId());
                hourly.deleteByDeviceId(event.getEntityId());
                devices.deleteById(event.getEntityId());
                LOGGER.info("Removed device {} and its consumption data", event.getEntityId());
            }
            default -> throw new IllegalArgumentException("Unknown event type: " + event.getType());
        }
    }
}
