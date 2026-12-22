package ro.tuc.ds2026.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceConflictException;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceNotFoundException;
import ro.tuc.ds2026.entities.Alert;
import ro.tuc.ds2026.dtos.MetricBucket;
import ro.tuc.ds2026.entities.AuditEntry;
import ro.tuc.ds2026.services.AuditService;
import ro.tuc.ds2026.services.DeadLetterService;
import ro.tuc.ds2026.services.HostKeyService;
import ro.tuc.ds2026.services.MetricSeriesService;
import ro.tuc.ds2026.services.NexusService;

@WebMvcTest(NexusController.class)
class NexusControllerTest {
    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    NexusService service;
    @MockitoBean
    AuditService audit;
    @MockitoBean
    HostKeyService keys;
    @MockitoBean
    MetricSeriesService series;
    @MockitoBean
    DeadLetterService deadLetters;

    @Test
    void unknownHostReturnsNotFound() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.getHost(id)).thenThrow(new ResourceNotFoundException("Host not found"));

        mockMvc.perform(get("/nexus/hosts/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Host not found"));
    }

    @Test
    void duplicateTelemetryReturnsConflict() throws Exception {
        when(service.ingestMetric(any())).thenThrow(new ResourceConflictException("Duplicate metric event"));

        mockMvc.perform(post("/nexus/telemetry")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hostId\":\"" + UUID.randomUUID() + "\",\"eventType\":\"INFRASTRUCTURE_METRIC\","
                                + "\"timestamp\":\"2026-12-18T10:00:00Z\",\"cpuPercent\":10,\"ramPercent\":10,"
                                + "\"diskPercent\":10}"))
                .andExpect(status().isConflict());
    }

    @Test
    void telemetryWithoutRequiredFieldsIsRejected() throws Exception {
        mockMvc.perform(post("/nexus/telemetry")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventType\":\"INFRASTRUCTURE_METRIC\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.hostId").exists());
    }

    @Test
    void hostWithoutANameIsRejected() throws Exception {
        mockMvc.perform(post("/nexus/hosts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hostname\":\"web-01\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ruleWithAnUnknownCategoryIsRejected() throws Exception {
        mockMvc.perform(post("/nexus/rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"rule\",\"category\":\"OTHER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.category").exists());
    }

    @Test
    void invalidIncidentStatusReturnsBadRequest() throws Exception {
        when(service.updateIncident(any(), any(), any())).thenThrow(new IllegalArgumentException("Invalid incident status"));

        mockMvc.perform(put("/nexus/incidents/" + UUID.randomUUID() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void incidentUpdateReceivesTheUserFromTheForwardedHeader() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.updateIncident(eq(id), eq("RESOLVED"), eq("admin-1"))).thenReturn(null);

        mockMvc.perform(put("/nexus/incidents/" + id + "/status")
                        .header("X-User-Id", "admin-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void alertStatusCanBeChanged() throws Exception {
        UUID id = UUID.randomUUID();
        Alert alert = new Alert();
        alert.setStatus("ACKNOWLEDGED");
        when(service.updateAlert(id, "ACKNOWLEDGED")).thenReturn(alert);

        mockMvc.perform(put("/nexus/alerts/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACKNOWLEDGED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));
    }

    @Test
    void alertsAreRequestedWithPaginationDefaults() throws Exception {
        when(service.alerts(0, 50)).thenReturn(List.of());

        mockMvc.perform(get("/nexus/alerts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void anApiKeyIsReturnedOnceAndTheActionIsAudited() throws Exception {
        UUID id = UUID.randomUUID();
        when(keys.issue(id)).thenReturn("nxk_secret");

        mockMvc.perform(post("/nexus/hosts/" + id + "/api-key").header("X-User-Id", "admin-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apiKey").value("nxk_secret"));

        verify(audit).record("admin-1", "HOST_KEY_ISSUED", "HOST", id, null);
    }

    @Test
    void metricSeriesAreReturnedWithTheRequestedWindow() throws Exception {
        when(series.series(null, 24, 15)).thenReturn(List.of(
                new MetricBucket(java.time.Instant.parse("2026-12-18T10:00:00Z"), 50.0, 40.0, 30.0, 3)));

        mockMvc.perform(get("/nexus/metrics/series?hours=24&bucketMinutes=15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cpuPercent").value(50.0))
                .andExpect(jsonPath("$[0].samples").value(3));
    }

    @Test
    void deadLettersAreReportedAndReplayed() throws Exception {
        when(deadLetters.cached()).thenReturn(4L);
        when(deadLetters.replay(25)).thenReturn(4);

        mockMvc.perform(get("/nexus/dead-letters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(4));
        mockMvc.perform(post("/nexus/dead-letters/replay?limit=25").header("X-User-Id", "admin-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replayed").value(4));

        verify(audit).record("admin-1", "DEAD_LETTERS_REPLAYED", "QUEUE", "ingest.dead", "4 messages");
    }

    @Test
    void theAuditLogIsPaged() throws Exception {
        when(audit.list(0, 50)).thenReturn(List.of(new AuditEntry("admin-1", "HOST_REGISTERED", "HOST", "h1", "web-01")));

        mockMvc.perform(get("/nexus/audit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("HOST_REGISTERED"));
    }

    @Test
    void maintenanceWithoutADateIsRejected() throws Exception {
        mockMvc.perform(post("/nexus/maintenance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"patching\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.startsAt").exists());
    }

    @Test
    void aRuleCanBeDeleted() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(delete("/nexus/rules/" + id).header("X-User-Id", "admin-1"))
                .andExpect(status().isNoContent());

        verify(service).deleteRule(id);
        verify(audit).record("admin-1", "RULE_DELETED", "RULE", id, null);
    }
}
