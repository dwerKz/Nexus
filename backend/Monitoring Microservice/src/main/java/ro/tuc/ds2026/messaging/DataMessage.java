package ro.tuc.ds2026.messaging;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;

public class DataMessage {
    private String timestamp;

    @JsonProperty("device_id")
    private String deviceId;

    @JsonProperty("measurement_value")
    private BigDecimal measurementValue;

    public DataMessage() { }

    public DataMessage(String timestamp, String deviceId, BigDecimal measurementValue) {
        this.timestamp = timestamp;
        this.deviceId = deviceId;
        this.measurementValue = measurementValue;
    }

    public String getTimestamp() { return timestamp; }

    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }

    public String getDeviceId() { return deviceId; }

    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public BigDecimal getMeasurementValue() { return measurementValue; }

    public void setMeasurementValue(BigDecimal measurementValue) { this.measurementValue = measurementValue; }
}
