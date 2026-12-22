package ro.tuc.ds2026.dtos;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record InfrastructureMetricRequest(
        UUID eventId,
        @NotNull UUID hostId,
        @NotBlank String eventType,
        @NotNull Instant timestamp,
        @NotNull @DecimalMin("0") @DecimalMax("100") Double cpuPercent,
        @NotNull @DecimalMin("0") @DecimalMax("100") Double ramPercent,
        @NotNull @DecimalMin("0") @DecimalMax("100") Double diskPercent,
        @DecimalMin("0") Double networkRxMbps,
        @DecimalMin("0") Double networkTxMbps,
        @DecimalMin("0") Double apiResponseMs,
        Boolean serverAvailable,
        Boolean applicationAvailable,
        Boolean simulated,
        String source,
        Map<String, Object> payload
) {}
