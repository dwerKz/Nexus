import { useEffect, useState } from 'react';
import type { AuthSession, MetricBucket } from '../api';
import { request } from '../api';

export const RANGES = [
  { hours: 1, bucketMinutes: 1, label: 'Last hour' },
  { hours: 6, bucketMinutes: 5, label: 'Last 6 hours' },
  { hours: 24, bucketMinutes: 15, label: 'Last 24 hours' },
  { hours: 168, bucketMinutes: 60, label: 'Last 7 days' },
];

export function seriesPath(hostId: string, hours: number): string {
  const range = RANGES.find((item) => item.hours === hours) ?? RANGES[1];
  const host = hostId === 'all' ? '' : `hostId=${encodeURIComponent(hostId)}&`;
  return `/nexus/metrics/series?${host}hours=${range.hours}&bucketMinutes=${range.bucketMinutes}`;
}

export function useMetricSeries(session: AuthSession, hostId: string, hours: number, version: string) {
  const [series, setSeries] = useState<MetricBucket[]>([]);

  useEffect(() => {
    let cancelled = false;
    request<MetricBucket[]>(seriesPath(hostId, hours), session)
      .then((buckets) => {
        if (!cancelled) setSeries(buckets);
      })
      .catch(() => {
        if (!cancelled) setSeries([]);
      });
    return () => {
      cancelled = true;
    };
  }, [session, hostId, hours, version]);

  return series;
}
