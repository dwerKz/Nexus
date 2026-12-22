package ro.tuc.ds2026.dtos;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DetectionRuleRequest(
        UUID id,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Pattern(regexp = "INFRASTRUCTURE|SECURITY") String category,
        Boolean enabled,
        @Size(max = 4000) String parametersJson,
        @Pattern(regexp = "LOW|MEDIUM|HIGH|CRITICAL") String severity,
        UUID hostId
) {}
