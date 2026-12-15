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
    private final ConsumptionGenerator generator;
    private final MeasurementPublisher publisher;
    private final CountDownLatch stopped = new CountDownLatch(1);

    private ScheduledExecutorService scheduler;
    private Instant simulatedTime;
    private boolean running;

    public SimulationRunner(SimulatorConfig config, Consumer<String> log) {
        this.config = config;
        this.log = log;
        this.generator = new ConsumptionGenerator(config.seed);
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
        log.accept(String.format("Started: %d device(s), a reading every %d simulated minutes, one tick every %d ms, first timestamp %s",
                config.deviceIds.size(), config.intervalMinutes, periodMillis, simulatedTime));
    }

    private void tick() {
        try {
            if (config.stopAtNow && simulatedTime.isAfter(Instant.now())) {
                log.accept("Simulated time reached the current time, stopping.");
                stop();
                return;
            }
            for (String deviceId : config.deviceIds) {
                double kwh = generator.next(deviceId, simulatedTime.atZone(ZoneId.systemDefault()), config.intervalMinutes);
                publisher.publish(simulatedTime, deviceId, kwh);
                log.accept(String.format("sent  %s  device=%s  %.4f kWh", simulatedTime, deviceId, kwh));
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
