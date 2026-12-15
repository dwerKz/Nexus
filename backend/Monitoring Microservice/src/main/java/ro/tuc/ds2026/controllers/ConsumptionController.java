package ro.tuc.ds2026.controllers;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import ro.tuc.ds2026.dtos.DailyConsumptionDTO;
import ro.tuc.ds2026.services.ConsumptionService;

@ApiResponses({
        @ApiResponse(responseCode = "400", description = "Invalid or missing parameter"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid JWT (gateway)"),
        @ApiResponse(responseCode = "403", description = "Role not allowed or another user's data (gateway)"),
        @ApiResponse(responseCode = "404", description = "Device not found")
})
@RestController
@Tag(name = "Monitoring", description = "Historical energy consumption")
@RequestMapping(value = "/monitoring")
public class ConsumptionController {
    private final ConsumptionService service;

    public ConsumptionController(ConsumptionService service) {
        this.service = service;
    }

    @Operation(summary = "Hourly energy consumption (kWh) of a user for one day")
    @GetMapping("/consumption")
    public DailyConsumptionDTO consumption(
            @RequestParam(name = "userId") UUID userId,
            @RequestParam(name = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(name = "tz", defaultValue = "UTC") String tz,
            @RequestParam(name = "deviceId", required = false) UUID deviceId) {
        ZoneId zone;
        try {
            zone = ZoneId.of(tz);
        } catch (DateTimeException ex) {
            throw new IllegalArgumentException("Unknown time zone: " + tz, ex);
        }
        LocalDate day = date != null ? date : LocalDate.now(zone);
        return service.daily(userId, day, zone, deviceId);
    }
}
