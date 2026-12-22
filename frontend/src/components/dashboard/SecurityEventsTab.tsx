import { Box, Chip, Typography } from '@mui/material';
import type { SecurityEvent } from '../../api';
import { hues, label, line } from '../../theme';
import { Empty, Panel, Row } from './primitives';

export default function SecurityEventsTab({ events }: { events: SecurityEvent[] }) {
  return (
    <Panel sx={{ overflow: 'hidden' }}>
      {events.map((event) => {
        const failed = /fail|denied|block|reject/i.test(event.outcome || '');
        return (
          <Row key={event.id} color={failed ? hues.red : line}>
            <Box sx={{ flex: 1, minWidth: 0 }}>
              <Typography fontWeight={700}>{label(event.eventType)}</Typography>
              <Typography variant="body2" color="text.secondary">{event.details || event.username || event.sourceIp}</Typography>
            </Box>
            <Chip size="small" variant="outlined" color={failed ? 'error' : 'default'} label={label(event.outcome) || 'Unknown'} />
            {event.simulated && <Chip size="small" color="warning" label="Simulated" />}
            <Typography variant="body2" color="text.secondary">{new Date(event.occurredAt).toLocaleString()}</Typography>
          </Row>
        );
      })}
      {events.length === 0 && <Empty text="No security events recorded." />}
    </Panel>
  );
}
