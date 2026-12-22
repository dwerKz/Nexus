import { useMemo, useState } from 'react';
import { Box, MenuItem, Stack, TextField, Typography } from '@mui/material';
import { Area, AreaChart, CartesianGrid, Cell, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import BoltOutlined from '@mui/icons-material/BoltOutlined';
import MemoryOutlined from '@mui/icons-material/MemoryOutlined';
import SettingsOutlined from '@mui/icons-material/SettingsOutlined';
import StorageOutlined from '@mui/icons-material/StorageOutlined';
import type { AuthSession, InfrastructureMetric, MonitoredHost, NexusIncident } from '../../api';
import { RANGES, useMetricSeries } from '../../hooks/useMetricSeries';
import { hues, label, line, mono, severityColor } from '../../theme';
import HostCard from './HostCard';
import Stat from './Stat';
import { Empty, Panel } from './primitives';

interface Props {
  session: AuthSession;
  hosts: MonitoredHost[];
  metrics: InfrastructureMetric[];
  incidents: NexusIncident[];
}

const tooltipStyle = { background: '#0D0F14', border: `1px dashed ${line}`, borderRadius: 8, color: '#E8EAF0' };

export default function OverviewTab({ session, hosts, metrics, incidents }: Props) {
  const [chartHost, setChartHost] = useState('all');
  const [hours, setHours] = useState(6);
  const series = useMetricSeries(session, chartHost, hours, metrics[0]?.id ?? '');
  const chart = useMemo(() => series.map((bucket) => ({
    time: new Date(bucket.start).toLocaleTimeString([], hours > 24
      ? { weekday: 'short', hour: '2-digit', minute: '2-digit' }
      : { hour: '2-digit', minute: '2-digit' }),
    cpu: bucket.cpuPercent,
    ram: bucket.ramPercent,
  })), [series, hours]);

  const hostRows = hosts.map((host) => ({ host, latest: metrics.find((m) => m.hostId === host.id) }));
  const latestPerHost = hostRows.map((r) => r.latest).filter((m): m is InfrastructureMetric => !!m);
  const avg = (pick: (m: InfrastructureMetric) => number) =>
    latestPerHost.length ? latestPerHost.reduce((t, m) => t + pick(m), 0) / latestPerHost.length : 0;
  const cpuAvg = avg((m) => m.cpuPercent);
  const ramAvg = avg((m) => m.ramPercent);
  const diskAvg = avg((m) => m.diskPercent);
  const netMbps = latestPerHost.reduce((t, m) => t + (m.networkRxMbps ?? 0) + (m.networkTxMbps ?? 0), 0);
  const netValue = netMbps >= 1000 ? (netMbps / 1000).toFixed(1) : netMbps.toFixed(0);
  const netUnit = netMbps >= 1000 ? 'Gbps' : 'Mbps';
  const bySeverity = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'].map((s) => ({
    name: label(s),
    value: incidents.filter((i) => i.severity?.toUpperCase() === s).length,
    color: severityColor(s),
  }));
  const incidentTotal = bySeverity.reduce((t, x) => t + x.value, 0);

  return (
    <Stack spacing={2.5}>
      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', sm: 'repeat(2, 1fr)', lg: 'repeat(4, 1fr)' }, gap: 2 }}>
        <Stat name="CPU usage" icon={<MemoryOutlined />} color={hues.cyan} value={cpuAvg.toFixed(0)} unit="%" percent={cpuAvg} caption={`${latestPerHost.length} hosts reporting`} />
        <Stat name="Memory" icon={<StorageOutlined />} color={hues.purple} value={ramAvg.toFixed(0)} unit="%" percent={ramAvg} caption="average across hosts" />
        <Stat name="Disk" icon={<SettingsOutlined />} color={hues.orange} value={diskAvg.toFixed(0)} unit="%" percent={diskAvg} caption="average across hosts" />
        <Stat name="Network" icon={<BoltOutlined />} color={hues.green} value={netValue} unit={netUnit} percent={Math.min(100, netMbps / 10)} caption="rx + tx, all hosts" />
      </Box>

      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', lg: '2fr 1fr' }, gap: 2 }}>
        <Panel color={hues.indigo} sx={{ p: 2, height: 360 }}>
          <Stack direction={{ xs: 'column', sm: 'row' }} justifyContent="space-between" spacing={1} mb={1}>
            <Box>
              <Typography variant="h6">Resource usage</Typography>
              <Typography sx={{ fontFamily: mono, fontSize: 12, color: '#6B7285' }}>
                {chartHost === 'all' ? 'Average of all hosts' : hosts.find((h) => h.id === chartHost)?.name}, CPU and RAM
              </Typography>
            </Box>
            <Stack direction="row" spacing={1}>
              <TextField select size="small" label="Host" value={chartHost} sx={{ minWidth: 150 }}
                onChange={(e) => setChartHost(e.target.value)}>
                <MenuItem value="all">All hosts</MenuItem>
                {hosts.map((host) => <MenuItem key={host.id} value={host.id}>{host.name}</MenuItem>)}
              </TextField>
              <TextField select size="small" label="Range" value={hours} sx={{ minWidth: 140 }}
                onChange={(e) => setHours(Number(e.target.value))}>
                {RANGES.map((range) => <MenuItem key={range.hours} value={range.hours}>{range.label}</MenuItem>)}
              </TextField>
            </Stack>
          </Stack>
          <ResponsiveContainer width="100%" height="75%">
            <AreaChart data={chart}>
              <defs>
                <linearGradient id="gcpu" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor={hues.cyan} stopOpacity={0.4} /><stop offset="100%" stopColor={hues.cyan} stopOpacity={0} /></linearGradient>
                <linearGradient id="gram" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor={hues.indigo} stopOpacity={0.35} /><stop offset="100%" stopColor={hues.indigo} stopOpacity={0} /></linearGradient>
              </defs>
              <CartesianGrid vertical={false} stroke={line} strokeDasharray="3 3" />
              <XAxis dataKey="time" tick={{ fontSize: 11, fill: '#6B7285' }} stroke={line} />
              <YAxis domain={[0, 100]} unit="%" tick={{ fontSize: 11, fill: '#6B7285' }} stroke={line} />
              <Tooltip contentStyle={tooltipStyle} />
              <Area type="monotone" dataKey="cpu" name="CPU" stroke={hues.cyan} strokeWidth={2} fill="url(#gcpu)" />
              <Area type="monotone" dataKey="ram" name="RAM" stroke={hues.indigo} strokeWidth={2} fill="url(#gram)" />
            </AreaChart>
          </ResponsiveContainer>
        </Panel>

        <Panel color={hues.red} sx={{ p: 2 }}>
          <Typography variant="h6">Incident distribution</Typography>
          <Typography sx={{ fontFamily: mono, fontSize: 12, color: '#6B7285' }}>By severity</Typography>
          <Box sx={{ position: 'relative', height: 190, my: 1 }}>
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie data={incidentTotal ? bySeverity : [{ name: 'None', value: 1, color: '#1C202B' }]} dataKey="value" innerRadius={60} outerRadius={80} paddingAngle={incidentTotal ? 2 : 0} stroke="none">
                  {(incidentTotal ? bySeverity : [{ color: '#1C202B' }]).map((x, i) => <Cell key={i} fill={x.color} />)}
                </Pie>
              </PieChart>
            </ResponsiveContainer>
            <Box sx={{ position: 'absolute', inset: 0, display: 'grid', placeItems: 'center', pointerEvents: 'none', textAlign: 'center' }}>
              <Box>
                <Typography sx={{ fontFamily: mono, fontWeight: 700, fontSize: 28, lineHeight: 1 }}>{incidentTotal}</Typography>
                <Typography sx={{ fontSize: 12, color: '#6B7285' }}>total</Typography>
              </Box>
            </Box>
          </Box>
          <Stack spacing={0.75}>
            {bySeverity.map((x) => (
              <Stack key={x.name} direction="row" alignItems="center" spacing={1}>
                <Box sx={{ width: 8, height: 8, borderRadius: '50%', bgcolor: x.color }} />
                <Typography variant="body2" sx={{ flex: 1 }}>{x.name}</Typography>
                <Typography sx={{ fontFamily: mono, fontSize: 13 }}>{x.value}</Typography>
              </Stack>
            ))}
          </Stack>
        </Panel>
      </Box>

      <Typography variant="h6" sx={{ pt: 1 }}>Hosts</Typography>
      <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(260px, 1fr))', gap: 2 }}>
        {hostRows.map(({ host, latest }) => <HostCard key={host.id} host={host} latest={latest} />)}
      </Box>
      {hosts.length === 0 && <Empty text="Register a host to start collecting telemetry." />}
    </Stack>
  );
}
