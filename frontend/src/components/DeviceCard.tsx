import type { ReactNode } from 'react';
import { Card, CardContent, Divider, Stack, Typography } from '@mui/material';
import type { Device } from '../api';

interface Props {
  device: Device;
  actions?: ReactNode;
  footer?: ReactNode;
}

export default function DeviceCard({ device, actions, footer }: Props) {
  return (
    <Card variant="outlined">
      <CardContent>
        <Stack direction="row" justifyContent="space-between">
          <Typography fontWeight={700}>{device.name}</Typography>
          {actions}
        </Stack>
        <Typography variant="h5" color="primary" my={1}>
          {device.maxConsumption}{' '}
          <Typography component="span" variant="body2" color="text.secondary">
            kW max
          </Typography>
        </Typography>
        <Typography color="text.secondary" variant="body2" minHeight={40}>
          {device.description || 'No description'}
        </Typography>
        <Divider sx={{ my: 1.5 }} />
        <Typography variant="caption" color="text.secondary">
          Device ID
        </Typography>
        <Typography variant="caption" display="block" sx={{ overflowWrap: 'anywhere' }}>
          {device.id}
        </Typography>
        {footer}
      </CardContent>
    </Card>
  );
}
