package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceConflictException;
import ro.tuc.ds2026.dtos.DetectionRuleRequest;
import ro.tuc.ds2026.dtos.InfrastructureMetricRequest;
import ro.tuc.ds2026.dtos.MaintenanceRequest;
import ro.tuc.ds2026.dtos.SecurityEventRequest;
import ro.tuc.ds2026.entities.Alert;
import ro.tuc.ds2026.entities.DetectionRule;
import ro.tuc.ds2026.entities.Incident;
import ro.tuc.ds2026.entities.MaintenanceWindow;
import ro.tuc.ds2026.entities.MonitoredHost;
import ro.tuc.ds2026.repositories.AlertRepository;
import ro.tuc.ds2026.repositories.AppEventRepository;
import ro.tuc.ds2026.repositories.DetectionRuleRepository;
import ro.tuc.ds2026.repositories.IncidentHistoryRepository;
import ro.tuc.ds2026.repositories.IncidentRepository;
import ro.tuc.ds2026.repositories.InfrastructureMetricRepository;
import ro.tuc.ds2026.repositories.MaintenanceWindowRepository;
import ro.tuc.ds2026.repositories.MonitoredHostRepository;
import ro.tuc.ds2026.repositories.SecurityEventRepository;

class NexusServiceTest {
    private final MonitoredHostRepository hosts = mock(MonitoredHostRepository.class);
    private final InfrastructureMetricRepository metrics = mock(InfrastructureMetricRepository.class);
    private final SecurityEventRepository securityEvents = mock(SecurityEventRepository.class);
    private final AppEventRepository appEvents = mock(AppEventRepository.class);
    private final AlertRepository alerts = mock(AlertRepository.class);
    private final IncidentRepository incidents = mock(IncidentRepository.class);
    private final DetectionRuleRepository rules = mock(DetectionRuleRepository.class);
    private final IncidentHistoryRepository history = mock(IncidentHistoryRepository.class);
    private final MaintenanceWindowRepository maintenance = mock(MaintenanceWindowRepository.class);
    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private final UUID hostId = UUID.randomUUID();
    private NexusService service;

    @BeforeEach
    void setUp() {
        service = new NexusService(hosts, metrics, securityEvents, appEvents, alerts, incidents, rules, history,
                maintenance, publisher, 300, 120);
        MonitoredHost host = new MonitoredHost();
        host.setId(hostId);
        host.setMonitoringEnabled(true);
        when(hosts.findById(hostId)).thenReturn(Optional.of(host));
    }

    private DetectionRule rule(String category, String parameters) {
        DetectionRule rule = new DetectionRule();
        rule.setName(category + " rule");
        rule.setCategory(category);
        rule.setParametersJson(parameters);
        return rule;
    }

    private SecurityEventRequest failedLogin() {
        return new SecurityEventRequest(UUID.randomUUID(), hostId, "failed_login", Instant.now(), "root",
                "203.0.113.7", "FAILURE", null, false, "test");
    }

    private SecurityEventRequest successfulLogin(String username) {
        return new SecurityEventRequest(UUID.randomUUID(), hostId, "successful_login", Instant.now(), username,
                "203.0.113.7", "SUCCESS", null, false, "test");
    }

    private InfrastructureMetricRequest metric(double cpu, boolean serverAvailable) {
        return new InfrastructureMetricRequest(UUID.randomUUID(), hostId, "INFRASTRUCTURE_METRIC", Instant.now(),
                cpu, 40.0, 40.0, 1.0, 1.0, 100.0, serverAvailable, true, false, "test", Map.of());
    }

    @Test
    void incidentStatusMustNotBeNull() {
        assertThrows(IllegalArgumentException.class, () -> service.updateIncident(UUID.randomUUID(), null, "u"));
    }

    @Test
    void incidentStatusMustBeKnown() {
        assertThrows(IllegalArgumentException.class, () -> service.updateIncident(UUID.randomUUID(), "DONE", "u"));
    }

    @Test
    void ruleParametersMustBeAnObject() {
        DetectionRuleRequest request = new DetectionRuleRequest(null, "rule", "INFRASTRUCTURE", true, "[1]", null, null);
        assertThrows(IllegalArgumentException.class, () -> service.saveRule(request));
    }

    @Test
    void ruleThresholdsAreRangeChecked() {
        DetectionRuleRequest cpu = new DetectionRuleRequest(null, "rule", "INFRASTRUCTURE", true,
                "{\"cpuThreshold\":150}", null, null);
        DetectionRuleRequest window = new DetectionRuleRequest(null, "rule", "SECURITY", true,
                "{\"windowMinutes\":0}", null, null);
        assertThrows(IllegalArgumentException.class, () -> service.saveRule(cpu));
        assertThrows(IllegalArgumentException.class, () -> service.saveRule(window));
    }

    @Test
    void repeatedFailuresOpenASingleIncidentAndLaterFailuresAreAttached() {
        when(rules.findFirstByCategoryAndEnabledTrueAndHostIdIsNullOrderByNameAsc("SECURITY"))
                .thenReturn(Optional.of(rule("SECURITY", "{\"failureThreshold\":3,\"windowMinutes\":5}")));
        when(securityEvents.countAuthenticationFailures(eq(hostId), anyList(), any())).thenReturn(3L);
        when(securityEvents.countDistinctSourceIps(eq(hostId), anyList(), any())).thenReturn(1L);

        service.ingestSecurityEvent(failedLogin());

        ArgumentCaptor<Incident> created = ArgumentCaptor.forClass(Incident.class);
        verify(incidents).save(created.capture());
        Incident incident = created.getValue();
        assertEquals("Suspicious repeated authentication failures", incident.getTitle());

        when(incidents.findFirstByAffectedHostAndCategoryAndStatusInOrderByCreatedAtDesc(
                eq(hostId), anyString(), anyCollection())).thenReturn(Optional.of(incident));

        service.ingestSecurityEvent(failedLogin());

        verify(alerts, times(1)).save(any(Alert.class));
        assertEquals(2, incident.getRelatedEvents().size());
    }

    @Test
    void failuresFromSeveralSourcesAreReportedAsDistributed() {
        when(rules.findFirstByCategoryAndEnabledTrueAndHostIdIsNullOrderByNameAsc("SECURITY"))
                .thenReturn(Optional.of(rule("SECURITY", "{\"failureThreshold\":3,\"windowMinutes\":5}")));
        when(securityEvents.countAuthenticationFailures(eq(hostId), anyList(), any())).thenReturn(4L);
        when(securityEvents.countDistinctSourceIps(eq(hostId), anyList(), any())).thenReturn(3L);

        service.ingestSecurityEvent(failedLogin());

        ArgumentCaptor<Incident> created = ArgumentCaptor.forClass(Incident.class);
        verify(incidents).save(created.capture());
        assertEquals("Distributed authentication failures", created.getValue().getTitle());
    }

    @Test
    void alertStatusMustBeKnown() {
        assertThrows(IllegalArgumentException.class, () -> service.updateAlert(UUID.randomUUID(), "DONE"));
        assertThrows(IllegalArgumentException.class, () -> service.updateAlert(UUID.randomUUID(), null));
    }

    @Test
    void alertStatusIsUpdated() {
        UUID alertId = UUID.randomUUID();
        Alert alert = new Alert();
        alert.setHostId(hostId);
        when(alerts.findById(alertId)).thenReturn(Optional.of(alert));

        Alert updated = service.updateAlert(alertId, "ACKNOWLEDGED");

        assertEquals("ACKNOWLEDGED", updated.getStatus());
        verify(alerts).save(alert);
    }

    @Test
    void failuresBelowTheThresholdOpenNothing() {
        when(rules.findFirstByCategoryAndEnabledTrueAndHostIdIsNullOrderByNameAsc("SECURITY"))
                .thenReturn(Optional.of(rule("SECURITY", "{\"failureThreshold\":5,\"windowMinutes\":5}")));
        when(securityEvents.countAuthenticationFailures(eq(hostId), anyList(), any())).thenReturn(2L);

        service.ingestSecurityEvent(failedLogin());

        verify(incidents, never()).save(any(Incident.class));
    }

    @Test
    void duplicateMetricsAreRejected() {
        when(metrics.existsByEventId(any())).thenReturn(true);
        assertThrows(ResourceConflictException.class, () -> service.ingestMetric(metric(10, true)));
    }

    @Test
    void cpuAboveTheRuleThresholdRaisesAnAlert() {
        when(rules.findFirstByCategoryAndEnabledTrueAndHostIdIsNullOrderByNameAsc("INFRASTRUCTURE"))
                .thenReturn(Optional.of(rule("INFRASTRUCTURE", "{\"cpuThreshold\":80}")));

        service.ingestMetric(metric(85, true));

        verify(alerts, times(1)).save(any(Alert.class));
    }

    @Test
    void cpuBelowTheRuleThresholdRaisesNothing() {
        when(rules.findFirstByCategoryAndEnabledTrueAndHostIdIsNullOrderByNameAsc("INFRASTRUCTURE"))
                .thenReturn(Optional.of(rule("INFRASTRUCTURE", "{\"cpuThreshold\":80}")));

        service.ingestMetric(metric(70, true));

        verify(alerts, never()).save(any(Alert.class));
    }

    @Test
    void anUnavailableServerAlertsEvenWithoutAnActiveRule() {
        service.ingestMetric(metric(10, false));

        verify(alerts, times(1)).save(any(Alert.class));
    }

    @Test
    void alertsRespectTheCooldown() {
        when(alerts.existsByHostIdAndCategoryAndCreatedAtAfter(eq(hostId), eq("PERFORMANCE"), any()))
                .thenReturn(true);

        service.ingestMetric(metric(10, false));

        verify(alerts, never()).save(any(Alert.class));
    }

    @Test
    void staleHostsAreMarkedOffline() {
        MonitoredHost stale = new MonitoredHost();
        stale.setId(UUID.randomUUID());
        stale.setStatus("ONLINE");
        when(hosts.findByStatusAndLastSeenBefore(eq("ONLINE"), any())).thenReturn(List.of(stale));

        service.markStaleHostsOffline();

        assertEquals("OFFLINE", stale.getStatus());
        verify(hosts).save(stale);
    }

    @Test
    void aHostRuleOverridesTheGlobalRule() {
        when(rules.findFirstByCategoryAndEnabledTrueAndHostIdOrderByNameAsc("INFRASTRUCTURE", hostId))
                .thenReturn(Optional.of(rule("INFRASTRUCTURE", "{\"cpuThreshold\":50}")));
        when(rules.findFirstByCategoryAndEnabledTrueAndHostIdIsNullOrderByNameAsc("INFRASTRUCTURE"))
                .thenReturn(Optional.of(rule("INFRASTRUCTURE", "{\"cpuThreshold\":90}")));

        service.ingestMetric(metric(70, true));

        verify(alerts, times(1)).save(any(Alert.class));
    }

    @Test
    void maintenanceSuppressesAlerts() {
        when(rules.findFirstByCategoryAndEnabledTrueAndHostIdIsNullOrderByNameAsc("INFRASTRUCTURE"))
                .thenReturn(Optional.of(rule("INFRASTRUCTURE", "{\"cpuThreshold\":80}")));
        when(maintenance.countActive(eq(hostId), any())).thenReturn(1L);

        service.ingestMetric(metric(99, false));

        verify(alerts, never()).save(any(Alert.class));
    }

    @Test
    void aLoginAfterRepeatedFailuresOpensACriticalIncident() {
        when(rules.findFirstByCategoryAndEnabledTrueAndHostIdIsNullOrderByNameAsc("SECURITY"))
                .thenReturn(Optional.of(rule("SECURITY", "{\"failureThreshold\":3,\"windowMinutes\":5}")));
        when(securityEvents.countAuthenticationFailuresForUser(eq(hostId), eq("root"), anyList(), any()))
                .thenReturn(4L);

        service.ingestSecurityEvent(successfulLogin("root"));

        ArgumentCaptor<Incident> created = ArgumentCaptor.forClass(Incident.class);
        verify(incidents).save(created.capture());
        assertEquals("POSSIBLE_COMPROMISE", created.getValue().getCategory());
        assertEquals("CRITICAL", created.getValue().getSeverity());
        ArgumentCaptor<Alert> raised = ArgumentCaptor.forClass(Alert.class);
        verify(alerts).save(raised.capture());
        assertEquals("CRITICAL", raised.getValue().getSeverity());
    }

    @Test
    void aLoginWithoutPriorFailuresIsIgnored() {
        when(rules.findFirstByCategoryAndEnabledTrueAndHostIdIsNullOrderByNameAsc("SECURITY"))
                .thenReturn(Optional.of(rule("SECURITY", "{\"failureThreshold\":3,\"windowMinutes\":5}")));
        when(securityEvents.countAuthenticationFailuresForUser(eq(hostId), eq("root"), anyList(), any()))
                .thenReturn(1L);

        service.ingestSecurityEvent(successfulLogin("root"));

        verify(incidents, never()).save(any(Incident.class));
    }

    @Test
    void aLoginEscalatesAnActiveBruteForceIncident() {
        when(rules.findFirstByCategoryAndEnabledTrueAndHostIdIsNullOrderByNameAsc("SECURITY"))
                .thenReturn(Optional.of(rule("SECURITY", "{\"failureThreshold\":3,\"windowMinutes\":5}")));
        when(securityEvents.countAuthenticationFailuresForUser(eq(hostId), eq("root"), anyList(), any()))
                .thenReturn(4L);
        Incident bruteForce = new Incident();
        bruteForce.setSeverity("HIGH");
        bruteForce.setCategory("SUSPICIOUS_AUTHENTICATION");
        when(incidents.findFirstByAffectedHostAndCategoryAndStatusInOrderByCreatedAtDesc(
                eq(hostId), eq("SUSPICIOUS_AUTHENTICATION"), anyCollection())).thenReturn(Optional.of(bruteForce));

        service.ingestSecurityEvent(successfulLogin("root"));

        assertEquals("CRITICAL", bruteForce.getSeverity());
    }

    @Test
    void resolvingAnIncidentResolvesItsAlerts() {
        UUID incidentId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        Incident incident = new Incident();
        incident.setStatus("OPEN");
        incident.getRelatedEvents().add(eventId);
        Alert linked = new Alert();
        linked.setStatus("OPEN");
        linked.setHostId(hostId);
        when(incidents.findById(incidentId)).thenReturn(Optional.of(incident));
        when(alerts.findBySourceEventIdIn(anyCollection())).thenReturn(List.of(linked));

        service.updateIncident(incidentId, "RESOLVED", "admin-1");

        assertEquals("RESOLVED", linked.getStatus());
        verify(alerts).save(linked);
    }

    @Test
    void anIncidentThatIsStillOpenKeepsItsAlerts() {
        UUID incidentId = UUID.randomUUID();
        Incident incident = new Incident();
        incident.getRelatedEvents().add(UUID.randomUUID());
        when(incidents.findById(incidentId)).thenReturn(Optional.of(incident));

        service.updateIncident(incidentId, "INVESTIGATING", "admin-1");

        verify(alerts, never()).findBySourceEventIdIn(anyCollection());
    }

    @Test
    void maintenanceMustEndAfterItStarts() {
        Instant now = Instant.now();
        MaintenanceRequest request = new MaintenanceRequest(null, now, now.minusSeconds(60), "patching");

        assertThrows(IllegalArgumentException.class, () -> service.scheduleMaintenance(request, "admin-1"));
    }

    @Test
    void maintenanceIsStoredWithItsAuthor() {
        Instant now = Instant.now();
        when(maintenance.save(any(MaintenanceWindow.class))).thenAnswer(call -> call.getArgument(0));

        MaintenanceWindow window = service.scheduleMaintenance(
                new MaintenanceRequest(hostId, now, now.plusSeconds(3600), "patching"), "admin-1");

        assertEquals("admin-1", window.getCreatedBy());
        assertEquals(hostId, window.getHostId());
    }

    @Test
    void aRuleCanBeScopedOnlyToAKnownHost() {
        DetectionRuleRequest request = new DetectionRuleRequest(null, "rule", "INFRASTRUCTURE", true, "{}", null,
                UUID.randomUUID());

        assertThrows(ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException.class,
                () -> service.saveRule(request));
    }

    @Test
    void deletingAnUnknownRuleFails() {
        assertThrows(ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException.class,
                () -> service.deleteRule(UUID.randomUUID()));
    }
}
