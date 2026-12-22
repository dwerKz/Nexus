package ro.tuc.ds2026.controllers;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ro.tuc.ds2026.controllers.handlers.exceptions.model.ResourceConflictException;
import ro.tuc.ds2026.dtos.ApplicationEventRequest;
import ro.tuc.ds2026.dtos.IngestBatchRequest;
import ro.tuc.ds2026.dtos.InfrastructureMetricRequest;
import ro.tuc.ds2026.dtos.SecurityEventRequest;
import ro.tuc.ds2026.services.HostKeyService;
import ro.tuc.ds2026.services.NexusService;

@RestController
@RequestMapping("/ingest")
public class IngestController {
    private static final String KEY_HEADER = "X-Host-Key";

    private final HostKeyService keys;
    private final NexusService service;

    public IngestController(HostKeyService keys, NexusService service) {
        this.keys = keys;
        this.service = service;
    }

    @PostMapping("/telemetry")
    public void telemetry(@RequestHeader(name = KEY_HEADER, required = false) String key,
                          @Valid @RequestBody InfrastructureMetricRequest request) {
        keys.authenticate(request.hostId(), key);
        service.ingestMetric(request);
    }

    @PostMapping("/security-events")
    public void security(@RequestHeader(name = KEY_HEADER, required = false) String key,
                         @Valid @RequestBody SecurityEventRequest request) {
        keys.authenticate(request.hostId(), key);
        service.ingestSecurityEvent(request);
    }

    @PostMapping("/application-events")
    public void application(@RequestHeader(name = KEY_HEADER, required = false) String key,
                            @Valid @RequestBody ApplicationEventRequest request) {
        keys.authenticate(request.hostId(), key);
        service.ingestApplicationEvent(request);
    }

    @PostMapping("/batch")
    public BatchResult batch(@RequestHeader(name = KEY_HEADER, required = false) String key,
                             @Valid @RequestBody IngestBatchRequest request) {
        keys.authenticate(request.hostId(), key);
        BatchResult result = new BatchResult();
        process(request.metrics(), InfrastructureMetricRequest::hostId, request.hostId(), service::ingestMetric, result);
        process(request.securityEvents(), SecurityEventRequest::hostId, request.hostId(), service::ingestSecurityEvent, result);
        process(request.applicationEvents(), ApplicationEventRequest::hostId, request.hostId(), service::ingestApplicationEvent, result);
        return result;
    }

    private <T> void process(List<T> items, Function<T, UUID> hostOf, UUID hostId,
                             Consumer<T> ingest, BatchResult result) {
        if (items == null) {
            return;
        }
        for (T item : items) {
            if (!hostId.equals(hostOf.apply(item))) {
                result.rejected++;
                continue;
            }
            try {
                ingest.accept(item);
                result.accepted++;
            } catch (ResourceConflictException ex) {
                result.ignored++;
            } catch (RuntimeException ex) {
                result.rejected++;
            }
        }
    }

    public static class BatchResult {
        public int accepted;
        public int ignored;
        public int rejected;

        public int getAccepted() { return accepted; }
        public int getIgnored() { return ignored; }
        public int getRejected() { return rejected; }
    }
}
