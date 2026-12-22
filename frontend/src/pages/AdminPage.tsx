import { useEffect, useMemo, useRef, useState } from 'react';
import type { ReactNode } from 'react';
import { Alert, Box, Button, Stack, Typography } from '@mui/material';
import BuildOutlined from '@mui/icons-material/BuildOutlined';
import DashboardOutlined from '@mui/icons-material/DashboardOutlined';
import DnsOutlined from '@mui/icons-material/DnsOutlined';
import GppGoodOutlined from '@mui/icons-material/GppGoodOutlined';
import GroupOutlined from '@mui/icons-material/GroupOutlined';
import HistoryOutlined from '@mui/icons-material/HistoryOutlined';
import NotificationsActiveOutlined from '@mui/icons-material/NotificationsActiveOutlined';
import ReportProblemOutlined from '@mui/icons-material/ReportProblemOutlined';
import RuleOutlined from '@mui/icons-material/RuleOutlined';
import SupportAgentOutlined from '@mui/icons-material/SupportAgentOutlined';
import type { AuthSession } from '../api';
import AdminChatPanel from '../components/AdminChatPanel';
import AlertsTab from '../components/dashboard/AlertsTab';
import AuditTab from '../components/dashboard/AuditTab';
import DeadLetterBanner from '../components/dashboard/DeadLetterBanner';
import HostsTab from '../components/dashboard/HostsTab';
import IncidentsTab from '../components/dashboard/IncidentsTab';
import MaintenanceTab from '../components/dashboard/MaintenanceTab';
import OverviewTab from '../components/dashboard/OverviewTab';
import RegisterHostDialog from '../components/dashboard/RegisterHostDialog';
import RulesTab from '../components/dashboard/RulesTab';
import SecurityEventsTab from '../components/dashboard/SecurityEventsTab';
import UsersTab from '../components/dashboard/UsersTab';
import Header from '../components/Header';
import type { RailItem } from '../components/Header';
import { useNexusData } from '../hooks/useNexusData';
import { useRealtime } from '../realtime';
import { hues, mono } from '../theme';

interface Props { session: AuthSession; onLogout: () => void }

type TabId = 'overview' | 'hosts' | 'alerts' | 'events' | 'incidents' | 'rules' | 'maintenance' | 'audit' | 'users' | 'support';

interface Tab extends RailItem {
  id: TabId;
}

const closedIncident = ['RESOLVED', 'FALSE_POSITIVE'];

export default function AdminPage({ session, onLogout }: Props) {
  const [tabIndex, setTabIndex] = useState(0);
  const [hostDialog, setHostDialog] = useState(false);
  const [unreadChats, setUnreadChats] = useState(0);
  const data = useNexusData(session, onLogout);
  const { hosts, metrics, securityEvents, rules, maintenance, alerts, incidents, audit } = data;
  const admin = session.role === 'ADMIN';
  const readOnly = !admin;

  const loadRef = useRef(data.load);
  loadRef.current = data.load;
  useEffect(() => {
    void loadRef.current();
  }, []);

  useRealtime(session, {
    onNexus: () => void loadRef.current(),
    onError: data.setError,
  });

  const online = hosts.filter((h) => h.status === 'ONLINE').length;
  const activeIncidents = incidents.items.filter((i) => !closedIncident.includes(i.status)).length;
  const openAlerts = alerts.items.filter((a) => a.status === 'OPEN').length;
  const health = hosts.length ? (online / hosts.length) * 100 : 0;

  const headline = hosts.length === 0
    ? 'No hosts are registered yet.'
    : `${online} of ${hosts.length} hosts online. ${activeIncidents === 0 ? 'No open incidents.' : `${activeIncidents} open ${activeIncidents === 1 ? 'incident needs' : 'incidents need'} attention.`}`;

  const tabs = useMemo<Tab[]>(() => {
    const list: Tab[] = [
      { id: 'overview', label: 'Overview', icon: <DashboardOutlined />, color: hues.indigo, section: 'Infrastructure' },
      { id: 'hosts', label: 'Hosts', icon: <DnsOutlined />, color: hues.cyan, section: 'Infrastructure', count: hosts.length },
      { id: 'maintenance', label: 'Maintenance', icon: <BuildOutlined />, color: hues.amber, section: 'Infrastructure', count: maintenance.length },
      { id: 'alerts', label: 'Alerts', icon: <NotificationsActiveOutlined />, color: hues.amber, section: 'Security', count: openAlerts },
      { id: 'events', label: 'Security events', icon: <GppGoodOutlined />, color: hues.green, section: 'Security', count: securityEvents.length },
      { id: 'incidents', label: 'Incidents', icon: <ReportProblemOutlined />, color: hues.orange, section: 'Security', count: activeIncidents },
      { id: 'rules', label: 'Detection rules', icon: <RuleOutlined />, color: hues.purple, section: 'Security', count: rules.length },
      { id: 'audit', label: 'Audit log', icon: <HistoryOutlined />, color: hues.indigo, section: 'Administration' },
    ];
    if (admin) {
      list.push(
        { id: 'users', label: 'Users', icon: <GroupOutlined />, color: hues.cyan, section: 'Administration' },
        { id: 'support', label: 'Support', icon: <SupportAgentOutlined />, color: hues.green, section: 'Administration', count: unreadChats }
      );
    }
    return list;
  }, [hosts.length, maintenance.length, openAlerts, securityEvents.length, activeIncidents, rules.length, admin, unreadChats]);

  const current = tabs[Math.min(tabIndex, tabs.length - 1)];

  const content: Partial<Record<TabId, ReactNode>> = {
    overview: <OverviewTab session={session} hosts={hosts} metrics={metrics} incidents={incidents.items} />,
    hosts: (
      <HostsTab
        hosts={hosts}
        metrics={metrics}
        readOnly={readOnly}
        onToggleMonitoring={data.setHostMonitoring}
        onIssueKey={data.issueApiKey}
        onDelete={data.deleteHost}
      />
    ),
    maintenance: (
      <MaintenanceTab
        windows={maintenance}
        hosts={hosts}
        readOnly={readOnly}
        onSchedule={data.scheduleMaintenance}
        onCancel={(id) => void data.cancelMaintenance(id)}
      />
    ),
    alerts: (
      <AlertsTab
        alerts={alerts.items}
        hosts={hosts}
        hasMore={alerts.hasMore}
        readOnly={readOnly}
        onLoadMore={() => void alerts.loadMore()}
        onStatus={data.updateAlert}
      />
    ),
    events: <SecurityEventsTab events={securityEvents} />,
    incidents: (
      <IncidentsTab
        incidents={incidents.items}
        hasMore={incidents.hasMore}
        readOnly={readOnly}
        onLoadMore={() => void incidents.loadMore()}
        onStatus={data.updateIncident}
      />
    ),
    rules: (
      <RulesTab
        rules={rules}
        hosts={hosts}
        readOnly={readOnly}
        onToggle={(rule) => void data.toggleRule(rule)}
        onSave={data.saveRule}
        onDelete={data.deleteRule}
      />
    ),
    audit: <AuditTab entries={audit.items} hasMore={audit.hasMore} onLoadMore={() => void audit.loadMore()} />,
    users: admin ? <UsersTab session={session} onUnauthorized={onLogout} /> : null,
  };

  return (
    <Box sx={{ display: 'flex', flexDirection: { xs: 'column', md: 'row' }, minHeight: '100vh' }}>
      <Header session={session} items={tabs} active={tabs.indexOf(current)} health={health} onSelect={setTabIndex} onLogout={onLogout} />
      <Box component="main" sx={{ flex: 1, minWidth: 0, p: { xs: 2, md: 5 }, maxWidth: 1280 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} justifyContent="space-between" alignItems={{ sm: 'flex-end' }} spacing={2} mb={3}>
          <Box>
            <Typography sx={{ fontFamily: mono, fontSize: 13, color: hues.cyan }}>{current.label.toLowerCase()}</Typography>
            <Typography variant="h4" sx={{ maxWidth: 680 }}>{headline}</Typography>
          </Box>
          {admin && (
            <Button variant="contained" onClick={() => setHostDialog(true)} sx={{ alignSelf: { xs: 'flex-start', sm: 'auto' } }}>
              Register host
            </Button>
          )}
        </Stack>
        {readOnly && <Alert severity="info" sx={{ mb: 2 }}>You have read-only access.</Alert>}
        <DeadLetterBanner count={data.deadLetters} readOnly={readOnly} onReplay={() => void data.replayDeadLetters()} />
        {data.error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => data.setError('')}>{data.error}</Alert>}

        {content[current.id]}
        {admin && (
          <Box hidden={current.id !== 'support'}>
            <AdminChatPanel session={session} active={current.id === 'support'} onUnreadChange={setUnreadChats} onUnauthorized={onLogout} />
          </Box>
        )}
      </Box>

      {admin && <RegisterHostDialog open={hostDialog} onClose={() => setHostDialog(false)} onSubmit={data.registerHost} />}
    </Box>
  );
}
