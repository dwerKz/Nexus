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
@Table(name = "hourly_consumption",
        uniqueConstraints = @UniqueConstraint(name = "uk_hourly_device_hour", columnNames = {"device_id", "hour_start"}))
public class HourlyConsumption {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "device_id", nullable = false)
    private UUID deviceId;

    @Column(name = "hour_start", nullable = false)
    private Instant hourStart;

    @Column(name = "total_kwh", nullable = false, precision = 14, scale = 6)
    private BigDecimal totalKwh = BigDecimal.ZERO;

    @Column(nullable = false)
    private int samples;

    public HourlyConsumption() { }

    public HourlyConsumption(UUID deviceId, Instant hourStart) {
        this.deviceId = deviceId;
        this.hourStart = hourStart;
    }

    public void add(BigDecimal value) {
        this.totalKwh = this.totalKwh.add(value);
        this.samples++;
    }

    public UUID getId() { return id; }

    public UUID getDeviceId() { return deviceId; }

    public Instant getHourStart() { return hourStart; }

    public BigDecimal getTotalKwh() { return totalKwh; }

    public int getSamples() { return samples; }
}
