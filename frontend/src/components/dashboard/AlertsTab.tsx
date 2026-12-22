import { Box, Chip, MenuItem, TextField, Typography } from '@mui/material';
import type { MonitoredHost, NexusAlert } from '../../api';
import { label, severityColor } from '../../theme';
import LoadMore from './LoadMore';
import { Empty, Panel, Row } from './primitives';

export const ALERT_STATUSES: NexusAlert['status'][] = ['OPEN', 'ACKNOWLEDGED', 'RESOLVED'];

interface Props {
  alerts: NexusAlert[];
  hosts: MonitoredHost[];
  hasMore: boolean;
  readOnly?: boolean;
  onLoadMore: () => void;
  onStatus: (id: string, status: NexusAlert['status']) => void;
}

export default function AlertsTab({ alerts, hosts, hasMore, readOnly = false, onLoadMore, onStatus }: Props) {
  const names = new Map(hosts.map((host) => [host.id, host.name]));
  return (
    <Panel sx={{ overflow: 'hidden' }}>
      {alerts.map((alert) => (
        <Row key={alert.id} color={severityColor(alert.severity)}>
          <Box sx={{ flex: 1, minWidth: 0 }}>
            <Typography fontWeight={700}>{alert.title}</Typography>
            <Typography variant="body2" color="text.secondary">{alert.description}</Typography>
            <Typography variant="caption" color="text.secondary">
              {label(alert.category)} on {names.get(alert.hostId) ?? alert.hostId} at {new Date(alert.createdAt).toLocaleString()}
            </Typography>
          </Box>
          <Chip size="small" label={label(alert.severity)} sx={{ bgcolor: severityColor(alert.severity), color: '#0A0B0F' }} />
          <TextField
            select
            size="small"
            label="Status"
            disabled={readOnly}
            value={alert.status}
            sx={{ minWidth: 170 }}
            onChange={(e) => onStatus(alert.id, e.target.value as NexusAlert['status'])}
          >
            {ALERT_STATUSES.map((status) => <MenuItem key={status} value={status}>{label(status)}</MenuItem>)}
          </TextField>
        </Row>
      ))}
      {alerts.length === 0 && <Empty text="No alerts. They appear when a host crosses a rule threshold." />}
      <LoadMore visible={hasMore} onClick={onLoadMore} />
    </Panel>
  );
}
