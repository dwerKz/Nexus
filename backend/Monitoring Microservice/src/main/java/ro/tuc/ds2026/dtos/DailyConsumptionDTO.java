package ro.tuc.ds2026.dtos;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public class DailyConsumptionDTO {
    private String date;
    private String timezone;
    private UUID userId;
    private UUID deviceId;
    private BigDecimal totalKwh;
    private List<HourValue> hours;

    public DailyConsumptionDTO() { }

    public DailyConsumptionDTO(String date, String timezone, UUID userId, UUID deviceId,
                               BigDecimal totalKwh, List<HourValue> hours) {
        this.date = date;
        this.timezone = timezone;
        this.userId = userId;
        this.deviceId = deviceId;
        this.totalKwh = totalKwh;
        this.hours = hours;
    }

    public String getDate() { return date; }

    public String getTimezone() { return timezone; }

    public UUID getUserId() { return userId; }

    public UUID getDeviceId() { return deviceId; }

    public BigDecimal getTotalKwh() { return totalKwh; }

    public List<HourValue> getHours() { return hours; }

    public static class HourValue {
        private int hour;
        private String label;
        private BigDecimal kwh;

        public HourValue() { }

        public HourValue(int hour, String label, BigDecimal kwh) {
            this.hour = hour;
            this.label = label;
            this.kwh = kwh;
        }

        public int getHour() { return hour; }

        public String getLabel() { return label; }

        public BigDecimal getKwh() { return kwh; }
    }
}
