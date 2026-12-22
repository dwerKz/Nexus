package ro.tuc.ds2026.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

import ro.tuc.ds2026.dtos.MetricBucket;
import ro.tuc.ds2026.entities.InfrastructureMetric;
import ro.tuc.ds2026.repositories.InfrastructureMetricRepository;

class MetricSeriesServiceTest {
    private final InfrastructureMetricRepository metrics = mock(InfrastructureMetricRepository.class);
    private final MetricSeriesService service = new MetricSeriesService(metrics);

    private InfrastructureMetric metric(String time, double cpu, double ram, double disk) {
        InfrastructureMetric metric = new InfrastructureMetric();
        metric.setMeasuredAt(Instant.parse(time));
        metric.setCpuPercent(cpu);
        metric.setRamPercent(ram);
        metric.setDiskPercent(disk);
        return metric;
    }

    @Test
    void readingsAreAveragedPerBucket() {
        when(metrics.findByMeasuredAtGreaterThanEqual(any(Instant.class), any(Pageable.class))).thenReturn(List.of(
                metric("2026-12-18T10:00:10Z", 50, 40, 30),
                metric("2026-12-18T10:02:00Z", 70, 60, 30),
                metric("2026-12-18T10:06:00Z", 10, 20, 30)));

        List<MetricBucket> series = service.series(null, 6, 5);

        assertEquals(2, series.size());
        assertEquals(Instant.parse("2026-12-18T10:00:00Z"), series.get(0).start());
        assertEquals(60.0, series.get(0).cpuPercent());
        assertEquals(50.0, series.get(0).ramPercent());
        assertEquals(2, series.get(0).samples());
        assertEquals(Instant.parse("2026-12-18T10:05:00Z"), series.get(1).start());
        assertEquals(10.0, series.get(1).cpuPercent());
    }

    @Test
    void aHostFiltersTheQuery() {
        UUID host = UUID.randomUUID();
        when(metrics.findByHostIdAndMeasuredAtGreaterThanEqual(any(UUID.class), any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of());

        List<MetricBucket> series = service.series(host, 1, 1);

        assertEquals(0, series.size());
        verify(metrics).findByHostIdAndMeasuredAtGreaterThanEqual(any(UUID.class), any(Instant.class), any(Pageable.class));
    }

    @Test
    void theWindowAndTheBucketAreClamped() {
        when(metrics.findByMeasuredAtGreaterThanEqual(any(Instant.class), any(Pageable.class))).thenReturn(List.of(
                metric("2026-12-18T10:00:00Z", 10, 10, 10),
                metric("2026-12-18T10:00:30Z", 30, 30, 30)));

        List<MetricBucket> series = service.series(null, 100_000, 0);

        assertEquals(1, series.size());
        assertEquals(20.0, series.get(0).cpuPercent());
    }
}
