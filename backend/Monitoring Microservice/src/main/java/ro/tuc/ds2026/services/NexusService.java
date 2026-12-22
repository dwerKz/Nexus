package ro.tuc.ds2026.services;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceConflictException;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.dtos.ApplicationEventRequest;
import ro.tuc.ds2026.dtos.DetectionRuleRequest;
import ro.tuc.ds2026.dtos.HostRegistrationRequest;
import ro.tuc.ds2026.dtos.InfrastructureMetricRequest;
import ro.tuc.ds2026.dtos.MaintenanceRequest;
import ro.tuc.ds2026.dtos.SecurityEventRequest;
import ro.tuc.ds2026.entities.Alert;
import ro.tuc.ds2026.entities.AppEvent;
import ro.tuc.ds2026.entities.DetectionRule;
import ro.tuc.ds2026.entities.Incident;
import ro.tuc.ds2026.entities.IncidentHistory;
import ro.tuc.ds2026.entities.InfrastructureMetric;
import ro.tuc.ds2026.entities.MaintenanceWindow;
import ro.tuc.ds2026.entities.MonitoredHost;
import ro.tuc.ds2026.entities.SecurityEvent;
import ro.tuc.ds2026.messaging.Json;
import ro.tuc.ds2026.messaging.NexusNotification;
import ro.tuc.ds2026.repositories.AlertRepository;
import ro.tuc.ds2026.repositories.AppEventRepository;
import ro.tuc.ds2026.repositories.DetectionRuleRepository;
import ro.tuc.ds2026.repositories.IncidentHistoryRepository;
import ro.tuc.ds2026.repositories.IncidentRepository;
import ro.tuc.ds2026.repositories.InfrastructureMetricRepository;
import ro.tuc.ds2026.repositories.MaintenanceWindowRepository;
import ro.tuc.ds2026.repositories.MonitoredHostRepository;
import ro.tuc.ds2026.repositories.SecurityEventRepository;

@Service
public class NexusService {
    private static final Set<String> AUTH_FAILURE_TYPES = Set.of("FAILED_LOGIN", "AUTH_FAILURE", "UNAUTHORIZED_ACCESS");
    private static final Set<String> INCIDENT_STATUSES = Set.of("OPEN", "INVESTIGATING", "RESOLVED", "FALSE_POSITIVE");
    private static final List<String> ACTIVE_INCIDENT_STATUSES = List.of("OPEN", "INVESTIGATING");
    private static final List<String> CLOSED_INCIDENT_STATUSES = List.of("RESOLVED", "FALSE_POSITIVE");
    private static final Set<String> SUCCESS_TYPES = Set.of("SUCCESSFUL_LOGIN", "LOGIN_SUCCESS", "AUTH_SUCCESS");
    private static final String AUTH_INCIDENT = "SUSPICIOUS_AUTHENTICATION";
    private static final String COMPROMISE_INCIDENT = "POSSIBLE_COMPROMISE";
    private static final Set<String> ALERT_STATUSES = Set.of("OPEN", "ACKNOWLEDGED", "RESOLVED");
    private static final int MAX_PAGE_SIZE = 200;
    private static final int MAX_RELATED_EVENTS = 200;

    private final MonitoredHostRepository hosts;
    private final InfrastructureMetricRepository metrics;
    private final SecurityEventRepository securityEvents;
    private final AppEventRepository appEvents;
    private final AlertRepository alerts;
    private final IncidentRepository incidents;
    private final DetectionRuleRepository rules;
    private final IncidentHistoryRepository incidentHistory;
    private final MaintenanceWindowRepository maintenance;
    private final ApplicationEventPublisher publisher;
    private final long cooldownSeconds;
    private final long offlineAfterSeconds;

    public NexusService(MonitoredHostRepository hosts, InfrastructureMetricRepository metrics,
                        SecurityEventRepository securityEvents, AppEventRepository appEvents,
                        AlertRepository alerts, IncidentRepository incidents, DetectionRuleRepository rules,
                        IncidentHistoryRepository incidentHistory, MaintenanceWindowRepository maintenance,
                        ApplicationEventPublisher publisher,
                        @Value("${monitoring.alert-cooldown-seconds:300}") long cooldownSeconds,
                        @Value("${monitoring.offline-after-seconds:120}") long offlineAfterSeconds) {
        this.hosts = hosts;
        this.metrics = metrics;
        this.securityEvents = securityEvents;
        this.appEvents = appEvents;
        this.alerts = alerts;
        this.incidents = incidents;
        this.rules = rules;
        this.incidentHistory = incidentHistory;
        this.maintenance = maintenance;
        this.publisher = publisher;
        this.cooldownSeconds = cooldownSeconds;
        this.offlineAfterSeconds = offlineAfterSeconds;
    }

    @Transactional
    public MonitoredHost registerHost(HostRegistrationRequest request) {
        MonitoredHost host = new MonitoredHost();
        host.setId(UUID.randomUUID());
        apply(host, request);
        host.setStatus("UNKNOWN");
        host.setCreatedAt(Instant.now());
        return hosts.save(host);
    }

    public List<MonitoredHost> hosts() {
        return hosts.findAll();
    }

    public MonitoredHost getHost(UUID id) {
        return hosts.findById(id).orElseThrow(() -> new ResourceNotFoundException("Host not found"));
    }

    @Transactional
    public MonitoredHost setHostMonitoring(UUID id, boolean enabled) {
        MonitoredHost host = getHost(id);
        host.setMonitoringEnabled(enabled);
        return hosts.save(host);
    }

    @Transactional
    public MonitoredHost updateHost(UUID id, HostRegistrationRequest request) {
        MonitoredHost host = getHost(id);
        apply(host, request);
        return hosts.save(host);
    }

    @Transactional
    public void deleteHost(UUID id) {
        getHost(id);
        List<Incident> hostIncidents = incidents.findByAffectedHost(id);
        if (!hostIncidents.isEmpty()) {
            incidentHistory.deleteByIncidentIds(hostIncidents.stream().map(Incident::getId).toList());
            incidents.deleteAll(hostIncidents);
        }
        metrics.deleteAllForHost(id);
        securityEvents.deleteAllForHost(id);
        appEvents.deleteAllForHost(id);
        alerts.deleteAllForHost(id);
        hosts.deleteById(id);
    }

    @Transactional
    public InfrastructureMetric ingestMetric(InfrastructureMetricRequest request) {
        MonitoredHost host = getHost(request.hostId());
        if (!host.isMonitoringEnabled()) {
            throw new ResourceConflictException("Monitoring is disabled for this host");
        }
        UUID eventId = request.eventId() != null ? request.eventId() : UUID.randomUUID();
        if (metrics.existsByEventId(eventId)) {
            throw new ResourceConflictException("Duplicate metric event");
        }
        InfrastructureMetric metric = new InfrastructureMetric();
        metric.setEventId(eventId);
        metric.setHostId(request.hostId());
        metric.setMeasuredAt(request.timestamp());
        metric.setCpuPercent(request.cpuPercent());
        metric.setRamPercent(request.ramPercent());
        metric.setDiskPercent(request.diskPercent());
        metric.setNetworkRxMbps(request.networkRxMbps());
        metric.setNetworkTxMbps(request.networkTxMbps());
        metric.setApiResponseMs(request.apiResponseMs());
        metric.setServerAvailable(request.serverAvailable() != null ? request.serverAvailable() : true);
        metric.setApplicationAvailable(request.applicationAvailable() != null ? request.applicationAvailable() : true);
        metric.setSimulated(Boolean.TRUE.equals(request.simulated()));
        metric.setSource(request.source());
        metrics.save(metric);

        host.setStatus(Boolean.TRUE.equals(metric.getServerAvailable()) ? "ONLINE" : "OFFLINE");
        host.setLastSeen(Instant.now());
        hosts.save(host);

        evaluateInfrastructure(metric);
        emit("METRIC_UPDATE", host.getId(), metric);
        return metric;
    }

    @Transactional
    public SecurityEvent ingestSecurityEvent(SecurityEventRequest request) {
        MonitoredHost host = getHost(request.hostId());
        UUID eventId = request.eventId() != null ? request.eventId() : UUID.randomUUID();
        if (securityEvents.existsByEventId(eventId)) {
            throw new ResourceConflictException("Duplicate security event");
        }
        SecurityEvent event = new SecurityEvent();
        event.setEventId(eventId);
        event.setHostId(request.hostId());
        event.setEventType(request.eventType().trim().toUpperCase(Locale.ROOT));
        event.setOccurredAt(request.timestamp());
        event.setUsername(request.username());
        event.setSourceIp(request.sourceIp());
        event.setOutcome(request.outcome());
        event.setDetails(request.details());
        event.setSimulated(Boolean.TRUE.equals(request.simulated()));
        event.setSource(request.source());
        securityEvents.save(event);

        evaluateSecurity(event);
        emit("SECURITY_EVENT", host.getId(), event);
        return event;
    }

    @Transactional
    public ApplicationEventRequest ingestApplicationEvent(ApplicationEventRequest request) {
        getHost(request.hostId());
        UUID eventId = request.eventId() != null ? request.eventId() : UUID.randomUUID();
        if (appEvents.existsByEventId(eventId)) {
            throw new ResourceConflictException("Duplicate application event");
        }
        AppEvent event = new AppEvent();
        event.setEventId(eventId);
        event.setHostId(request.hostId());
        event.setEventType(request.eventType().trim().toUpperCase(Locale.ROOT));
        event.setOccurredAt(request.timestamp());
        event.setServiceName(request.serviceName());
        event.setStatus(request.status());
        event.setResponseTimeMs(request.responseTimeMs());
        event.setSimulated(Boolean.TRUE.equals(request.simulated()));
        event.setSource(request.source());
        appEvents.save(event);

        DetectionRule infrastructureRule = rule("INFRASTRUCTURE", request.hostId());
        double slowThreshold = parameter(infrastructureRule, "apiResponseMsThreshold", 1000);
        boolean down = "DOWN".equalsIgnoreCase(request.status());
        boolean slow = infrastructureRule != null && request.responseTimeMs() > slowThreshold;
        if ((down || slow) && !underMaintenance(request.hostId()) && !recentAlert(request.hostId(), "APPLICATION")) {
            Alert alert = new Alert();
            alert.setHostId(request.hostId());
            alert.setCategory("APPLICATION");
            alert.setSeverity(request.responseTimeMs() > 2 * slowThreshold ? "HIGH" : "MEDIUM");
            alert.setTitle("Application availability or response-time anomaly");
            alert.setDescription("Service " + request.serviceName() + " reported status " + request.status()
                    + " with " + request.responseTimeMs() + " ms response time.");
            alert.setSourceEventId(eventId);
            alert.setCreatedAt(Instant.now());
            alerts.save(alert);
            emit("APPLICATION_ALERT", request.hostId(), alert);
        }
        emit("APPLICATION_EVENT", request.hostId(), request);
        return request;
    }

    @Scheduled(fixedDelayString = "${monitoring.offline-check-ms:30000}")
    @Transactional
    public void markStaleHostsOffline() {
        Instant cutoff = Instant.now().minusSeconds(offlineAfterSeconds);
        for (MonitoredHost host : hosts.findByStatusAndLastSeenBefore("ONLINE", cutoff)) {
            host.setStatus("OFFLINE");
            hosts.save(host);
            emit("HOST_OFFLINE", host.getId(), host);
        }
    }

    public List<InfrastructureMetric> metricHistory(UUID hostId) {
        return hostId == null
                ? metrics.findTop100ByOrderByMeasuredAtDesc()
                : metrics.findTop100ByHostIdOrderByMeasuredAtDesc(hostId);
    }

    public List<SecurityEvent> securityEvents(UUID hostId) {
        return hostId == null
                ? securityEvents.findTop100ByOrderByOccurredAtDesc()
                : securityEvents.findTop100ByHostIdOrderByOccurredAtDesc(hostId);
    }

    public List<Alert> alerts(int page, int size) {
        return alerts.findAll(pageOf(page, size, "createdAt")).getContent();
    }

    public List<Incident> incidents(int page, int size) {
        return incidents.findAll(pageOf(page, size, "createdAt")).getContent();
    }

    public Map<String, Object> overview() {
        long total = hosts.count();
        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("totalHosts", total);
        overview.put("onlineHosts", hosts.countByStatus("ONLINE"));
        overview.put("offlineHosts", hosts.countByStatus("OFFLINE"));
        overview.put("activeIncidents", incidents.countByStatusNotIn(CLOSED_INCIDENT_STATUSES));
        overview.put("performanceAlerts", alerts.countByCategory("PERFORMANCE"));
        overview.put("openAlerts", alerts.countByStatus("OPEN"));
        overview.put("recentMetrics", metrics.findTop100ByOrderByMeasuredAtDesc());
        overview.put("recentSecurityEvents", securityEvents.findTop100ByOrderByOccurredAtDesc());
        return overview;
    }

    @Transactional
    public Incident updateIncident(UUID id, String status, String userId) {
        if (status == null || !INCIDENT_STATUSES.contains(status)) {
            throw new IllegalArgumentException("Invalid incident status");
        }
        Incident incident = incidents.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found"));
        incident.setStatus(status);
        incident.setUpdatedAt(Instant.now());
        incidents.save(incident);
        String actor = userId == null || userId.isBlank() ? "unknown user" : userId;
        incidentHistory.save(new IncidentHistory(incident.getId(), status, "Status changed by " + actor, Instant.now()));
        if (CLOSED_INCIDENT_STATUSES.contains(status) && !incident.getRelatedEvents().isEmpty()) {
            for (Alert linked : alerts.findBySourceEventIdIn(incident.getRelatedEvents())) {
                if (!"RESOLVED".equals(linked.getStatus())) {
                    linked.setStatus("RESOLVED");
                    alerts.save(linked);
                    emit("ALERT_UPDATED", linked.getHostId(), linked);
                }
            }
        }
        emit("INCIDENT_UPDATED", incident.getAffectedHost(), incident);
        return incident;
    }

    @Transactional
    public Alert updateAlert(UUID id, String status) {
        if (status == null || !ALERT_STATUSES.contains(status)) {
            throw new IllegalArgumentException("Invalid alert status");
        }
        Alert alert = alerts.findById(id).orElseThrow(() -> new ResourceNotFoundException("Alert not found"));
        alert.setStatus(status);
        alerts.save(alert);
        emit("ALERT_UPDATED", alert.getHostId(), alert);
        return alert;
    }

    public List<IncidentHistory> incidentHistory(UUID incidentId) {
        return incidentHistory.findByIncidentIdOrderByChangedAtDesc(incidentId);
    }

    public List<DetectionRule> rules() {
        return rules.findAll();
    }

    @Transactional
    public DetectionRule saveRule(DetectionRuleRequest request) {
        String parameters = request.parametersJson() == null || request.parametersJson().isBlank()
                ? "{}"
                : request.parametersJson();
        JsonNode parameterNode = Json.tree(parameters);
        if (!parameterNode.isObject()) {
            throw new IllegalArgumentException("parametersJson must be a JSON object");
        }
        validateRuleParameters(request.category(), parameterNode);
        DetectionRule rule = request.id() == null
                ? new DetectionRule()
                : rules.findById(request.id()).orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
        if (request.hostId() != null) {
            getHost(request.hostId());
        }
        rule.setHostId(request.hostId());
        rule.setName(request.name());
        rule.setCategory(request.category());
        rule.setEnabled(request.enabled() == null || request.enabled());
        rule.setParametersJson(parameters);
        if (request.severity() != null) {
            rule.setSeverity(request.severity());
        }
        return rules.save(rule);
    }

    @Transactional
    public void deleteRule(UUID id) {
        DetectionRule rule = rules.findById(id).orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
        rules.delete(rule);
    }

    public List<MaintenanceWindow> maintenanceWindows() {
        return maintenance.findByEndsAtAfterOrderByStartsAtAsc(Instant.now());
    }

    @Transactional
    public MaintenanceWindow scheduleMaintenance(MaintenanceRequest request, String actor) {
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw new IllegalArgumentException("endsAt must be after startsAt");
        }
        if (request.hostId() != null) {
            getHost(request.hostId());
        }
        MaintenanceWindow window = new MaintenanceWindow();
        window.setHostId(request.hostId());
        window.setStartsAt(request.startsAt());
        window.setEndsAt(request.endsAt());
        window.setReason(request.reason());
        window.setCreatedBy(actor);
        window.setCreatedAt(Instant.now());
        return maintenance.save(window);
    }

    @Transactional
    public void cancelMaintenance(UUID id) {
        MaintenanceWindow window = maintenance.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Maintenance window not found"));
        maintenance.delete(window);
    }

    private void evaluateInfrastructure(InfrastructureMetric metric) {
        if (underMaintenance(metric.getHostId())) {
            return;
        }
        DetectionRule rule = rule("INFRASTRUCTURE", metric.getHostId());
        List<String> breaches = new ArrayList<>();
        if (rule != null) {
            double cpu = parameter(rule, "cpuThreshold", 90);
            double ram = parameter(rule, "ramThreshold", 90);
            double disk = parameter(rule, "diskThreshold", 90);
            double api = parameter(rule, "apiResponseMsThreshold", 1000);
            if (metric.getCpuPercent() > cpu) {
                breaches.add("CPU " + metric.getCpuPercent() + "%");
            }
            if (metric.getRamPercent() > ram) {
                breaches.add("RAM " + metric.getRamPercent() + "%");
            }
            if (metric.getDiskPercent() > disk) {
                breaches.add("disk " + metric.getDiskPercent() + "%");
            }
            if (metric.getApiResponseMs() != null && metric.getApiResponseMs() > api) {
                breaches.add("API response " + metric.getApiResponseMs() + " ms");
            }
        }
        if (Boolean.FALSE.equals(metric.getServerAvailable())) {
            breaches.add("server unavailable");
        }
        if (breaches.isEmpty() || recentAlert(metric.getHostId(), "PERFORMANCE")) {
            return;
        }

        Alert alert = new Alert();
        alert.setHostId(metric.getHostId());
        alert.setCategory("PERFORMANCE");
        alert.setSeverity(metric.getCpuPercent() > 95 ? "HIGH" : "MEDIUM");
        alert.setTitle("Infrastructure threshold exceeded");
        alert.setDescription("Threshold exceeded: " + String.join(", ", breaches)
                + ". This is an observable anomaly, not a confirmed security incident.");
        alert.setSourceEventId(metric.getEventId());
        alert.setCreatedAt(Instant.now());
        alerts.save(alert);
        emit("PERFORMANCE_ALERT", metric.getHostId(), alert);
    }

    private void evaluateSecurity(SecurityEvent event) {
        if (event.getEventType() == null) {
            return;
        }
        String type = event.getEventType().toUpperCase(Locale.ROOT);
        boolean failure = AUTH_FAILURE_TYPES.contains(type);
        boolean success = SUCCESS_TYPES.contains(type);
        if ((!failure && !success) || underMaintenance(event.getHostId())) {
            return;
        }
        DetectionRule rule = rule("SECURITY", event.getHostId());
        if (rule == null) {
            return;
        }
        long threshold = (long) parameter(rule, "failureThreshold", 5);
        long windowMinutes = (long) parameter(rule, "windowMinutes", 5);
        if (threshold < 1 || windowMinutes < 1) {
            return;
        }
        Instant since = event.getOccurredAt().minusSeconds(windowMinutes * 60);
        if (success) {
            evaluateCompromise(event, threshold, windowMinutes, since);
            return;
        }
        long failures = securityEvents.countAuthenticationFailures(
                event.getHostId(), AUTH_FAILURE_TYPES.stream().toList(), since);
        if (failures < threshold) {
            return;
        }
        Optional<Incident> active = incidents.findFirstByAffectedHostAndCategoryAndStatusInOrderByCreatedAtDesc(
                event.getHostId(), AUTH_INCIDENT, ACTIVE_INCIDENT_STATUSES);
        if (active.isPresent()) {
            attachToIncident(active.get(), event);
            return;
        }

        long sources = securityEvents.countDistinctSourceIps(
                event.getHostId(), AUTH_FAILURE_TYPES.stream().toList(), since);
        String origin = sources == 0 ? "" : sources == 1 ? " from a single source IP" : " from " + sources + " source IPs";
        String summary = failures + " failures in " + windowMinutes + " minutes" + origin + " (threshold " + threshold + ")";
        Alert alert = new Alert();
        alert.setHostId(event.getHostId());
        alert.setCategory("SECURITY");
        alert.setSeverity("HIGH");
        alert.setTitle("Repeated authentication failures detected");
        alert.setDescription("Suspicious threshold rule matched: " + summary
                + ". Investigation is required; this is not a confirmed attack.");
        alert.setSourceEventId(event.getEventId());
        alert.setCreatedAt(Instant.now());
        alerts.save(alert);

        Incident incident = new Incident();
        incident.setTitle(sources > 1 ? "Distributed authentication failures" : "Suspicious repeated authentication failures");
        incident.setDescription("Repeated authentication failures observed on the affected host (" + summary
                + "). Correlation is suspicious, not confirmed malicious activity.");
        incident.setCategory(AUTH_INCIDENT);
        incident.setSeverity("HIGH");
        incident.setAffectedHost(event.getHostId());
        incident.setStatus("OPEN");
        incident.setCreatedAt(Instant.now());
        incident.setUpdatedAt(Instant.now());
        incident.getRelatedEvents().add(event.getEventId());
        incidents.save(incident);

        emit("SECURITY_ALERT", event.getHostId(), alert);
        emit("INCIDENT_CREATED", event.getHostId(), incident);
    }

    private void evaluateCompromise(SecurityEvent event, long threshold, long windowMinutes, Instant since) {
        List<String> failureTypes = AUTH_FAILURE_TYPES.stream().toList();
        boolean named = event.getUsername() != null && !event.getUsername().isBlank();
        long failures = named
                ? securityEvents.countAuthenticationFailuresForUser(event.getHostId(), event.getUsername(), failureTypes, since)
                : securityEvents.countAuthenticationFailures(event.getHostId(), failureTypes, since);
        if (failures < threshold) {
            return;
        }
        incidents.findFirstByAffectedHostAndCategoryAndStatusInOrderByCreatedAtDesc(
                event.getHostId(), AUTH_INCIDENT, ACTIVE_INCIDENT_STATUSES).ifPresent(bruteForce -> {
                    if (!"CRITICAL".equals(bruteForce.getSeverity())) {
                        bruteForce.setSeverity("CRITICAL");
                        bruteForce.setUpdatedAt(Instant.now());
                        incidents.save(bruteForce);
                        emit("INCIDENT_UPDATED", event.getHostId(), bruteForce);
                    }
                });
        Optional<Incident> existing = incidents.findFirstByAffectedHostAndCategoryAndStatusInOrderByCreatedAtDesc(
                event.getHostId(), COMPROMISE_INCIDENT, ACTIVE_INCIDENT_STATUSES);
        if (existing.isPresent()) {
            attachToIncident(existing.get(), event);
            return;
        }

        String account = named ? "account " + event.getUsername() : "an account";
        String summary = "a successful login for " + account + " followed " + failures
                + " failed attempts in " + windowMinutes + " minutes";
        Alert alert = new Alert();
        alert.setHostId(event.getHostId());
        alert.setCategory("SECURITY");
        alert.setSeverity("CRITICAL");
        alert.setTitle("Login succeeded after repeated failures");
        alert.setDescription("Possible account compromise: " + summary
                + ". Verify the login with the account owner; this is not a confirmed breach.");
        alert.setSourceEventId(event.getEventId());
        alert.setCreatedAt(Instant.now());
        alerts.save(alert);

        Incident incident = new Incident();
        incident.setTitle("Possible account compromise");
        incident.setDescription("Observed " + summary + ". Correlation is suspicious, not confirmed malicious activity.");
        incident.setCategory(COMPROMISE_INCIDENT);
        incident.setSeverity("CRITICAL");
        incident.setAffectedHost(event.getHostId());
        incident.setStatus("OPEN");
        incident.setCreatedAt(Instant.now());
        incident.setUpdatedAt(Instant.now());
        incident.getRelatedEvents().add(event.getEventId());
        incidents.save(incident);

        emit("SECURITY_ALERT", event.getHostId(), alert);
        emit("INCIDENT_CREATED", event.getHostId(), incident);
    }

    private boolean underMaintenance(UUID hostId) {
        return maintenance.countActive(hostId, Instant.now()) > 0;
    }

    private void attachToIncident(Incident incident, SecurityEvent event) {
        if (incident.getRelatedEvents().size() >= MAX_RELATED_EVENTS
                || !incident.getRelatedEvents().add(event.getEventId())) {
            return;
        }
        incident.setUpdatedAt(Instant.now());
        incidents.save(incident);
        emit("INCIDENT_UPDATED", event.getHostId(), incident);
    }

    private boolean recentAlert(UUID hostId, String category) {
        return alerts.existsByHostIdAndCategoryAndCreatedAtAfter(hostId, category,
                Instant.now().minusSeconds(cooldownSeconds));
    }

    private DetectionRule rule(String category, UUID hostId) {
        return rules.findFirstByCategoryAndEnabledTrueAndHostIdOrderByNameAsc(category, hostId)
                .or(() -> rules.findFirstByCategoryAndEnabledTrueAndHostIdIsNullOrderByNameAsc(category))
                .orElse(null);
    }

    private static void validateRuleParameters(String category, JsonNode parameters) {
        if ("INFRASTRUCTURE".equals(category)) {
            validateRange(parameters, "cpuThreshold", 0, 100);
            validateRange(parameters, "ramThreshold", 0, 100);
            validateRange(parameters, "diskThreshold", 0, 100);
            validateRange(parameters, "apiResponseMsThreshold", 1, 86_400_000);
        } else if ("SECURITY".equals(category)) {
            validateRange(parameters, "failureThreshold", 1, 100_000);
            validateRange(parameters, "windowMinutes", 1, 525_600);
        }
    }

    private static void validateRange(JsonNode parameters, String key, double minimum, double maximum) {
        JsonNode value = parameters.get(key);
        if (value != null && (!value.isNumber() || !Double.isFinite(value.doubleValue())
                || value.doubleValue() < minimum || value.doubleValue() > maximum)) {
            throw new IllegalArgumentException(key + " must be a number between " + minimum + " and " + maximum);
        }
    }

    private static double parameter(DetectionRule rule, String key, double fallback) {
        if (rule == null || rule.getParametersJson() == null) {
            return fallback;
        }
        try {
            JsonNode value = Json.tree(rule.getParametersJson()).path(key);
            return value.isNumber() ? value.doubleValue() : fallback;
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private static PageRequest pageOf(int page, int size, String sortProperty) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, sortProperty));
    }

    private static void apply(MonitoredHost host, HostRegistrationRequest request) {
        host.setName(request.name());
        host.setHostname(request.hostname());
        host.setIpAddress(request.ipAddress());
        host.setEnvironment(request.environment());
        host.setMonitoringEnabled(request.monitoringEnabled());
    }

    private void emit(String type, UUID hostId, Object payload) {
        publisher.publishEvent(new NexusNotification(type, hostId, payload));
    }
}
