package ro.tuc.ds2026.controllers;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ro.tuc.ds2026.dtos.ApplicationEventRequest;
import ro.tuc.ds2026.dtos.DetectionRuleRequest;
import ro.tuc.ds2026.dtos.HostRegistrationRequest;
import ro.tuc.ds2026.dtos.InfrastructureMetricRequest;
import ro.tuc.ds2026.dtos.MaintenanceRequest;
import ro.tuc.ds2026.dtos.MetricBucket;
import ro.tuc.ds2026.dtos.SecurityEventRequest;
import ro.tuc.ds2026.entities.Alert;
import ro.tuc.ds2026.entities.AuditEntry;
import ro.tuc.ds2026.entities.DetectionRule;
import ro.tuc.ds2026.entities.Incident;
import ro.tuc.ds2026.entities.IncidentHistory;
import ro.tuc.ds2026.entities.InfrastructureMetric;
import ro.tuc.ds2026.entities.MaintenanceWindow;
import ro.tuc.ds2026.entities.MonitoredHost;
import ro.tuc.ds2026.entities.SecurityEvent;
import ro.tuc.ds2026.services.AuditService;
import ro.tuc.ds2026.services.DeadLetterService;
import ro.tuc.ds2026.services.HostKeyService;
import ro.tuc.ds2026.services.MetricSeriesService;
import ro.tuc.ds2026.services.NexusService;

@RestController
@RequestMapping("/nexus")
public class NexusController {
    private static final String USER_HEADER = "X-User-Id";

    private final NexusService service;
    private final AuditService audit;
    private final HostKeyService keys;
    private final MetricSeriesService series;
    private final DeadLetterService deadLetters;

    public NexusController(NexusService service, AuditService audit, HostKeyService keys,
                           MetricSeriesService series, DeadLetterService deadLetters) {
        this.service = service;
        this.audit = audit;
        this.keys = keys;
        this.series = series;
        this.deadLetters = deadLetters;
    }

    @GetMapping("/hosts")
    public List<MonitoredHost> hosts() {
        return service.hosts();
    }

    @PostMapping("/hosts")
    public ResponseEntity<MonitoredHost> register(@Valid @RequestBody HostRegistrationRequest request,
                                                  @RequestHeader(name = USER_HEADER, required = false) String actor) {
        MonitoredHost host = service.registerHost(request);
        audit.record(actor, "HOST_REGISTERED", "HOST", host.getId(), host.getName());
        return ResponseEntity.created(URI.create("/nexus/hosts/" + host.getId())).body(host);
    }

    @GetMapping("/hosts/{id}")
    public MonitoredHost host(@PathVariable UUID id) {
        return service.getHost(id);
    }

    @PutMapping("/hosts/{id}/monitoring")
    public MonitoredHost monitoring(@PathVariable UUID id, @RequestBody Map<String, Boolean> body,
                                    @RequestHeader(name = USER_HEADER, required = false) String actor) {
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        MonitoredHost host = service.setHostMonitoring(id, enabled);
        audit.record(actor, enabled ? "MONITORING_RESUMED" : "MONITORING_PAUSED", "HOST", id, host.getName());
        return host;
    }

    @PutMapping("/hosts/{id}")
    public MonitoredHost updateHost(@PathVariable UUID id, @Valid @RequestBody HostRegistrationRequest request,
                                    @RequestHeader(name = USER_HEADER, required = false) String actor) {
        MonitoredHost host = service.updateHost(id, request);
        audit.record(actor, "HOST_UPDATED", "HOST", id, host.getName());
        return host;
    }

    @DeleteMapping("/hosts/{id}")
    public ResponseEntity<Void> deleteHost(@PathVariable UUID id,
                                           @RequestHeader(name = USER_HEADER, required = false) String actor) {
        String name = service.getHost(id).getName();
        service.deleteHost(id);
        audit.record(actor, "HOST_DELETED", "HOST", id, name);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/hosts/{id}/api-key")
    public Map<String, String> issueKey(@PathVariable UUID id,
                                        @RequestHeader(name = USER_HEADER, required = false) String actor) {
        String key = keys.issue(id);
        audit.record(actor, "HOST_KEY_ISSUED", "HOST", id, null);
        return Map.of("apiKey", key);
    }

    @PostMapping("/telemetry")
    public InfrastructureMetric telemetry(@Valid @RequestBody InfrastructureMetricRequest request) {
        return service.ingestMetric(request);
    }

    @PostMapping("/security-events")
    public SecurityEvent security(@Valid @RequestBody SecurityEventRequest request) {
        return service.ingestSecurityEvent(request);
    }

    @PostMapping("/application-events")
    public ApplicationEventRequest application(@Valid @RequestBody ApplicationEventRequest request) {
        return service.ingestApplicationEvent(request);
    }

    @GetMapping("/metrics")
    public List<InfrastructureMetric> metrics(@RequestParam(required = false) UUID hostId) {
        return service.metricHistory(hostId);
    }

    @GetMapping("/metrics/series")
    public List<MetricBucket> metricSeries(@RequestParam(required = false) UUID hostId,
                                           @RequestParam(defaultValue = "6") int hours,
                                           @RequestParam(defaultValue = "5") int bucketMinutes) {
        return series.series(hostId, hours, bucketMinutes);
    }

    @GetMapping("/security-events")
    public List<SecurityEvent> events(@RequestParam(required = false) UUID hostId) {
        return service.securityEvents(hostId);
    }

    @GetMapping("/alerts")
    public List<Alert> alerts(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return service.alerts(page, size);
    }

    @PutMapping("/alerts/{id}/status")
    public Alert alertStatus(@PathVariable UUID id, @RequestBody Map<String, String> body,
                             @RequestHeader(name = USER_HEADER, required = false) String actor) {
        Alert alert = service.updateAlert(id, body.get("status"));
        audit.record(actor, "ALERT_" + alert.getStatus(), "ALERT", id, alert.getTitle());
        return alert;
    }

    @GetMapping("/incidents")
    public List<Incident> incidents(@RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "50") int size) {
        return service.incidents(page, size);
    }

    @PutMapping("/incidents/{id}/status")
    public Incident status(@PathVariable UUID id, @RequestBody Map<String, String> body,
                           @RequestHeader(name = USER_HEADER, required = false) String userId) {
        Incident incident = service.updateIncident(id, body.get("status"), userId);
        if (incident != null) {
            audit.record(userId, "INCIDENT_" + incident.getStatus(), "INCIDENT", id, incident.getTitle());
        }
        return incident;
    }

    @GetMapping("/incidents/{id}/history")
    public List<IncidentHistory> history(@PathVariable UUID id) {
        return service.incidentHistory(id);
    }

    @GetMapping("/rules")
    public List<DetectionRule> rules() {
        return service.rules();
    }

    @PostMapping("/rules")
    public DetectionRule rule(@Valid @RequestBody DetectionRuleRequest request,
                              @RequestHeader(name = USER_HEADER, required = false) String actor) {
        DetectionRule rule = service.saveRule(request);
        audit.record(actor, request.id() == null ? "RULE_CREATED" : "RULE_UPDATED", "RULE", rule.getId(),
                rule.getName() + (rule.isEnabled() ? " (enabled)" : " (disabled)"));
        return rule;
    }

    @DeleteMapping("/rules/{id}")
    public ResponseEntity<Void> deleteRule(@PathVariable UUID id,
                                           @RequestHeader(name = USER_HEADER, required = false) String actor) {
        service.deleteRule(id);
        audit.record(actor, "RULE_DELETED", "RULE", id, null);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/maintenance")
    public List<MaintenanceWindow> maintenance() {
        return service.maintenanceWindows();
    }

    @PostMapping("/maintenance")
    public MaintenanceWindow scheduleMaintenance(@Valid @RequestBody MaintenanceRequest request,
                                                 @RequestHeader(name = USER_HEADER, required = false) String actor) {
        MaintenanceWindow window = service.scheduleMaintenance(request, actor);
        audit.record(actor, "MAINTENANCE_SCHEDULED", "MAINTENANCE", window.getId(), request.reason());
        return window;
    }

    @DeleteMapping("/maintenance/{id}")
    public ResponseEntity<Void> cancelMaintenance(@PathVariable UUID id,
                                                  @RequestHeader(name = USER_HEADER, required = false) String actor) {
        service.cancelMaintenance(id);
        audit.record(actor, "MAINTENANCE_CANCELLED", "MAINTENANCE", id, null);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/audit")
    public List<AuditEntry> auditLog(@RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "50") int size) {
        return audit.list(page, size);
    }

    @GetMapping("/dead-letters")
    public Map<String, Long> deadLetterCount() {
        return Map.of("count", deadLetters.cached());
    }

    @PostMapping("/dead-letters/replay")
    public Map<String, Integer> replayDeadLetters(@RequestParam(defaultValue = "100") int limit,
                                                  @RequestHeader(name = USER_HEADER, required = false) String actor) {
        int replayed = deadLetters.replay(limit);
        audit.record(actor, "DEAD_LETTERS_REPLAYED", "QUEUE", "ingest.dead", replayed + " messages");
        return Map.of("replayed", replayed);
    }

    @GetMapping("/overview")
    public Map<String, Object> overview() {
        Map<String, Object> overview = new LinkedHashMap<>(service.overview());
        overview.put("deadLetters", deadLetters.cached());
        return overview;
    }
}
