package ro.tuc.ds2026.entities;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "monitored_devices")
public class MonitoredDevice {
    @Id
    private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    @Column(length = 120)
    private String name;

    @Column(name = "max_consumption", precision = 12, scale = 3)
    private BigDecimal maxConsumption;

    public MonitoredDevice() { }

    public MonitoredDevice(UUID id, UUID userId, String name, BigDecimal maxConsumption) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.maxConsumption = maxConsumption;
    }

    public UUID getId() { return id; }

    public void setId(UUID id) { this.id = id; }

    public UUID getUserId() { return userId; }

    public void setUserId(UUID userId) { this.userId = userId; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public BigDecimal getMaxConsumption() { return maxConsumption; }

    public void setMaxConsumption(BigDecimal maxConsumption) { this.maxConsumption = maxConsumption; }
}
