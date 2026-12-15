import { useEffect, useState } from 'react';
import {
  Alert,
  Box,
  CircularProgress,
  MenuItem,
  Paper,
  Stack,
  TextField,
  ToggleButton,
  ToggleButtonGroup,
  Typography,
} from '@mui/material';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import type { AuthSession, DailyConsumption, Device } from '../api';
import { ApiError, fetchConsumption } from '../api';

interface Props {
  session: AuthSession;
  devices: Device[];
  onUnauthorized: () => void;
}

type ChartType = 'bar' | 'line';

function today(): string {
  const now = new Date();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${now.getFullYear()}-${month}-${day}`;
}

export default function ConsumptionChart({ session, devices, onUnauthorized }: Props) {
  const [date, setDate] = useState(today());
  const [deviceId, setDeviceId] = useState('');
  const [chartType, setChartType] = useState<ChartType>('bar');
  const [data, setData] = useState<DailyConsumption | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!date) {
      return;
    }
    let cancelled = false;
    setLoading(true);
    setError('');
    fetchConsumption(session, date, deviceId || undefined)
      .then((result) => {
        if (!cancelled) {
          setData(result);
        }
      })
      .catch((e) => {
        if (cancelled) {
          return;
        }
        if (e instanceof ApiError && e.status === 401) {
          onUnauthorized();
        } else {
          setData(null);
          setError(e instanceof Error ? e.message : 'Could not load the consumption');
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [date, deviceId, session]);

  const points = (data?.hours ?? []).map((h) => ({ label: h.label, kwh: Number(h.kwh) }));
  const hasData = points.some((p) => p.kwh > 0);

  const axes = (
    <>
      <CartesianGrid strokeDasharray="3 3" />
      <XAxis dataKey="label" interval={1} tick={{ fontSize: 12 }} label={{ value: 'Hour', position: 'insideBottom', offset: -4 }} />
      <YAxis tick={{ fontSize: 12 }} label={{ value: 'Energy [kWh]', angle: -90, position: 'insideLeft' }} />
      <Tooltip formatter={(value) => [`${Number(value).toFixed(3)} kWh`, 'Energy']} />
    </>
  );

  return (
    <Paper sx={{ p: 2, mt: 3 }}>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} justifyContent="space-between" mb={2}>
        <Box>
          <Typography variant="h6">Historical energy consumption</Typography>
          <Typography variant="body2" color="text.secondary">
            Energy used in every hour of the selected day.
          </Typography>
        </Box>
        <Stack direction="row" spacing={2} alignItems="center" flexWrap="wrap" useFlexGap>
          <TextField
            label="Day"
            type="date"
            size="small"
            value={date}
            onChange={(e) => setDate(e.target.value)}
            slotProps={{ inputLabel: { shrink: true } }}
          />
          <TextField
            select
            label="Device"
            size="small"
            value={deviceId}
            onChange={(e) => setDeviceId(e.target.value)}
            sx={{ minWidth: 180 }}
          >
            <MenuItem value="">All devices</MenuItem>
            {devices.map((d) => (
              <MenuItem key={d.id} value={d.id}>{d.name}</MenuItem>
            ))}
          </TextField>
          <ToggleButtonGroup
            size="small"
            exclusive
            value={chartType}
            onChange={(_, value: ChartType | null) => value && setChartType(value)}
          >
            <ToggleButton value="bar">Bar</ToggleButton>
            <ToggleButton value="line">Line</ToggleButton>
          </ToggleButtonGroup>
        </Stack>
      </Stack>

      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

      <Box sx={{ height: 340, position: 'relative' }}>
        {loading && <CircularProgress size={28} sx={{ position: 'absolute', top: 8, right: 8 }} />}
        <ResponsiveContainer width="100%" height="100%">
          {chartType === 'bar' ? (
            <BarChart data={points} margin={{ top: 8, right: 16, bottom: 16, left: 8 }}>
              {axes}
              <Bar dataKey="kwh" fill="#2e7d32" />
            </BarChart>
          ) : (
            <LineChart data={points} margin={{ top: 8, right: 16, bottom: 16, left: 8 }}>
              {axes}
              <Line type="monotone" dataKey="kwh" stroke="#2e7d32" strokeWidth={2} dot={{ r: 3 }} />
            </LineChart>
          )}
        </ResponsiveContainer>
      </Box>

      <Typography color="text.secondary" variant="body2" mt={1}>
        {data && hasData
          ? `Total for ${data.date}: ${Number(data.totalKwh).toFixed(3)} kWh`
          : 'No measurements for this day.'}
      </Typography>
    </Paper>
  );
}
