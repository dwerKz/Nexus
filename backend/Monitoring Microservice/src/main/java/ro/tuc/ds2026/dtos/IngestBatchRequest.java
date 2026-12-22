package ro.tuc.ds2026.dtos;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record IngestBatchRequest(
        @NotNull UUID hostId,
        @Valid @Size(max = 500) List<InfrastructureMetricRequest> metrics,
        @Valid @Size(max = 500) List<SecurityEventRequest> securityEvents,
        @Valid @Size(max = 500) List<ApplicationEventRequest> applicationEvents
) {}
