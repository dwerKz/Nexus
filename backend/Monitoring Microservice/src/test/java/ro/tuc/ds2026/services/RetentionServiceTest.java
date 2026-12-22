package ro.tuc.ds2026.services;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertTrue;

import ro.tuc.ds2026.repositories.AppEventRepository;
import ro.tuc.ds2026.repositories.InfrastructureMetricRepository;
import ro.tuc.ds2026.repositories.SecurityEventRepository;

class RetentionServiceTest {
    private final InfrastructureMetricRepository metrics = mock(InfrastructureMetricRepository.class);
    private final SecurityEventRepository securityEvents = mock(SecurityEventRepository.class);
    private final AppEventRepository appEvents = mock(AppEventRepository.class);

    @Test
    void oldRecordsAreRemovedUsingTheConfiguredWindow() {
        RetentionService service = new RetentionService(metrics, securityEvents, appEvents, 7);
        Instant before = Instant.now();

        service.purge();

        ArgumentCaptor<Instant> cutoff = ArgumentCaptor.forClass(Instant.class);
        verify(metrics).deleteOlderThan(cutoff.capture());
        verify(securityEvents).deleteOlderThan(any());
        verify(appEvents).deleteOlderThan(any());
        Duration age = Duration.between(cutoff.getValue(), before);
        assertTrue(age.compareTo(Duration.ofDays(7).minusMinutes(1)) >= 0);
        assertTrue(age.compareTo(Duration.ofDays(7).plusMinutes(1)) <= 0);
    }

    @Test
    void aNonPositiveWindowDisablesTheJob() {
        RetentionService service = new RetentionService(metrics, securityEvents, appEvents, 0);

        service.purge();

        verify(metrics, never()).deleteOlderThan(any());
        verify(securityEvents, never()).deleteOlderThan(any());
        verify(appEvents, never()).deleteOlderThan(any());
    }
}
