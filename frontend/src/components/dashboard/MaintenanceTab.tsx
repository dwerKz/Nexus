import { useState } from 'react';
import { Alert, Box, Button, Chip, MenuItem, Stack, TextField, Typography } from '@mui/material';
import type { MaintenanceWindow, MonitoredHost } from '../../api';
import type { MaintenanceForm } from '../../hooks/useNexusData';
import { hues, line } from '../../theme';
import { Empty, Panel, Row } from './primitives';

interface Props {
  windows: MaintenanceWindow[];
  hosts: MonitoredHost[];
  readOnly: boolean;
  onSchedule: (form: MaintenanceForm) => Promise<boolean>;
  onCancel: (id: string) => void;
}

export function toLocalInput(date: Date): string {
  const shifted = new Date(date.getTime() - date.getTimezoneOffset() * 60000);
  return shifted.toISOString().slice(0, 16);
}

export function windowState(window: MaintenanceWindow, now: number): 'Active' | 'Scheduled' {
  return Date.parse(window.startsAt) <= now ? 'Active' : 'Scheduled';
}

export default function MaintenanceTab({ windows, hosts, readOnly, onSchedule, onCancel }: Props) {
  const [hostId, setHostId] = useState('all');
  const [startsAt, setStartsAt] = useState(() => toLocalInput(new Date()));
  const [endsAt, setEndsAt] = useState(() => toLocalInput(new Date(Date.now() + 3600000)));
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');
  const names = new Map(hosts.map((host) => [host.id, host.name]));

  async function submit() {
    if (!startsAt || !endsAt || new Date(endsAt) <= new Date(startsAt)) {
      setError('The window must end after it starts');
      return;
    }
    setError('');
    const saved = await onSchedule({ hostId: hostId === 'all' ? null : hostId, startsAt, endsAt, reason: reason.trim() });
    if (saved) {
      setReason('');
    }
  }

  return (
    <Stack spacing={2}>
      {!readOnly && (
        <Panel sx={{ p: 2 }}>
          <Typography variant="h6" mb={0.5}>Schedule maintenance</Typography>
          <Typography variant="body2" color="text.secondary" mb={2}>
            Alerts and incidents are not raised for the chosen hosts while a window is active. Readings are still stored.
          </Typography>
          {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
          <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', md: 'repeat(4, 1fr)' }, gap: 2 }}>
            <TextField select label="Hosts" value={hostId} onChange={(e) => setHostId(e.target.value)}>
              <MenuItem value="all">All hosts</MenuItem>
              {hosts.map((host) => <MenuItem key={host.id} value={host.id}>{host.name}</MenuItem>)}
            </TextField>
            <TextField label="Starts" type="datetime-local" value={startsAt} onChange={(e) => setStartsAt(e.target.value)}
              slotProps={{ inputLabel: { shrink: true } }} />
            <TextField label="Ends" type="datetime-local" value={endsAt} onChange={(e) => setEndsAt(e.target.value)}
              slotProps={{ inputLabel: { shrink: true } }} />
            <TextField label="Reason" value={reason} onChange={(e) => setReason(e.target.value)} />
          </Box>
          <Button variant="contained" sx={{ mt: 2 }} onClick={submit}>Schedule window</Button>
        </Panel>
      )}
      <Panel sx={{ overflow: 'hidden' }}>
        {windows.map((window) => {
          const active = windowState(window, Date.now()) === 'Active';
          return (
            <Row key={window.id} color={active ? hues.amber : line}>
              <Box sx={{ flex: 1, minWidth: 0 }}>
                <Typography fontWeight={700}>{window.hostId ? names.get(window.hostId) ?? window.hostId : 'All hosts'}</Typography>
                <Typography variant="body2" color="text.secondary">{window.reason || 'No reason given'}</Typography>
                <Typography variant="caption" color="text.secondary">
                  {new Date(window.startsAt).toLocaleString()} to {new Date(window.endsAt).toLocaleString()}
                </Typography>
              </Box>
              <Chip size="small" color={active ? 'warning' : 'default'} label={windowState(window, Date.now())} />
              {!readOnly && <Button size="small" variant="outlined" color="inherit" onClick={() => onCancel(window.id)}>Cancel</Button>}
            </Row>
          );
        })}
        {windows.length === 0 && <Empty text="No maintenance windows are scheduled." />}
      </Panel>
    </Stack>
  );
}
