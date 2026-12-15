package ro.tuc.ds2026.simulator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class ConsumptionGeneratorTest {
    private static final String DEVICE = UUID.randomUUID().toString();

    private double average(ConsumptionGenerator generator, int hour) {
        double sum = 0;
        for (int minute = 0; minute < 60; minute += 10) {
            ZonedDateTime time = ZonedDateTime.of(2026, 11, 10, hour, minute, 0, 0, ZoneId.of("UTC"));
            sum += generator.next(DEVICE, time, 10);
        }
        return sum / 6;
    }

    @Test
    void nightConsumesLessThanTheEvening() {
        ConsumptionGenerator generator = new ConsumptionGenerator(42L);
        assertTrue(average(generator, 3) < average(generator, 20));
    }

    @Test
    void valuesArePositiveAndRounded() {
        ConsumptionGenerator generator = new ConsumptionGenerator(1L);
        for (int hour = 0; hour < 24; hour++) {
            double value = generator.next(DEVICE, ZonedDateTime.of(2026, 11, 10, hour, 0, 0, 0, ZoneId.of("UTC")), 10);
            assertTrue(value > 0);
            assertEquals(value, Math.round(value * 10_000.0) / 10_000.0);
        }
    }

    @Test
    void sameSeedGivesSameValues() {
        ZonedDateTime time = ZonedDateTime.of(2026, 11, 10, 12, 0, 0, 0, ZoneId.of("UTC"));
        assertEquals(new ConsumptionGenerator(7L).next(DEVICE, time, 10), new ConsumptionGenerator(7L).next(DEVICE, time, 10));
    }

    @Test
    void messageHasTheRequiredFields() {
        String json = MeasurementPublisher.toJson(Instant.parse("2026-11-10T10:10:00Z"), DEVICE, 0.12345);
        assertEquals("{\"timestamp\":\"2026-11-10T10:10:00Z\",\"device_id\":\"" + DEVICE + "\",\"measurement_value\":0.1235}", json);
    }

    @Test
    void configParsesDevicesAndRejectsBadIds() {
        SimulatorConfig config = new SimulatorConfig();
        config.set("devices", DEVICE + ", " + UUID.randomUUID());
        config.validate();
        assertEquals(2, config.deviceIds.size());

        config.deviceIds = List.of("abc");
        assertThrows(IllegalArgumentException.class, config::validate);
    }
}
