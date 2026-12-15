package ro.tuc.ds2026.entities;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "measurements",
        uniqueConstraints = @UniqueConstraint(name = "uk_measurement_device_time", columnNames = {"device_id", "measured_at"}))
public class Measurement {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "device_id", nullable = false)
    private UUID deviceId;

    @Column(name = "measured_at", nullable = false)
    private Instant measuredAt;

    @Column(name = "value_kwh", nullable = false, precision = 14, scale = 6)
    private BigDecimal valueKwh;

    public Measurement() { }

    public Measurement(UUID deviceId, Instant measuredAt, BigDecimal valueKwh) {
        this.deviceId = deviceId;
        this.measuredAt = measuredAt;
        this.valueKwh = valueKwh;
    }

    public UUID getId() { return id; }

    public UUID getDeviceId() { return deviceId; }

    public Instant getMeasuredAt() { return measuredAt; }

    public BigDecimal getValueKwh() { return valueKwh; }
}
