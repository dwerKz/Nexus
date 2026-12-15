package ro.tuc.ds2026.messaging;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

import ro.tuc.ds2026.entities.MonitoredDevice;

public record OverconsumptionAlert(String type, UUID deviceId, String deviceName, UUID userId, String hourStart,
                                   BigDecimal totalKwh, BigDecimal maxConsumption, String occurredAt) {

    public static final String TYPE = "overconsumption";

    public static OverconsumptionAlert of(MonitoredDevice device, Instant hourStart, BigDecimal totalKwh) {
        return new OverconsumptionAlert(TYPE, device.getId(), device.getName(), device.getUserId(),
                hourStart.toString(), totalKwh.setScale(3, RoundingMode.HALF_UP), device.getMaxConsumption(),
                Instant.now().toString());
    }
}
