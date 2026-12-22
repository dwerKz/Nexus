import type { DetectionRule, MaintenanceWindow, MonitoredHost, NexusAlert, NexusIncident } from '../api';

export const host: MonitoredHost = {
  id: 'host-1', name: 'web-01', hostname: 'web-01', ipAddress: '10.0.0.1', environment: 'production',
  monitoringEnabled: true, status: 'ONLINE', lastSeen: null, createdAt: '2026-12-18T10:00:00Z', apiKeyConfigured: false,
};

export const alert: NexusAlert = {
  id: 'alert-1', hostId: 'host-1', category: 'PERFORMANCE', severity: 'HIGH', title: 'Infrastructure threshold exceeded',
  description: 'Threshold exceeded: CPU 97.5%.', status: 'OPEN', createdAt: '2026-12-18T10:00:00Z', sourceEventId: 'event-1',
};

export const incident: NexusIncident = {
  id: 'incident-1', title: 'Distributed authentication failures', description: '5 failures', category: 'SUSPICIOUS_AUTHENTICATION',
  severity: 'HIGH', affectedHost: 'host-1', status: 'OPEN', createdAt: '2026-12-18T10:00:00Z',
  updatedAt: '2026-12-18T10:00:00Z', relatedEvents: ['a', 'b'],
};

export const rule: DetectionRule = {
  id: 'rule-1', name: 'CPU usage threshold', category: 'INFRASTRUCTURE', enabled: true,
  parametersJson: '{"cpuThreshold":90,"ramThreshold":85,"diskThreshold":90,"apiResponseMsThreshold":1000}',
  severity: 'MEDIUM', hostId: null,
};

export const maintenanceWindow: MaintenanceWindow = {
  id: 'window-1', hostId: 'host-1', startsAt: '2026-12-18T10:00:00Z', endsAt: '2099-12-18T11:00:00Z',
  reason: 'Kernel patching', createdBy: 'admin-1', createdAt: '2026-12-18T09:00:00Z',
};
