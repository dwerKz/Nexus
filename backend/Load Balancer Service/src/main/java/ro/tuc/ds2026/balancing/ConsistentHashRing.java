package ro.tuc.ds2026.balancing;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

public class ConsistentHashRing implements ReplicaSelector {
    private final int replicas;
    private final NavigableMap<Long, Integer> ring = new TreeMap<>();

    public ConsistentHashRing(int replicas, int virtualNodes, double[] weights) {
        if (replicas < 1) {
            throw new IllegalArgumentException("At least one replica is required");
        }
        if (virtualNodes < 1) {
            throw new IllegalArgumentException("At least one virtual node per replica is required");
        }
        if (weights.length != replicas) {
            throw new IllegalArgumentException("Expected " + replicas + " weights but got " + weights.length);
        }
        this.replicas = replicas;
        for (int replica = 1; replica <= replicas; replica++) {
            double weight = weights[replica - 1];
            if (!(weight > 0)) {
                throw new IllegalArgumentException("Weights must be positive");
            }
            int points = Math.max(1, (int) Math.round(virtualNodes * weight));
            for (int point = 0; point < points; point++) {
                ring.put(hash("replica-" + replica + "#" + point), replica);
            }
        }
    }

    public static double[] uniformWeights(int replicas) {
        double[] weights = new double[replicas];
        Arrays.fill(weights, 1.0);
        return weights;
    }

    public static double[] parseWeights(String text, int replicas) {
        if (text == null || text.isBlank()) {
            return uniformWeights(replicas);
        }
        String[] parts = text.split(",");
        double[] weights = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                weights[i] = Double.parseDouble(parts[i].trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid weight: " + parts[i].trim(), ex);
            }
        }
        if (weights.length != replicas) {
            throw new IllegalArgumentException("Expected " + replicas + " weights but got " + weights.length);
        }
        return weights;
    }

    @Override
    public int select(String key) {
        Map.Entry<Long, Integer> entry = ring.ceilingEntry(hash(key));
        if (entry == null) {
            entry = ring.firstEntry();
        }
        return entry.getValue();
    }

    @Override
    public int replicas() {
        return replicas;
    }

    static long hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            long result = 0;
            for (int i = 0; i < 8; i++) {
                result = (result << 8) | (digest[i] & 0xFF);
            }
            return result;
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
