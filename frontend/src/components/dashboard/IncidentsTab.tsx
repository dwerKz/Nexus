import { Box, Chip, MenuItem, TextField, Typography } from '@mui/material';
import type { NexusIncident } from '../../api';
import { label, severityColor } from '../../theme';
import LoadMore from './LoadMore';
import { Empty, Panel, Row } from './primitives';

export const INCIDENT_STATUSES: NexusIncident['status'][] = ['OPEN', 'INVESTIGATING', 'RESOLVED', 'FALSE_POSITIVE'];

interface Props {
  incidents: NexusIncident[];
  hasMore: boolean;
  readOnly?: boolean;
  onLoadMore: () => void;
  onStatus: (id: string, status: NexusIncident['status']) => void;
}

export default function IncidentsTab({ incidents, hasMore, readOnly = false, onLoadMore, onStatus }: Props) {
  return (
    <Panel sx={{ overflow: 'hidden' }}>
      {incidents.map((incident) => (
        <Row key={incident.id} color={severityColor(incident.severity)}>
          <Box sx={{ flex: 1, minWidth: 0 }}>
            <Typography fontWeight={700}>{incident.title}</Typography>
            <Typography variant="body2" color="text.secondary">{incident.description}</Typography>
            <Typography variant="caption" color="text.secondary">
              {label(incident.category)} on {incident.affectedHost} since {new Date(incident.createdAt).toLocaleString()}
              {`, ${incident.relatedEvents.length} related ${incident.relatedEvents.length === 1 ? 'event' : 'events'}`}
            </Typography>
          </Box>
          <Chip size="small" label={label(incident.severity)} sx={{ bgcolor: severityColor(incident.severity), color: '#0A0B0F' }} />
          <TextField
            select
            size="small"
            label="Status"
            disabled={readOnly}
            value={incident.status}
            sx={{ minWidth: 170 }}
            onChange={(e) => onStatus(incident.id, e.target.value as NexusIncident['status'])}
          >
            {INCIDENT_STATUSES.map((status) => <MenuItem key={status} value={status}>{label(status)}</MenuItem>)}
          </TextField>
        </Row>
      ))}
      {incidents.length === 0 && <Empty text="No incidents. Detection rules will open one when they fire." />}
      <LoadMore visible={hasMore} onClick={onLoadMore} />
    </Panel>
  );
}
