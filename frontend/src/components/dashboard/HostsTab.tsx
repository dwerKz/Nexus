import { useState } from 'react';
import { Box, Button } from '@mui/material';
import type { InfrastructureMetric, MonitoredHost } from '../../api';
import ApiKeyDialog from './ApiKeyDialog';
import ConfirmDialog from './ConfirmDialog';
import HostCard from './HostCard';
import { Empty } from './primitives';

interface Props {
  hosts: MonitoredHost[];
  metrics: InfrastructureMetric[];
  readOnly: boolean;
  onToggleMonitoring: (id: string, enabled: boolean) => void;
  onIssueKey: (id: string) => Promise<string | null>;
  onDelete: (id: string) => Promise<boolean>;
}

export default function HostsTab({ hosts, metrics, readOnly, onToggleMonitoring, onIssueKey, onDelete }: Props) {
  const [issued, setIssued] = useState<{ host: MonitoredHost; key: string } | null>(null);
  const [replacing, setReplacing] = useState<MonitoredHost | null>(null);
  const [removing, setRemoving] = useState<MonitoredHost | null>(null);

  async function issue(host: MonitoredHost) {
    setReplacing(null);
    const key = await onIssueKey(host.id);
    if (key) {
      setIssued({ host, key });
    }
  }

  async function remove(host: MonitoredHost) {
    setRemoving(null);
    await onDelete(host.id);
  }

  return (
    <>
      <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(300px, 1fr))', gap: 2 }}>
        {hosts.map((host) => (
          <HostCard
            key={host.id}
            host={host}
            latest={metrics.find((m) => m.hostId === host.id)}
            actions={readOnly ? undefined : (
              <>
                <Button size="small" variant="outlined" color="inherit" onClick={() => onToggleMonitoring(host.id, !host.monitoringEnabled)}>
                  {host.monitoringEnabled ? 'Pause monitoring' : 'Resume monitoring'}
                </Button>
                <Button size="small" variant="outlined" color="inherit" onClick={() => (host.apiKeyConfigured ? setReplacing(host) : issue(host))}>
                  {host.apiKeyConfigured ? 'New API key' : 'Create API key'}
                </Button>
                <Button size="small" variant="outlined" color="error" onClick={() => setRemoving(host)}>Delete</Button>
              </>
            )}
          />
        ))}
        {hosts.length === 0 && <Empty text="No hosts yet. Use Register host to add the first one." />}
      </Box>
      {issued && <ApiKeyDialog hostName={issued.host.name} apiKey={issued.key} onClose={() => setIssued(null)} />}
      <ConfirmDialog
        open={replacing !== null}
        title="Replace the API key?"
        text={`The current key of ${replacing?.name ?? ''} stops working as soon as the new one is created.`}
        confirmLabel="Create new key"
        onConfirm={() => replacing && issue(replacing)}
        onClose={() => setReplacing(null)}
      />
      <ConfirmDialog
        open={removing !== null}
        title="Delete this host?"
        text={`${removing?.name ?? ''} and all its metrics, events, alerts and incidents will be removed.`}
        confirmLabel="Delete host"
        onConfirm={() => removing && remove(removing)}
        onClose={() => setRemoving(null)}
      />
    </>
  );
}
