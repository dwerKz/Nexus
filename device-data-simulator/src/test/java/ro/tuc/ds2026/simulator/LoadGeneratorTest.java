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

class LoadGeneratorTest {
    private static final String HOST = UUID.randomUUID().toString();

    private double average(LoadGenerator generator, int hour) {
        double sum = 0;
        for (int minute = 0; minute < 60; minute += 10) {
            ZonedDateTime time = ZonedDateTime.of(2026, 11, 10, hour, minute, 0, 0, ZoneId.of("UTC"));
            sum += generator.next(HOST, time);
        }
        return sum / 6;
    }

    @Test
    void nightLoadIsLowerThanTheEveningLoad() {
        LoadGenerator generator = new LoadGenerator(42L);
        assertTrue(average(generator, 3) < average(generator, 20));
    }

    @Test
    void valuesArePositiveAndRounded() {
        LoadGenerator generator = new LoadGenerator(1L);
        for (int hour = 0; hour < 24; hour++) {
            double value = generator.next(HOST, ZonedDateTime.of(2026, 11, 10, hour, 0, 0, 0, ZoneId.of("UTC")));
            assertTrue(value > 0);
            assertEquals(value, Math.round(value * 10_000.0) / 10_000.0);
        }
    }

    @Test
    void sameSeedGivesSameValues() {
        ZonedDateTime time = ZonedDateTime.of(2026, 11, 10, 12, 0, 0, 0, ZoneId.of("UTC"));
        assertEquals(new LoadGenerator(7L).next(HOST, time), new LoadGenerator(7L).next(HOST, time));
    }

    @Test
    void metricsStayWithinPercentRanges() {
        for (double load : new double[] {0.05, 1.0, 5.0}) {
            String json = MeasurementPublisher.toJson(Instant.parse("2026-11-10T10:10:00Z"), HOST, load);
            assertTrue(json.matches(".*\"cpuPercent\":(\\d{1,2}\\.\\d|100\\.0),.*"));
            assertTrue(json.matches(".*\"ramPercent\":(\\d{1,2}\\.\\d|100\\.0),.*"));
        }
    }

    @Test
    void messageHasTheRequiredFields() {
        String json = MeasurementPublisher.toJson(Instant.parse("2026-11-10T10:10:00Z"), HOST, 0.5);
        assertTrue(json.contains("\"event_type\":\"INFRASTRUCTURE_METRIC\""));
        assertTrue(json.contains("\"host_id\":\"" + HOST + "\""));
        assertTrue(json.contains("\"timestamp\":\"2026-11-10T10:10:00Z\""));
        assertTrue(json.contains("\"simulated\":true"));
    }

    @Test
    void configParsesHostsAndRejectsBadIds() {
        SimulatorConfig config = new SimulatorConfig();
        config.set("hosts", HOST + ", " + UUID.randomUUID());
        config.validate();
        assertEquals(2, config.hostIds.size());

        config.set("devices", HOST);
        assertEquals(1, config.hostIds.size());

        config.hostIds = List.of("abc");
        assertThrows(IllegalArgumentException.class, config::validate);
    }
}
