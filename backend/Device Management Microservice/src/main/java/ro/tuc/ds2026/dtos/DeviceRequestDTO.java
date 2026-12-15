package ro.tuc.ds2026.dtos;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class DeviceRequestDTO {
    @NotBlank
    @Size(max = 120)
    private String name;

    @NotNull
    @DecimalMin(value = "0.001")
    @Digits(integer = 9, fraction = 3)
    private BigDecimal maxConsumption;

    @Size(max = 500)
    private String description;

    private UUID userId;

    public DeviceRequestDTO() { }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public BigDecimal getMaxConsumption() { return maxConsumption; }

    public void setMaxConsumption(BigDecimal maxConsumption) { this.maxConsumption = maxConsumption; }

    public String getDescription() { return description; }

    public void setDescription(String description) { this.description = description; }

    public UUID getUserId() { return userId; }

    public void setUserId(UUID userId) { this.userId = userId; }
}
