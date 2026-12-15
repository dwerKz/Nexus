package ro.tuc.ds2026.dtos;

import java.math.BigDecimal;
import java.util.UUID;

public class DeviceResponseDTO {
    private UUID id;
    private String name;
    private BigDecimal maxConsumption;
    private String description;
    private UUID userId;

    public DeviceResponseDTO() { }

    public DeviceResponseDTO(UUID id, String name, BigDecimal maxConsumption, String description, UUID userId) {
        this.id = id;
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
