package ro.tuc.ds2026.services;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.tuc.ds2026.entities.HourlyConsumption;
import ro.tuc.ds2026.entities.Measurement;
import ro.tuc.ds2026.entities.MonitoredDevice;
import ro.tuc.ds2026.messaging.DataMessage;
import ro.tuc.ds2026.messaging.NotificationPublisher;
import ro.tuc.ds2026.messaging.OverconsumptionAlert;
import ro.tuc.ds2026.repositories.HourlyConsumptionRepository;
import ro.tuc.ds2026.repositories.MeasurementRepository;
import ro.tuc.ds2026.repositories.MonitoredDeviceRepository;

@Service
public class MeasurementService {
    private static final Logger LOGGER = LoggerFactory.getLogger(MeasurementService.class);

    private final MonitoredDeviceRepository devices;
    private final MeasurementRepository measurements;
    private final HourlyConsumptionRepository hourly;
    private final NotificationPublisher notifications;

    public MeasurementService(MonitoredDeviceRepository devices, MeasurementRepository measurements,
                              HourlyConsumptionRepository hourly, NotificationPublisher notifications) {
        this.devices = devices;
        this.measurements = measurements;
        this.hourly = hourly;
        this.notifications = notifications;
    }

    @Transactional
    public boolean process(DataMessage message) {
        if (message.getTimestamp() == null || message.getDeviceId() == null || message.getMeasurementValue() == null) {
            throw new IllegalArgumentException("timestamp, device_id and measurement_value are required");
        }
        BigDecimal value = message.getMeasurementValue();
        if (value.signum() < 0) {
            throw new IllegalArgumentException("measurement_value must not be negative");
        }
        UUID deviceId = UUID.fromString(message.getDeviceId());
        Instant measuredAt = parseTimestamp(message.getTimestamp());

        MonitoredDevice device = devices.findById(deviceId).orElse(null);
        if (device == null) {
            LOGGER.warn("Ignoring reading of unknown device {}", deviceId);
            return false;
        }
        if (measurements.existsByDeviceIdAndMeasuredAt(deviceId, measuredAt)) {
            LOGGER.info("Ignoring duplicate reading of device {} at {}", deviceId, measuredAt);
            return false;
        }

        measurements.save(new Measurement(deviceId, measuredAt, value));

        Instant hourStart = measuredAt.truncatedTo(ChronoUnit.HOURS);
        HourlyConsumption row = hourly.findByDeviceIdAndHourStart(deviceId, hourStart)
                .orElseGet(() -> new HourlyConsumption(deviceId, hourStart));
        BigDecimal before = row.getTotalKwh();
        row.add(value);
        hourly.save(row);
        LOGGER.info("Device {} consumed {} kWh at {} (hour total {} kWh, {} readings)",
                deviceId, value, measuredAt, row.getTotalKwh(), row.getSamples());

        notifyIfLimitCrossed(device, hourStart, before, row.getTotalKwh());
        return true;
    }

    private void notifyIfLimitCrossed(MonitoredDevice device, Instant hourStart, BigDecimal before, BigDecimal after) {
        BigDecimal limit = device.getMaxConsumption();
        if (limit == null || before.compareTo(limit) > 0 || after.compareTo(limit) <= 0) {
            return;
        }
        if (device.getUserId() == null) {
            LOGGER.info("Device {} exceeded its hourly limit but is not assigned to a user", device.getId());
            return;
        }
        LOGGER.warn("Device {} exceeded its hourly limit of {} kWh ({} kWh)", device.getId(), limit, after);
        notifications.publishAfterCommit(OverconsumptionAlert.of(device, hourStart, after));
    }

    private static Instant parseTimestamp(String timestamp) {
        try {
            return OffsetDateTime.parse(timestamp).toInstant();
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid timestamp: " + timestamp, ex);
        }
    }
}
