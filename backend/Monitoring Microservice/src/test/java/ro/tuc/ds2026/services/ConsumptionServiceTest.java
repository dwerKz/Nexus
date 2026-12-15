package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.dtos.DailyConsumptionDTO;
import ro.tuc.ds2026.entities.HourlyConsumption;
import ro.tuc.ds2026.entities.MonitoredDevice;
import ro.tuc.ds2026.repositories.HourlyConsumptionRepository;
import ro.tuc.ds2026.repositories.MonitoredDeviceRepository;

@ExtendWith(MockitoExtension.class)
class ConsumptionServiceTest {
    @Mock MonitoredDeviceRepository devices;
    @Mock HourlyConsumptionRepository hourly;
    @InjectMocks ConsumptionService service;

    @Test
    void normalDayHas24Hours() {
        ZoneId zone = ZoneId.of("Europe/Bucharest");
        Instant from = LocalDate.of(2026, 11, 10).atStartOfDay(zone).toInstant();
        Instant to = LocalDate.of(2026, 11, 11).atStartOfDay(zone).toInstant();
        Map<Instant, BigDecimal> totals = Map.of(from.plusSeconds(3 * 3600), new BigDecimal("0.5"));

        var hours = ConsumptionService.buildDay(totals, from, to, zone);

        assertEquals(24, hours.size());
        assertEquals(0, hours.get(0).getHour());
        assertEquals("03:00", hours.get(3).getLabel());
        assertEquals(0, new BigDecimal("0.5").compareTo(hours.get(3).getKwh()));
        assertEquals(0, BigDecimal.ZERO.compareTo(hours.get(4).getKwh()));
    }

    @Test
    void dailySumsTheDevicesOfTheUser() {
        UUID userId = UUID.randomUUID();
        UUID d1 = UUID.randomUUID();
        UUID d2 = UUID.randomUUID();
        ZoneId zone = ZoneId.of("UTC");
        Instant ten = Instant.parse("2026-11-10T10:00:00Z");
        HourlyConsumption a = new HourlyConsumption(d1, ten);
        a.add(new BigDecimal("0.4"));
        HourlyConsumption b = new HourlyConsumption(d2, ten);
        b.add(new BigDecimal("0.6"));
        when(devices.findByUserId(userId)).thenReturn(List.of(
                new MonitoredDevice(d1, userId, "A", BigDecimal.ONE), new MonitoredDevice(d2, userId, "B", BigDecimal.ONE)));
        when(hourly.findByDeviceIdInAndHourStartGreaterThanEqualAndHourStartLessThan(any(), any(), any()))
                .thenReturn(List.of(a, b));

        DailyConsumptionDTO result = service.daily(userId, LocalDate.of(2026, 11, 10), zone, null);

        assertEquals(24, result.getHours().size());
        assertEquals(0, BigDecimal.ONE.compareTo(result.getHours().get(10).getKwh()));
        assertEquals(0, BigDecimal.ONE.compareTo(result.getTotalKwh()));
    }

    @Test
    void userWithoutDevicesGetsAnEmptyDay() {
        UUID userId = UUID.randomUUID();
        when(devices.findByUserId(userId)).thenReturn(List.of());

        DailyConsumptionDTO result = service.daily(userId, LocalDate.of(2026, 11, 10), ZoneId.of("UTC"), null);

        assertEquals(0, BigDecimal.ZERO.compareTo(result.getTotalKwh()));
        verifyNoInteractions(hourly);
    }

    @Test
    void foreignDeviceLooksLikeAMissingDevice() {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(devices.findById(deviceId)).thenReturn(Optional.of(new MonitoredDevice(deviceId, UUID.randomUUID(), "X", BigDecimal.ONE)));

        assertThrows(ResourceNotFoundException.class,
                () -> service.daily(userId, LocalDate.of(2026, 11, 10), ZoneId.of("UTC"), deviceId));
    }
}
