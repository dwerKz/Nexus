import type { ReactNode } from 'react';
import { Box, Paper, Stack, Typography } from '@mui/material';
import { hues, line } from '../../theme';

export function Panel({ color, children, sx }: { color?: string; children: ReactNode; sx?: object }) {
  return <Paper sx={{ borderColor: color ? `${color}55` : line, ...sx }}>{children}</Paper>;
}

export function Bar({ value, color }: { value: number; color: string }) {
  const tone = value >= 90 ? hues.red : value >= 75 ? hues.amber : color;
  return (
    <Box sx={{ height: 6, borderRadius: 3, bgcolor: '#1C202B', overflow: 'hidden' }}>
      <Box sx={{ height: '100%', width: `${Math.min(100, Math.max(0, value))}%`, bgcolor: tone, borderRadius: 3 }} />
    </Box>
  );
}

export function Row({ color, children }: { color: string; children: ReactNode }) {
  return (
    <Stack
      direction={{ xs: 'column', md: 'row' }}
      alignItems={{ md: 'center' }}
      spacing={2}
      sx={{ p: 2, borderBottom: `1px dashed ${line}`, borderLeft: `3px solid ${color}`, '&:last-child': { borderBottom: 0 } }}
    >
      {children}
    </Stack>
  );
}

export function Empty({ text }: { text: string }) {
  return <Typography py={6} textAlign="center" color="text.secondary">{text}</Typography>;
}
