package ro.tuc.ds2026.services;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ro.tuc.ds2026.repositories.AppEventRepository;
import ro.tuc.ds2026.repositories.InfrastructureMetricRepository;
import ro.tuc.ds2026.repositories.SecurityEventRepository;

@Service
public class RetentionService {
    private static final Logger LOGGER = LoggerFactory.getLogger(RetentionService.class);

    private final InfrastructureMetricRepository metrics;
    private final SecurityEventRepository securityEvents;
    private final AppEventRepository appEvents;
    private final int retentionDays;

    public RetentionService(InfrastructureMetricRepository metrics, SecurityEventRepository securityEvents,
                            AppEventRepository appEvents,
                            @Value("${monitoring.retention-days:30}") int retentionDays) {
        this.metrics = metrics;
        this.securityEvents = securityEvents;
        this.appEvents = appEvents;
        this.retentionDays = retentionDays;
    }

    @Scheduled(cron = "${monitoring.retention-cron:0 30 3 * * *}")
    @Transactional
    public void purge() {
        if (retentionDays < 1) {
            return;
        }
        Instant cutoff = Instant.now().minus(retentionDays, ChronoUnit.DAYS);
        int removedMetrics = metrics.deleteOlderThan(cutoff);
        int removedSecurity = securityEvents.deleteOlderThan(cutoff);
        int removedApplication = appEvents.deleteOlderThan(cutoff);
        LOGGER.info("Retention removed {} metrics, {} security events and {} application events older than {} days",
                removedMetrics, removedSecurity, removedApplication, retentionDays);
    }
}
