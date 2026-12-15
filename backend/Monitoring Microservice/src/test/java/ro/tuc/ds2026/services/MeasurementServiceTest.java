package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.tuc.ds2026.entities.HourlyConsumption;
import ro.tuc.ds2026.entities.Measurement;
import ro.tuc.ds2026.entities.MonitoredDevice;
import ro.tuc.ds2026.messaging.DataMessage;
import ro.tuc.ds2026.messaging.NotificationPublisher;
import ro.tuc.ds2026.messaging.OverconsumptionAlert;
import ro.tuc.ds2026.repositories.HourlyConsumptionRepository;
import ro.tuc.ds2026.repositories.MeasurementRepository;
import ro.tuc.ds2026.repositories.MonitoredDeviceRepository;

@ExtendWith(MockitoExtension.class)
class MeasurementServiceTest {
    @Mock MonitoredDeviceRepository devices;
    @Mock MeasurementRepository measurements;
    @Mock HourlyConsumptionRepository hourly;
    @Mock NotificationPublisher notifications;
    @InjectMocks MeasurementService service;

    private final UUID deviceId = UUID.randomUUID();
    private final UUID ownerId = UUID.randomUUID();

    private MonitoredDevice device(UUID owner, String limit) {
        return new MonitoredDevice(deviceId, owner, "Smart meter", limit == null ? null : new BigDecimal(limit));
    }

    @Test
    void readingIsAddedToTheHourlyTotal() {
        Instant hour = Instant.parse("2026-11-10T10:00:00Z");
        HourlyConsumption existing = new HourlyConsumption(deviceId, hour);
        existing.add(new BigDecimal("0.10"));
        when(devices.findById(deviceId)).thenReturn(Optional.of(device(ownerId, "5")));
        when(measurements.existsByDeviceIdAndMeasuredAt(deviceId, Instant.parse("2026-11-10T10:10:00Z"))).thenReturn(false);
        when(hourly.findByDeviceIdAndHourStart(deviceId, hour)).thenReturn(Optional.of(existing));

        boolean processed = service.process(new DataMessage("2026-11-10T10:10:00Z", deviceId.toString(), new BigDecimal("0.25")));

        assertTrue(processed);
        ArgumentCaptor<HourlyConsumption> saved = ArgumentCaptor.forClass(HourlyConsumption.class);
        verify(hourly).save(saved.capture());
        assertEquals(0, new BigDecimal("0.35").compareTo(saved.getValue().getTotalKwh()));
        assertEquals(2, saved.getValue().getSamples());
        verify(measurements).save(any(Measurement.class));
        verifyNoInteractions(notifications);
    }

    @Test
    void firstReadingOfAnHourCreatesTheRow() {
        Instant hour = Instant.parse("2026-11-10T11:00:00Z");
        when(devices.findById(deviceId)).thenReturn(Optional.of(device(ownerId, "5")));
        when(measurements.existsByDeviceIdAndMeasuredAt(any(), any())).thenReturn(false);
        when(hourly.findByDeviceIdAndHourStart(deviceId, hour)).thenReturn(Optional.empty());

        service.process(new DataMessage("2026-11-10T13:00:00+02:00", deviceId.toString(), new BigDecimal("0.20")));

        ArgumentCaptor<HourlyConsumption> saved = ArgumentCaptor.forClass(HourlyConsumption.class);
        verify(hourly).save(saved.capture());
        assertEquals(hour, saved.getValue().getHourStart());
        assertEquals(1, saved.getValue().getSamples());
    }

    @Test
    void duplicateReadingIsSkipped() {
        when(devices.findById(deviceId)).thenReturn(Optional.of(device(ownerId, "5")));
        when(measurements.existsByDeviceIdAndMeasuredAt(any(), any())).thenReturn(true);

        assertFalse(service.process(new DataMessage("2026-11-10T10:10:00Z", deviceId.toString(), new BigDecimal("0.25"))));
        verify(hourly, never()).save(any());
    }

    @Test
    void unknownDeviceIsSkipped() {
        when(devices.findById(deviceId)).thenReturn(Optional.empty());

        assertFalse(service.process(new DataMessage("2026-11-10T10:10:00Z", deviceId.toString(), new BigDecimal("0.25"))));
        verify(measurements, never()).save(any());
    }

    @Test
    void malformedMessagesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> service.process(new DataMessage(null, deviceId.toString(), BigDecimal.ONE)));
        assertThrows(IllegalArgumentException.class, () -> service.process(new DataMessage("not-a-date", deviceId.toString(), BigDecimal.ONE)));
        assertThrows(IllegalArgumentException.class, () -> service.process(new DataMessage("2026-11-10T10:10:00Z", "not-a-uuid", BigDecimal.ONE)));
        assertThrows(IllegalArgumentException.class, () -> service.process(new DataMessage("2026-11-10T10:10:00Z", deviceId.toString(), new BigDecimal("-1"))));
    }

    @Test
    void crossingTheHourlyLimitPublishesOneAlert() {
        Instant hour = Instant.parse("2026-11-10T10:00:00Z");
        HourlyConsumption existing = new HourlyConsumption(deviceId, hour);
        existing.add(new BigDecimal("0.40"));
        when(devices.findById(deviceId)).thenReturn(Optional.of(device(ownerId, "0.5")));
        when(measurements.existsByDeviceIdAndMeasuredAt(any(), any())).thenReturn(false);
        when(hourly.findByDeviceIdAndHourStart(deviceId, hour)).thenReturn(Optional.of(existing));

        service.process(new DataMessage("2026-11-10T10:20:00Z", deviceId.toString(), new BigDecimal("0.25")));

        ArgumentCaptor<OverconsumptionAlert> alert = ArgumentCaptor.forClass(OverconsumptionAlert.class);
        verify(notifications).publishAfterCommit(alert.capture());
        assertEquals(ownerId, alert.getValue().userId());
        assertEquals(deviceId, alert.getValue().deviceId());
        assertEquals("overconsumption", alert.getValue().type());
        assertEquals(0, new BigDecimal("0.650").compareTo(alert.getValue().totalKwh()));
        assertEquals(0, new BigDecimal("0.5").compareTo(alert.getValue().maxConsumption()));
    }

    @Test
    void alertIsNotRepeatedWhileTheHourStaysAboveTheLimit() {
        Instant hour = Instant.parse("2026-11-10T10:00:00Z");
        HourlyConsumption existing = new HourlyConsumption(deviceId, hour);
        existing.add(new BigDecimal("0.60"));
        when(devices.findById(deviceId)).thenReturn(Optional.of(device(ownerId, "0.5")));
        when(measurements.existsByDeviceIdAndMeasuredAt(any(), any())).thenReturn(false);
        when(hourly.findByDeviceIdAndHourStart(deviceId, hour)).thenReturn(Optional.of(existing));

        service.process(new DataMessage("2026-11-10T10:30:00Z", deviceId.toString(), new BigDecimal("0.10")));

        verifyNoInteractions(notifications);
    }

    @Test
    void unassignedDeviceDoesNotNotify() {
        Instant hour = Instant.parse("2026-11-10T10:00:00Z");
        when(devices.findById(deviceId)).thenReturn(Optional.of(device(null, "0.1")));
        when(measurements.existsByDeviceIdAndMeasuredAt(any(), any())).thenReturn(false);
        when(hourly.findByDeviceIdAndHourStart(deviceId, hour)).thenReturn(Optional.empty());

        service.process(new DataMessage("2026-11-10T10:30:00Z", deviceId.toString(), new BigDecimal("0.30")));

        verifyNoInteractions(notifications);
    }

    @Test
    void deviceWithoutLimitDoesNotNotify() {
        Instant hour = Instant.parse("2026-11-10T10:00:00Z");
        when(devices.findById(deviceId)).thenReturn(Optional.of(device(ownerId, null)));
        when(measurements.existsByDeviceIdAndMeasuredAt(any(), any())).thenReturn(false);
        when(hourly.findByDeviceIdAndHourStart(deviceId, hour)).thenReturn(Optional.empty());

        service.process(new DataMessage("2026-11-10T10:30:00Z", deviceId.toString(), new BigDecimal("0.30")));

        verifyNoInteractions(notifications);
    }
}
