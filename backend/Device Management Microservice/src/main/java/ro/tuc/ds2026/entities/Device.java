package ro.tuc.ds2026.entities;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "devices")
public class Device {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "max_consumption", nullable = false, precision = 12, scale = 3)
    private BigDecimal maxConsumption;

    @Column(length = 500)
    private String description;

    @Column(name = "user_id")
    private UUID userId;

    public Device() { }

    public Device(String name, BigDecimal maxConsumption, String description, UUID userId) {
        this.name = name;
        this.maxConsumption = maxConsumption;
        this.description = description;
        this.userId = userId;
    }

    public UUID getId() { return id; }

    public void setId(UUID id) { this.id = id; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public BigDecimal getMaxConsumption() { return maxConsumption; }

    public void setMaxConsumption(BigDecimal maxConsumption) { this.maxConsumption = maxConsumption; }

    public String getDescription() { return description; }

    public void setDescription(String description) { this.description = description; }

    public UUID getUserId() { return userId; }

    public void setUserId(UUID userId) { this.userId = userId; }
}
