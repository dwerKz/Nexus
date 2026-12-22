package ro.tuc.ds2026.simulator;

import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class SimulationRunner {
    private final SimulatorConfig config;
    private final Consumer<String> log;
    private final LoadGenerator generator;
    private final MeasurementPublisher publisher;
    private final CountDownLatch stopped = new CountDownLatch(1);

    private ScheduledExecutorService scheduler;
    private Instant simulatedTime;
    private boolean running;
    private int tickCount;

    public SimulationRunner(SimulatorConfig config, Consumer<String> log) {
        this.config = config;
        this.log = log;
        this.generator = new LoadGenerator(config.seed);
        this.publisher = new MeasurementPublisher(config);
    }

    public synchronized void start() throws Exception {
        if (running) {
            return;
        }
        config.validate();
        publisher.open();

        simulatedTime = config.start != null ? config.start
                : Instant.now().truncatedTo(ChronoUnit.MINUTES);
        long periodMillis = Math.max(1, Math.round(config.intervalMinutes * 60_000.0 / config.speed));

        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "simulator-tick");
            thread.setDaemon(true);
            return thread;
        });
        running = true;
        scheduler.scheduleAtFixedRate(this::tick, 0, periodMillis, TimeUnit.MILLISECONDS);
        log.accept(String.format("Started: %d host(s), a telemetry reading every %d simulated minutes, one tick every %d ms, first timestamp %s",
                config.hostIds.size(), config.intervalMinutes, periodMillis, simulatedTime));
    }

    private void tick() {
        try {
            if (config.stopAtNow && simulatedTime.isAfter(Instant.now())) {
                log.accept("Simulated time reached the current time, stopping.");
                stop();
                return;
            }
            for (String hostId : config.hostIds) {
                double load = generator.next(hostId, simulatedTime.atZone(ZoneId.systemDefault()));
                publisher.publish(simulatedTime, hostId, load);
                log.accept(String.format("sent  %s  host=%s  infrastructure telemetry", simulatedTime, hostId));
                if (++tickCount % 5 == 0) {
                    publisher.publishSecurity(simulatedTime, hostId, "FAILED_LOGIN",
                            "203.0.113.40", "FAILURE", "Simulated repeated failed login attempt");
                    log.accept(String.format("sent  %s  host=%s  simulated FAILED_LOGIN security event", simulatedTime, hostId));
                }
            }
            simulatedTime = simulatedTime.plus(config.intervalMinutes, ChronoUnit.MINUTES);
        } catch (Exception ex) {
            log.accept("ERROR " + ex.getMessage());
        }
    }

    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        scheduler.shutdownNow();
        publisher.close();
        stopped.countDown();
        log.accept("Stopped.");
    }

    public synchronized boolean isRunning() {
        return running;
    }

    public void awaitStop() throws InterruptedException {
        stopped.await();
    }
}
