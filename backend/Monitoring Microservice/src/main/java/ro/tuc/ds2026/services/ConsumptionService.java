package ro.tuc.ds2026.services;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.dtos.DailyConsumptionDTO;
import ro.tuc.ds2026.dtos.DailyConsumptionDTO.HourValue;
import ro.tuc.ds2026.entities.HourlyConsumption;
import ro.tuc.ds2026.entities.MonitoredDevice;
import ro.tuc.ds2026.repositories.HourlyConsumptionRepository;
import ro.tuc.ds2026.repositories.MonitoredDeviceRepository;

@Service
public class ConsumptionService {
    private final MonitoredDeviceRepository devices;
    private final HourlyConsumptionRepository hourly;

    public ConsumptionService(MonitoredDeviceRepository devices, HourlyConsumptionRepository hourly) {
        this.devices = devices;
        this.hourly = hourly;
    }

    @Transactional(readOnly = true)
    public DailyConsumptionDTO daily(UUID userId, LocalDate date, ZoneId zone, UUID deviceId) {
        List<UUID> deviceIds;
        if (deviceId != null) {
            MonitoredDevice device = devices.findById(deviceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Device not found: " + deviceId));
            if (!userId.equals(device.getUserId())) {
                throw new ResourceNotFoundException("Device not found: " + deviceId);
            }
            deviceIds = List.of(deviceId);
        } else {
            deviceIds = devices.findByUserId(userId).stream().map(MonitoredDevice::getId).toList();
        }

        Instant from = date.atStartOfDay(zone).toInstant();
        Instant to = date.plusDays(1).atStartOfDay(zone).toInstant();

        Map<Instant, BigDecimal> totals = new HashMap<>();
        if (!deviceIds.isEmpty()) {
            for (HourlyConsumption row : hourly
                    .findByDeviceIdInAndHourStartGreaterThanEqualAndHourStartLessThan(deviceIds, from, to)) {
                totals.merge(row.getHourStart(), row.getTotalKwh(), BigDecimal::add);
            }
        }

        List<HourValue> hours = buildDay(totals, from, to, zone);
        BigDecimal total = hours.stream().map(HourValue::getKwh).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new DailyConsumptionDTO(date.toString(), zone.getId(), userId, deviceId, total, hours);
    }

    public static List<HourValue> buildDay(Map<Instant, BigDecimal> totalsByHour, Instant from, Instant to, ZoneId zone) {
        List<HourValue> result = new ArrayList<>();
        for (Instant t = from; t.isBefore(to); t = t.plus(1, ChronoUnit.HOURS)) {
            ZonedDateTime local = t.atZone(zone);
            BigDecimal kwh = totalsByHour.getOrDefault(t, BigDecimal.ZERO);
            result.add(new HourValue(local.getHour(), String.format("%02d:00", local.getHour()), kwh));
        }
        return result;
    }
}
