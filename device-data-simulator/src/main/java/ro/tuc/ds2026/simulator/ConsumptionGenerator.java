package ro.tuc.ds2026.simulator;

import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class ConsumptionGenerator {
    static final double[] PROFILE = {
            0.35, 0.30, 0.28, 0.28, 0.30, 0.45, 0.80, 1.10,
            1.00, 0.80, 0.70, 0.70, 0.85, 0.80, 0.70, 0.70,
            0.80, 1.10, 1.50, 1.80, 1.70, 1.40, 0.90, 0.55};

    private final Random random;
    private final Map<String, Double> baseLoadKw = new HashMap<>();

    public ConsumptionGenerator(Long seed) {
        this.random = seed == null ? new Random() : new Random(seed);
    }

    public static double profileAt(int hour, int minute) {
        double position = hour + minute / 60.0;
        int i = (int) Math.floor(position) % 24;
        double fraction = position - Math.floor(position);
        return PROFILE[i] + (PROFILE[(i + 1) % 24] - PROFILE[i]) * fraction;
    }

    public synchronized double next(String deviceId, ZonedDateTime localTime, int intervalMinutes) {
        double base = baseLoadKw.computeIfAbsent(deviceId, id -> 0.3 + random.nextDouble() * 0.9);
        double noise = Math.max(0.5, 1.0 + random.nextGaussian() * 0.08);
        double kw = base * profileAt(localTime.getHour(), localTime.getMinute()) * noise;
        double kwh = kw * intervalMinutes / 60.0;
        return Math.round(kwh * 10_000.0) / 10_000.0;
    }
}
