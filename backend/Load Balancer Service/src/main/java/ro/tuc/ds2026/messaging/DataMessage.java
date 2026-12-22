package ro.tuc.ds2026.messaging;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

public class DataMessage {
    @JsonProperty("event_id")
    private String eventId;
    @JsonProperty("host_id")
    private String hostId;
    @JsonProperty("event_type")
    private String eventType;
    private Map<String, Object> payload;
    private String timestamp;

    public DataMessage() { }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getHostId() { return hostId; }
    public void setHostId(String hostId) { this.hostId = hostId; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public Map<String, Object> getPayload() { return payload; }
    public void setPayload(Map<String, Object> payload) { this.payload = payload; }
    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
}
