import { useEffect, useRef, useState } from 'react';
import { Box, IconButton, Stack, Typography } from '@mui/material';
import LogoutIcon from '@mui/icons-material/Logout';
import type { AuthSession } from '../api';
import { ApiError } from '../api';
import type { ChatMessage } from '../chat';
import { fetchHistory, mergeMessage } from '../chat';
import ChatWidget from '../components/ChatWidget';
import { useRealtime } from '../realtime';
import { ink, line } from '../theme';

interface Props { session: AuthSession; onLogout: () => void }

export default function ClientPage({ session, onLogout }: Props) {
  const [open, setOpen] = useState(true);
  const [unread, setUnread] = useState(0);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const openRef = useRef(open);
  openRef.current = open;
  const sessionRef = useRef(session);
  sessionRef.current = session;
  const logoutRef = useRef(onLogout);
  logoutRef.current = onLogout;

  const { connected, send } = useRealtime(session, {
    onChat: (message) => {
      setMessages((current) => mergeMessage(current, message));
      if (!openRef.current && message.source !== 'USER') {
        setUnread((count) => count + 1);
      }
    },
  });

  useEffect(() => {
    fetchHistory(sessionRef.current, sessionRef.current.userId)
      .then((history) => setMessages((current) => history.reduce(mergeMessage, current)))
      .catch((failure) => {
        if (failure instanceof ApiError && failure.status === 401) logoutRef.current();
      });
  }, []);

  function toggle() {
    setOpen((value) => !value);
    setUnread(0);
  }

  return (
    <Box sx={{ minHeight: '100vh', bgcolor: ink }}>
      <Stack direction="row" alignItems="center" justifyContent="space-between" sx={{ px: 3, py: 2, borderBottom: `1px dashed ${line}` }}>
        <Typography sx={{ fontWeight: 800, letterSpacing: '0.04em' }}>NEXUS</Typography>
        <Stack direction="row" alignItems="center" spacing={1}>
          <Typography variant="body2" color="text.secondary">{session.username}</Typography>
          <IconButton onClick={onLogout} aria-label="Sign out" sx={{ color: '#A3A9B8' }}><LogoutIcon /></IconButton>
        </Stack>
      </Stack>
      <Box sx={{ p: { xs: 3, md: 6 }, maxWidth: 720 }}>
        <Typography variant="h4" mb={1}>How can we help?</Typography>
        <Typography color="text.secondary">
          Ask a question in the chat. Common questions are answered right away and an administrator replies to the rest.
        </Typography>
      </Box>
      <ChatWidget open={open} unread={unread} connected={connected} messages={messages} onToggle={toggle} onSend={(text) => send(text)} />
    </Box>
  );
}
