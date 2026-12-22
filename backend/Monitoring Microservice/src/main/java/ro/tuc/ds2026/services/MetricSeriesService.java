package ro.tuc.ds2026.services;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import ro.tuc.ds2026.dtos.MetricBucket;
import ro.tuc.ds2026.entities.InfrastructureMetric;
import ro.tuc.ds2026.repositories.InfrastructureMetricRepository;

@Service
public class MetricSeriesService {
    private static final int MAX_ROWS = 20000;
    private static final int MAX_HOURS = 168;
    private static final int MAX_BUCKET_MINUTES = 1440;

    private final InfrastructureMetricRepository metrics;

    public MetricSeriesService(InfrastructureMetricRepository metrics) {
        this.metrics = metrics;
    }

    public List<MetricBucket> series(UUID hostId, int hours, int bucketMinutes) {
        int safeHours = Math.min(Math.max(hours, 1), MAX_HOURS);
        long bucketSeconds = 60L * Math.min(Math.max(bucketMinutes, 1), MAX_BUCKET_MINUTES);
        Instant since = Instant.now().minus(safeHours, ChronoUnit.HOURS);
        Pageable page = PageRequest.of(0, MAX_ROWS, Sort.by(Sort.Direction.ASC, "measuredAt"));
        List<InfrastructureMetric> rows = hostId == null
                ? metrics.findByMeasuredAtGreaterThanEqual(since, page)
                : metrics.findByHostIdAndMeasuredAtGreaterThanEqual(hostId, since, page);

        Map<Long, double[]> sums = new TreeMap<>();
        for (InfrastructureMetric row : rows) {
            long bucket = Math.floorDiv(row.getMeasuredAt().getEpochSecond(), bucketSeconds);
            double[] sum = sums.computeIfAbsent(bucket, key -> new double[4]);
            sum[0] += row.getCpuPercent();
            sum[1] += row.getRamPercent();
            sum[2] += row.getDiskPercent();
            sum[3] += 1;
        }

        List<MetricBucket> series = new ArrayList<>(sums.size());
        sums.forEach((bucket, sum) -> series.add(new MetricBucket(
                Instant.ofEpochSecond(bucket * bucketSeconds),
                round(sum[0] / sum[3]), round(sum[1] / sum[3]), round(sum[2] / sum[3]), (int) sum[3])));
        return series;
    }

    private static double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
