import type { ReactNode } from 'react';
import { Box, Stack, Typography } from '@mui/material';
import { mono } from '../../theme';
import { Bar, Panel } from './primitives';

interface Props {
  name: string;
  icon: ReactNode;
  color: string;
  value: string;
  unit: string;
  caption: string;
  percent: number;
}

export default function Stat({ name, icon, color, value, unit, caption, percent }: Props) {
  return (
    <Panel color={color} sx={{ p: 2 }}>
      <Stack direction="row" justifyContent="space-between" alignItems="center">
        <Typography sx={{ fontSize: 11, fontWeight: 600, letterSpacing: '0.06em', textTransform: 'uppercase', color: 'text.secondary' }}>{name}</Typography>
        <Box sx={{ color, display: 'flex', '& svg': { fontSize: 18 } }}>{icon}</Box>
      </Stack>
      <Typography sx={{ fontFamily: mono, fontWeight: 700, fontSize: 32, my: 1 }}>
        {value}<Box component="span" sx={{ color, fontSize: '0.5em', ml: 0.4 }}>{unit}</Box>
      </Typography>
      <Bar value={percent} color={color} />
      <Typography sx={{ fontFamily: mono, fontSize: 12, color: '#6B7285', mt: 1 }}>{caption}</Typography>
    </Panel>
  );
}
