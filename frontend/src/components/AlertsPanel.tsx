import { Alert, Button, Paper, Stack, Typography } from '@mui/material';
import type { OverconsumptionAlert } from '../chat';
import { describeAlert, formatTime } from '../chat';

interface Props {
  alerts: OverconsumptionAlert[];
  onClear: () => void;
}

export default function AlertsPanel({ alerts, onClear }: Props) {
  if (alerts.length === 0) {
    return null;
  }
  return (
    <Paper sx={{ p: 2, mb: 3 }}>
      <Stack direction="row" justifyContent="space-between" alignItems="center" mb={1}>
        <Typography variant="h6">Overconsumption alerts</Typography>
        <Button size="small" onClick={onClear}>Clear</Button>
      </Stack>
      <Stack spacing={1}>
        {alerts.map((alert) => (
          <Alert key={`${alert.deviceId}-${alert.hourStart}-${alert.occurredAt}`} severity="warning">
            {describeAlert(alert)}
            <Typography variant="caption" display="block" color="text.secondary">
              Received at {formatTime(alert.occurredAt)}
            </Typography>
          </Alert>
        ))}
      </Stack>
    </Paper>
  );
}
