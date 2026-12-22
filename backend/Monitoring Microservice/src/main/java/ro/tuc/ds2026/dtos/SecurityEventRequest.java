package ro.tuc.ds2026.dtos;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SecurityEventRequest(
        UUID eventId,
        @NotNull UUID hostId,
        @NotBlank @Size(max=100) String eventType,
        @NotNull Instant timestamp,
        @Size(max=120) String username,
        @Size(max=64) String sourceIp,
        @Size(max=40) String outcome,
        @Size(max=2000) String details,
        Boolean simulated,
        @Size(max=255) String source
) {}
