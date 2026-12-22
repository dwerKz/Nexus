import { describe, expect, it } from 'vitest';
import { RANGES, seriesPath } from './useMetricSeries';

describe('seriesPath', () => {
  it('asks for every host without a host filter', () => {
    expect(seriesPath('all', 6)).toBe('/nexus/metrics/series?hours=6&bucketMinutes=5');
  });

  it('filters by host', () => {
    expect(seriesPath('host-1', 24)).toBe('/nexus/metrics/series?hostId=host-1&hours=24&bucketMinutes=15');
  });

  it('falls back to six hours for an unknown range', () => {
    expect(seriesPath('all', 5)).toBe('/nexus/metrics/series?hours=6&bucketMinutes=5');
  });

  it('keeps the buckets small enough for the window', () => {
    for (const range of RANGES) {
      expect(range.hours * 60 / range.bucketMinutes).toBeLessThanOrEqual(360);
    }
  });
});
