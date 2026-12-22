package ro.tuc.ds2026.dtos;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ApplicationEventRequest(
        UUID eventId,
        @NotNull UUID hostId,
        @NotBlank @Size(max=100) String eventType,
        @NotNull Instant timestamp,
        @NotBlank @Size(max=120) String serviceName,
        @NotBlank @Size(max=40) String status,
        @NotNull Integer responseTimeMs,
        Boolean simulated,
        @Size(max=255) String source,
        Map<String,Object> payload
) {}
