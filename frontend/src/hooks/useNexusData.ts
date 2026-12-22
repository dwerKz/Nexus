import { useCallback, useState } from 'react';
import type {
  AuditEntry, AuthSession, DetectionRule, InfrastructureMetric, MaintenanceWindow, MonitoredHost, NexusAlert,
  NexusIncident, SecurityEvent
} from '../api';
import { ApiError, request } from '../api';
import { usePagedList } from './usePagedList';

export interface HostForm {
  name: string;
  hostname: string;
  ipAddress: string;
  environment: string;
  monitoringEnabled: boolean;
}

export const emptyHostForm: HostForm = {
  name: '', hostname: '', ipAddress: '', environment: 'production', monitoringEnabled: true,
};

export interface RuleRequest {
  id?: string;
  name: string;
  category: DetectionRule['category'];
  enabled: boolean;
  parametersJson: string;
  severity: string;
  hostId: string | null;
}

export interface MaintenanceForm {
  hostId: string | null;
  startsAt: string;
  endsAt: string;
  reason: string;
}

function message(error: unknown, fallback: string): string {
  return error instanceof Error ? error.message : fallback;
}

export function useNexusData(session: AuthSession, onLogout: () => void) {
  const [hosts, setHosts] = useState<MonitoredHost[]>([]);
  const [metrics, setMetrics] = useState<InfrastructureMetric[]>([]);
  const [securityEvents, setSecurityEvents] = useState<SecurityEvent[]>([]);
  const [rules, setRules] = useState<DetectionRule[]>([]);
  const [maintenance, setMaintenance] = useState<MaintenanceWindow[]>([]);
  const [deadLetters, setDeadLetters] = useState(0);
  const [error, setError] = useState('');
  const alerts = usePagedList<NexusAlert>('/nexus/alerts', session);
  const incidents = usePagedList<NexusIncident>('/nexus/incidents', session);
  const audit = usePagedList<AuditEntry>('/nexus/audit', session);
  const refreshAlerts = alerts.refresh;
  const refreshIncidents = incidents.refresh;
  const refreshAudit = audit.refresh;

  const handle = useCallback((failure: unknown, fallback: string) => {
    if (failure instanceof ApiError && failure.status === 401) {
      onLogout();
    } else {
      setError(message(failure, fallback));
    }
  }, [onLogout]);

  const load = useCallback(async () => {
    try {
      const [h, m, s, r, w, d] = await Promise.all([
        request<MonitoredHost[]>('/nexus/hosts', session),
        request<InfrastructureMetric[]>('/nexus/metrics', session),
        request<SecurityEvent[]>('/nexus/security-events', session),
        request<DetectionRule[]>('/nexus/rules', session),
        request<MaintenanceWindow[]>('/nexus/maintenance', session),
        request<{ count: number }>('/nexus/dead-letters', session),
        refreshAlerts(),
        refreshIncidents(),
        refreshAudit(),
      ]);
      setHosts(h);
      setMetrics(m);
      setSecurityEvents(s);
      setRules(r);
      setMaintenance(w);
      setDeadLetters(d.count);
    } catch (failure) {
      handle(failure, 'Could not load NEXUS data');
    }
  }, [session, refreshAlerts, refreshIncidents, refreshAudit, handle]);

  const run = useCallback(async (action: () => Promise<unknown>, fallback: string): Promise<boolean> => {
    try {
      await action();
      await load();
      return true;
    } catch (failure) {
      handle(failure, fallback);
      return false;
    }
  }, [load, handle]);

  const registerHost = (form: HostForm) =>
    run(() => request('/nexus/hosts', session, { method: 'POST', body: JSON.stringify(form) }), 'Could not register host');

  const deleteHost = (id: string) =>
    run(() => request(`/nexus/hosts/${id}`, session, { method: 'DELETE' }), 'Could not delete the host');

  const setHostMonitoring = (id: string, enabled: boolean) =>
    run(() => request(`/nexus/hosts/${id}/monitoring`, session, { method: 'PUT', body: JSON.stringify({ enabled }) }),
      'Could not change the monitoring state');

  const issueApiKey = async (id: string): Promise<string | null> => {
    try {
      const result = await request<{ apiKey: string }>(`/nexus/hosts/${id}/api-key`, session, { method: 'POST' });
      await load();
      return result.apiKey;
    } catch (failure) {
      handle(failure, 'Could not create the API key');
      return null;
    }
  };

  const saveRule = (rule: RuleRequest) =>
    run(() => request('/nexus/rules', session, { method: 'POST', body: JSON.stringify(rule) }), 'Could not save the rule');

  const toggleRule = (rule: DetectionRule) =>
    saveRule({
      id: rule.id, name: rule.name, category: rule.category, enabled: !rule.enabled,
      parametersJson: rule.parametersJson, severity: rule.severity, hostId: rule.hostId,
    });

  const deleteRule = (id: string) =>
    run(() => request(`/nexus/rules/${id}`, session, { method: 'DELETE' }), 'Could not delete the rule');

  const scheduleMaintenance = (form: MaintenanceForm) =>
    run(() => request('/nexus/maintenance', session, {
      method: 'POST',
      body: JSON.stringify({
        hostId: form.hostId,
        startsAt: new Date(form.startsAt).toISOString(),
        endsAt: new Date(form.endsAt).toISOString(),
        reason: form.reason || null,
      }),
    }), 'Could not schedule the maintenance window');

  const cancelMaintenance = (id: string) =>
    run(() => request(`/nexus/maintenance/${id}`, session, { method: 'DELETE' }), 'Could not cancel the maintenance window');

  const replayDeadLetters = () =>
    run(() => request('/nexus/dead-letters/replay?limit=500', session, { method: 'POST' }), 'Could not replay the dead letters');

  const updateIncident = async (id: string, status: NexusIncident['status']) => {
    try {
      const updated = await request<NexusIncident>(`/nexus/incidents/${id}/status`, session, {
        method: 'PUT', body: JSON.stringify({ status }),
      });
      incidents.replace(updated);
      await load();
    } catch (failure) {
      handle(failure, 'Could not update the incident');
    }
  };

  const updateAlert = async (id: string, status: NexusAlert['status']) => {
    try {
      const updated = await request<NexusAlert>(`/nexus/alerts/${id}/status`, session, {
        method: 'PUT', body: JSON.stringify({ status }),
      });
      alerts.replace(updated);
    } catch (failure) {
      handle(failure, 'Could not update the alert');
    }
  };

  return {
    hosts, metrics, securityEvents, rules, maintenance, deadLetters, alerts, incidents, audit, error, setError, load,
    registerHost, deleteHost, setHostMonitoring, issueApiKey, saveRule, toggleRule, deleteRule,
    scheduleMaintenance, cancelMaintenance, replayDeadLetters, updateIncident, updateAlert,
  };
}
