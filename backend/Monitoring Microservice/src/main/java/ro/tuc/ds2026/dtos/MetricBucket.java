package ro.tuc.ds2026.dtos;

import java.time.Instant;

public record MetricBucket(Instant start, double cpuPercent, double ramPercent, double diskPercent, int samples) {}
