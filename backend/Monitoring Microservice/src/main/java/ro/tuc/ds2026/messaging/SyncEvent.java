package ro.tuc.ds2026.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public class SyncEvent {
    private String type;
    private UUID entityId;
    private UUID userId;
    private String name;
    private BigDecimal maxConsumption;
    private String occurredAt;

    public SyncEvent() { }

    public static SyncEvent user(String type, UUID userId, String username) {
        SyncEvent event = new SyncEvent();
        event.type = type;
        event.entityId = userId;
        event.userId = userId;
        event.name = username;
        event.occurredAt = Instant.now().toString();
        return event;
    }

    public static SyncEvent device(String type, UUID deviceId, UUID ownerId, String name, BigDecimal maxConsumption) {
        SyncEvent event = new SyncEvent();
        event.type = type;
        event.entityId = deviceId;
        event.userId = ownerId;
        event.name = name;
        event.maxConsumption = maxConsumption;
        event.occurredAt = Instant.now().toString();
        return event;
    }

    public String getType() { return type; }

    public void setType(String type) { this.type = type; }

    public UUID getEntityId() { return entityId; }

    public void setEntityId(UUID entityId) { this.entityId = entityId; }

    public UUID getUserId() { return userId; }

    public void setUserId(UUID userId) { this.userId = userId; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public BigDecimal getMaxConsumption() { return maxConsumption; }

    public void setMaxConsumption(BigDecimal maxConsumption) { this.maxConsumption = maxConsumption; }

    public String getOccurredAt() { return occurredAt; }

    public void setOccurredAt(String occurredAt) { this.occurredAt = occurredAt; }
}
