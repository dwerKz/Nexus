package ro.tuc.ds2026.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class MeasurementDistributorTest {
    private static byte[] bytes(String json) {
        return json.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void theHostIdDecidesTheRoute() {
        UUID host = UUID.randomUUID();

        String routed = MeasurementDistributor.hostOf(bytes("{\"host_id\":\"" + host + "\",\"event_type\":\"X\"}"));

        assertEquals(host.toString(), routed);
    }

    @Test
    void aMessageWithoutAHostIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> MeasurementDistributor.hostOf(bytes("{\"event_type\":\"X\"}")));
    }

    @Test
    void aHostThatIsNotAUuidIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> MeasurementDistributor.hostOf(bytes("{\"host_id\":\"web-01\"}")));
    }

    @Test
    void malformedJsonIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> MeasurementDistributor.hostOf(bytes("not json")));
    }
}
