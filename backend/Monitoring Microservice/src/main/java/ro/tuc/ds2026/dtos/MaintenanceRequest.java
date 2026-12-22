package ro.tuc.ds2026.dtos;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MaintenanceRequest(
        UUID hostId,
        @NotNull Instant startsAt,
        @NotNull Instant endsAt,
        @Size(max = 255) String reason
) {}
