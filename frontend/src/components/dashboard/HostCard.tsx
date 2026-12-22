import type { ReactNode } from 'react';
import { Box, Stack, Typography } from '@mui/material';
import type { InfrastructureMetric, MonitoredHost } from '../../api';
import { hues, label, mono } from '../../theme';
import { Panel } from './primitives';

interface Props {
  host: MonitoredHost;
  latest?: InfrastructureMetric;
  actions?: ReactNode;
}

export default function HostCard({ host, latest, actions }: Props) {
  const color = host.status === 'ONLINE' ? hues.green : host.status === 'OFFLINE' ? hues.red : '#6B7280';
  return (
    <Panel color={color} sx={{ p: 2 }}>
      <Stack direction="row" alignItems="center" spacing={1.5} mb={2}>
        <Box sx={{ width: 40, height: 40, borderRadius: 2, bgcolor: `${color}1F`, color, display: 'grid', placeItems: 'center', fontFamily: mono, fontWeight: 700 }}>
          {host.name.slice(0, 2).toUpperCase()}
        </Box>
        <Box sx={{ flex: 1, minWidth: 0 }}>
          <Typography fontWeight={600} noWrap>{host.name}</Typography>
          <Typography sx={{ fontFamily: mono, fontSize: 12, color: '#6B7285' }} noWrap>{host.ipAddress}</Typography>
        </Box>
        <Typography sx={{ fontSize: 12, fontWeight: 600, color, display: 'flex', alignItems: 'center', gap: 0.75 }}>
          <Box component="span" sx={{ width: 7, height: 7, borderRadius: '50%', bgcolor: color }} />
          {host.status === 'ONLINE' ? 'Active' : label(host.status)}
        </Typography>
      </Stack>
      {latest ? (
        <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 1 }}>
          {[['CPU', latest.cpuPercent], ['RAM', latest.ramPercent], ['Disk', latest.diskPercent]].map(([name, value]) => (
            <Box key={String(name)} sx={{ bgcolor: '#12151C', borderRadius: 1.5, p: 1 }}>
              <Typography sx={{ fontSize: 11, color: '#6B7285' }}>{String(name)}</Typography>
              <Typography sx={{ fontFamily: mono, fontWeight: 600 }}>{Number(value).toFixed(0)}%</Typography>
            </Box>
          ))}
        </Box>
      ) : (
        <Typography variant="body2" color="text.secondary">No telemetry received yet</Typography>
      )}
      <Stack direction="row" alignItems="center" justifyContent="space-between" mt={2} spacing={1} flexWrap="wrap" useFlexGap>
        <Typography sx={{ fontSize: 12, color: '#6B7285' }}>
          {label(host.environment)}{latest?.simulated ? ', simulated' : ''}{host.apiKeyConfigured ? ', API key set' : ''}
        </Typography>
        {actions && <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>{actions}</Stack>}
      </Stack>
    </Panel>
  );
}
