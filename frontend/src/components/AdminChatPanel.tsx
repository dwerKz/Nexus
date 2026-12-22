import { useCallback, useEffect, useRef, useState } from 'react';
import { Alert, Badge, Box, Chip, IconButton, List, ListItemButton, ListItemText, Paper, Stack, TextField, Typography } from '@mui/material';
import SendIcon from '@mui/icons-material/Send';
import type { AuthSession } from '../api';
import { ApiError } from '../api';
import type { ChatMessage, ConversationSummary } from '../chat';
import { fetchConversations, fetchHistory, formatTime, mergeMessage } from '../chat';
import { useRealtime } from '../realtime';
import MessageBubble from './MessageBubble';

interface Props {
  session: AuthSession;
  active: boolean;
  onUnreadChange: (count: number) => void;
  onUnauthorized: () => void;
}

interface ConversationView extends ConversationSummary {
  unread: number;
}

function newestFirst(a: ConversationView, b: ConversationView): number {
  return Date.parse(b.lastMessageAt) - Date.parse(a.lastMessageAt);
}

function upsert(list: ConversationView[], message: ChatMessage, visible: boolean): ConversationView[] {
  const existing = list.find((item) => item.userId === message.conversationUserId);
  const incoming = message.source === 'USER' && !visible ? 1 : 0;
  const updated: ConversationView = {
    userId: message.conversationUserId,
    username: message.username ?? existing?.username ?? null,
    lastMessage: message.text,
    lastMessageAt: message.sentAt,
    unread: (existing?.unread ?? 0) + incoming,
  };
  return [updated, ...list.filter((item) => item.userId !== message.conversationUserId)];
}

export default function AdminChatPanel({ session, active, onUnreadChange, onUnauthorized }: Props) {
  const [conversations, setConversations] = useState<ConversationView[]>([]);
  const [threads, setThreads] = useState<Record<string, ChatMessage[]>>({});
  const [selected, setSelected] = useState<string | null>(null);
  const [text, setText] = useState('');
  const [error, setError] = useState('');
  const end = useRef<HTMLDivElement>(null);
  const selectedRef = useRef<string | null>(null);
  selectedRef.current = selected;
  const activeRef = useRef(active);
  activeRef.current = active;
  const sessionRef = useRef(session);
  sessionRef.current = session;
  const unreadRef = useRef(onUnreadChange);
  unreadRef.current = onUnreadChange;

  const { connected, send } = useRealtime(session, {
    onAdminChat: (message) => {
      const userId = message.conversationUserId;
      setThreads((current) =>
        current[userId] ? { ...current, [userId]: mergeMessage(current[userId], message) } : current
      );
      setConversations((current) => upsert(current, message, selectedRef.current === userId && activeRef.current));
    },
    onError: setError,
  });

  const unauthorizedRef = useRef(onUnauthorized);
  unauthorizedRef.current = onUnauthorized;

  const handleError = useCallback((e: unknown) => {
    if (e instanceof ApiError && e.status === 401) {
      unauthorizedRef.current();
      return;
    }
    setError(e instanceof Error ? e.message : 'Something went wrong');
  }, []);

  useEffect(() => {
    fetchConversations(sessionRef.current)
      .then((loaded) =>
        setConversations((current) => {
          const known = new Set(current.map((item) => item.userId));
          const added = loaded.filter((item) => !known.has(item.userId)).map((item) => ({ ...item, unread: 0 }));
          return [...current, ...added].sort(newestFirst);
        })
      )
      .catch(handleError);
  }, [handleError]);

  useEffect(() => {
    unreadRef.current(conversations.reduce((total, item) => total + item.unread, 0));
  }, [conversations]);

  useEffect(() => {
    if (active && selected) {
      setConversations((current) => current.map((item) => (item.userId === selected ? { ...item, unread: 0 } : item)));
    }
  }, [active, selected]);

  const thread = selected ? threads[selected] ?? [] : [];

  useEffect(() => {
    if (active) {
      end.current?.scrollIntoView({ behavior: 'smooth' });
    }
  }, [thread.length, selected, active]);

  async function select(userId: string) {
    setSelected(userId);
    setError('');
    setConversations((current) => current.map((item) => (item.userId === userId ? { ...item, unread: 0 } : item)));
    if (threads[userId]) {
      return;
    }
    try {
      const history = await fetchHistory(session, userId);
      setThreads((current) => ({ ...current, [userId]: history.reduce(mergeMessage, current[userId] ?? []) }));
    } catch (e) {
      handleError(e);
    }
  }

  function submit() {
    const value = text.trim();
    if (!value || !selected) {
      return;
    }
    if (send(value, selected)) {
      setText('');
      setError('');
    } else {
      setError('Not connected, try again in a moment');
    }
  }

  const current = conversations.find((item) => item.userId === selected);

  return (
    <Paper sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', md: '300px 1fr' }, height: 560, overflow: 'hidden' }}>
      <Box sx={{ borderRight: { md: '1px solid #262B36' }, overflowY: 'auto', maxHeight: { xs: 200, md: 'none' } }}>
        <Typography variant="h6" sx={{ p: 2 }}>Conversations</Typography>
        <List disablePadding>
          {conversations.map((item) => (
            <ListItemButton key={item.userId} selected={item.userId === selected} onClick={() => select(item.userId)}>
              <ListItemText
                primary={item.username || item.userId}
                secondary={item.lastMessage}
                slotProps={{ secondary: { noWrap: true } }}
              />
              <Badge color="error" badgeContent={item.unread} sx={{ ml: 2 }} />
            </ListItemButton>
          ))}
        </List>
        {conversations.length === 0 && (
          <Typography color="text.secondary" px={2} variant="body2">No conversations yet.</Typography>
        )}
      </Box>

      <Box sx={{ display: 'flex', flexDirection: 'column', minHeight: 0 }}>
        <Stack direction="row" alignItems="center" spacing={1} sx={{ p: 2, borderBottom: '1px solid #262B36' }}>
          <Typography variant="h6" sx={{ flex: 1 }}>
            {current ? current.username || current.userId : 'Select a conversation'}
          </Typography>
          <Chip size="small" label={connected ? 'Online' : 'Connecting...'} color={connected ? 'success' : 'default'} />
        </Stack>

        {error && <Alert severity="error" onClose={() => setError('')} sx={{ m: 1 }}>{error}</Alert>}

        <Stack spacing={1} sx={{ flex: 1, overflowY: 'auto', p: 2, bgcolor: 'background.default' }}>
          {selected && thread.length === 0 && (
            <Typography color="text.secondary" variant="body2" textAlign="center">No messages.</Typography>
          )}
          {thread.map((message) => (
            <MessageBubble key={message.messageId} message={message} viewer="ADMIN" />
          ))}
          <div ref={end} />
        </Stack>

        <Stack direction="row" spacing={1} alignItems="flex-end" sx={{ p: 1.5, borderTop: '1px solid #262B36' }}>
          <TextField
            fullWidth
            size="small"
            multiline
            maxRows={3}
            disabled={!selected}
            placeholder={selected ? `Reply to ${current?.username || 'the user'}` : 'Select a conversation first'}
            value={text}
            onChange={(e) => setText(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                submit();
              }
            }}
            slotProps={{ htmlInput: { maxLength: 1000 } }}
          />
          <IconButton color="primary" onClick={submit} disabled={!selected || !connected || !text.trim()} aria-label="send">
            <SendIcon />
          </IconButton>
        </Stack>
        {current && (
          <Typography variant="caption" color="text.secondary" sx={{ px: 2, pb: 1 }}>
            Last activity {formatTime(current.lastMessageAt)}. While you are replying the bot stays quiet for this user.
          </Typography>
        )}
      </Box>
    </Paper>
  );
}
