import { useEffect, useRef, useState } from 'react';
import { Alert, Box, Chip, Container, Paper, Snackbar, Stack, Typography } from '@mui/material';
import type { AuthSession, Device } from '../api';
import { ApiError, request } from '../api';
import type { ChatMessage, OverconsumptionAlert } from '../chat';
import { describeAlert, fetchHistory, mergeMessage } from '../chat';
import AlertsPanel from '../components/AlertsPanel';
import ChatWidget from '../components/ChatWidget';
import ConsumptionChart from '../components/ConsumptionChart';
import DeviceCard from '../components/DeviceCard';
import Header from '../components/Header';
import { useRealtime } from '../realtime';

interface Props {
  session: AuthSession;
  onLogout: () => void;
}

export default function ClientPage({ session, onLogout }: Props) {
  const [devices, setDevices] = useState<Device[]>([]);
  const [error, setError] = useState('');
  const [alerts, setAlerts] = useState<OverconsumptionAlert[]>([]);
  const [toast, setToast] = useState<OverconsumptionAlert | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [chatOpen, setChatOpen] = useState(false);
  const [unread, setUnread] = useState(0);
  const chatOpenRef = useRef(false);
  chatOpenRef.current = chatOpen;

  const { connected, send } = useRealtime(session, {
    onAlert: (alert) => {
      setAlerts((current) => [alert, ...current].slice(0, 20));
      setToast(alert);
    },
    onChat: (message) => {
      setMessages((current) => mergeMessage(current, message));
      if (message.source !== 'USER' && !chatOpenRef.current) {
        setUnread((count) => count + 1);
      }
    },
    onError: setError,
  });

  useEffect(() => {
    request<Device[]>(`/devices?userId=${encodeURIComponent(session.userId)}`, session)
      .then(setDevices)
      .catch((e) => {
        if (e instanceof ApiError && e.status === 401) {
          onLogout();
        } else {
          setError(e instanceof Error ? e.message : 'Could not load devices');
        }
      });
    fetchHistory(session, session.userId)
      .then((history) => setMessages((current) => history.reduce(mergeMessage, current)))
      .catch((e) => {
        if (e instanceof ApiError && e.status === 401) {
          onLogout();
        }
      });
  }, []);

  function toggleChat() {
    setChatOpen((open) => !open);
    setUnread(0);
  }

  return (
    <>
      <Header session={session} onLogout={onLogout} />
      <Container maxWidth="xl" sx={{ py: 4 }}>
        <Typography variant="h4" fontWeight={800}>Dashboard</Typography>
        <Typography color="text.secondary" mb={3}>Your devices and their energy consumption.</Typography>

        {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError('')}>{error}</Alert>}

        <AlertsPanel alerts={alerts} onClear={() => setAlerts([])} />

        <Paper sx={{ p: 2 }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
            <Typography variant="h6">My devices</Typography>
            <Chip label={`${devices.length} assigned`} color="success" />
          </Stack>

          <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(260px, 1fr))', gap: 2 }}>
            {devices.map((d) => (
              <DeviceCard key={d.id} device={d} />
            ))}
          </Box>
          {devices.length === 0 && (
            <Typography color="text.secondary" py={5} textAlign="center">No devices found.</Typography>
          )}
        </Paper>

        <ConsumptionChart session={session} devices={devices} onUnauthorized={onLogout} />
      </Container>

      <ChatWidget
        open={chatOpen}
        unread={unread}
        connected={connected}
        messages={messages}
        onToggle={toggleChat}
        onSend={(text) => send(text)}
      />

      <Snackbar
        open={toast !== null}
        autoHideDuration={10000}
        onClose={() => setToast(null)}
        anchorOrigin={{ vertical: 'top', horizontal: 'right' }}
      >
        <Alert severity="warning" variant="filled" onClose={() => setToast(null)}>
          {toast ? describeAlert(toast) : ''}
        </Alert>
      </Snackbar>
    </>
  );
}
