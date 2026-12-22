package ro.tuc.ds2026.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceConflictException;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.UnauthorizedException;
import ro.tuc.ds2026.dtos.InfrastructureMetricRequest;
import ro.tuc.ds2026.services.HostKeyService;
import ro.tuc.ds2026.services.NexusService;

@WebMvcTest(IngestController.class)
class IngestControllerTest {
    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    HostKeyService keys;

    @MockitoBean
    NexusService service;

    private final UUID hostId = UUID.randomUUID();

    private String metric(UUID host) {
        return "{\"hostId\":\"" + host + "\",\"eventType\":\"INFRASTRUCTURE_METRIC\","
                + "\"timestamp\":\"2026-12-18T10:00:00Z\",\"cpuPercent\":10,\"ramPercent\":10,\"diskPercent\":10}";
    }

    @Test
    void aValidKeyAllowsTheReading() throws Exception {
        mockMvc.perform(post("/ingest/telemetry")
                        .header("X-Host-Key", "nxk_secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(metric(hostId)))
                .andExpect(status().isOk());

        verify(keys).authenticate(hostId, "nxk_secret");
        verify(service).ingestMetric(any());
    }

    @Test
    void aWrongKeyIsRefusedBeforeAnythingIsStored() throws Exception {
        doThrow(new UnauthorizedException("A valid host key is required")).when(keys).authenticate(any(), any());

        mockMvc.perform(post("/ingest/telemetry")
                        .header("X-Host-Key", "wrong")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(metric(hostId)))
                .andExpect(status().isUnauthorized());

        verify(service, never()).ingestMetric(any());
    }

    @Test
    void aMissingKeyIsRefused() throws Exception {
        doThrow(new UnauthorizedException("A valid host key is required")).when(keys).authenticate(any(), any());

        mockMvc.perform(post("/ingest/telemetry")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(metric(hostId)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aBatchReportsWhatWasAcceptedIgnoredAndRejected() throws Exception {
        UUID other = UUID.randomUUID();
        doThrow(new ResourceConflictException("Duplicate metric event")).when(service)
                .ingestMetric(any(InfrastructureMetricRequest.class));

        String body = "{\"hostId\":\"" + hostId + "\",\"metrics\":[" + metric(hostId) + "," + metric(other) + "]}";

        mockMvc.perform(post("/ingest/batch")
                        .header("X-Host-Key", "nxk_secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(0))
                .andExpect(jsonPath("$.ignored").value(1))
                .andExpect(jsonPath("$.rejected").value(1));
    }

    @Test
    void aBatchWithoutAHostIsRejected() throws Exception {
        mockMvc.perform(post("/ingest/batch")
                        .header("X-Host-Key", "nxk_secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"metrics\":[]}"))
                .andExpect(status().isBadRequest());
    }
}
