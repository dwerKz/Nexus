package ro.tuc.ds2026.dtos;

import jakarta.validation.constraints.NotBlank;

public record HostRegistrationRequest(
        @NotBlank String name,
        String hostname,
        String ipAddress,
        String environment,
        boolean monitoringEnabled
) {}
