package ro.tuc.ds2026.messaging;

import java.math.BigDecimal;
import java.util.UUID;

public record OverconsumptionAlert(String type, UUID deviceId, String deviceName, UUID userId, String hourStart,
                                   BigDecimal totalKwh, BigDecimal maxConsumption, String occurredAt) { }
