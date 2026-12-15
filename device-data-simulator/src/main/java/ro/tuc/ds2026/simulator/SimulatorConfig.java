package ro.tuc.ds2026.simulator;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

public class SimulatorConfig {
    public String host = "localhost";
    public int port = 5672;
    public String username = "guest";
    public String password = "guest";
    public String virtualHost = "/";
    public String queue = "device.measurements";
    public List<String> deviceIds = new ArrayList<>();
    public int intervalMinutes = 10;
    public double speed = 1.0;
    public Instant start;
    public boolean stopAtNow;
    public boolean headless;
    public Long seed;

    public static SimulatorConfig load(String[] args) throws IOException {
        SimulatorConfig config = new SimulatorConfig();

        Path file = Path.of("simulator.properties");
        for (int i = 0; i < args.length - 1; i++) {
            if (args[i].equals("--config")) {
                file = Path.of(args[i + 1]);
            }
        }
        if (Files.exists(file)) {
            Properties properties = new Properties();
            try (InputStream in = Files.newInputStream(file)) {
                properties.load(in);
            }
            for (String key : properties.stringPropertyNames()) {
                config.set(key, properties.getProperty(key));
            }
        }

        for (int i = 0; i < args.length; i++) {
            if (!args[i].startsWith("--")) {
                throw new IllegalArgumentException("Unexpected argument: " + args[i]);
            }
            String key = args[i].substring(2);
            if (key.equals("headless") || key.equals("stop-at-now")) {
                config.set(key, "true");
            } else if (key.equals("config")) {
                i++;
            } else {
                if (i + 1 >= args.length) {
                    throw new IllegalArgumentException("Missing value for --" + key);
                }
                config.set(key, args[++i]);
            }
        }
        return config;
    }

    public void set(String key, String value) {
        String v = value.trim();
        switch (key) {
            case "host" -> host = v;
            case "port" -> port = Integer.parseInt(v);
            case "user", "username" -> username = v;
            case "password" -> password = v;
            case "vhost" -> virtualHost = v;
            case "queue" -> queue = v;
            case "devices" -> deviceIds = parseDevices(v);
            case "interval-minutes" -> intervalMinutes = Integer.parseInt(v);
            case "speed" -> speed = Double.parseDouble(v);
            case "start" -> start = v.isEmpty() ? null : Instant.parse(v);
            case "stop-at-now" -> stopAtNow = Boolean.parseBoolean(v);
            case "headless" -> headless = Boolean.parseBoolean(v);
            case "seed" -> seed = v.isEmpty() ? null : Long.parseLong(v);
            default -> throw new IllegalArgumentException("Unknown setting: " + key);
        }
    }

    public static List<String> parseDevices(String text) {
        List<String> ids = new ArrayList<>();
        for (String part : Arrays.asList(text.split("[,;\\s]+"))) {
            if (!part.isBlank()) {
                ids.add(part.trim());
            }
        }
        return ids;
    }

    public void validate() {
        if (deviceIds.isEmpty()) {
            throw new IllegalArgumentException("Add at least one device id.");
        }
        for (String id : deviceIds) {
            try {
                UUID.fromString(id);
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Not a valid device id (UUID): " + id);
            }
        }
        if (intervalMinutes <= 0) {
            throw new IllegalArgumentException("The interval must be positive.");
        }
        if (speed <= 0) {
            throw new IllegalArgumentException("The speed must be positive.");
        }
    }
}
