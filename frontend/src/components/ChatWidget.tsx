import { useEffect, useRef, useState } from 'react';
import { Badge, Box, Chip, Fab, IconButton, Paper, Stack, TextField, Typography } from '@mui/material';
import ChatIcon from '@mui/icons-material/Chat';
import CloseIcon from '@mui/icons-material/Close';
import SendIcon from '@mui/icons-material/Send';
import type { ChatMessage } from '../chat';
import MessageBubble from './MessageBubble';

interface Props {
  open: boolean;
  unread: number;
  connected: boolean;
  messages: ChatMessage[];
  onToggle: () => void;
  onSend: (text: string) => boolean;
}

export default function ChatWidget({ open, unread, connected, messages, onToggle, onSend }: Props) {
  const [text, setText] = useState('');
  const [failed, setFailed] = useState(false);
  const end = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (open) {
      end.current?.scrollIntoView({ behavior: 'smooth' });
    }
  }, [messages, open]);

  function submit() {
    const value = text.trim();
    if (!value) {
      return;
    }
    if (onSend(value)) {
      setText('');
      setFailed(false);
    } else {
      setFailed(true);
    }
  }

  return (
    <>
      {open && (
        <Paper
          elevation={8}
          sx={{
            position: 'fixed',
            right: 24,
            bottom: 96,
            width: { xs: 'calc(100vw - 32px)', sm: 380 },
            height: 480,
            display: 'flex',
            flexDirection: 'column',
            overflow: 'hidden',
            zIndex: 1200,
          }}
        >
          <Stack direction="row" alignItems="center" spacing={1} sx={{ p: 1.5, bgcolor: 'primary.main', color: 'primary.contrastText' }}>
            <Typography fontWeight={700} sx={{ flex: 1 }}>Support chat</Typography>
            <Chip
              size="small"
              label={connected ? 'Online' : 'Connecting...'}
              color={connected ? 'success' : 'default'}
            />
            <IconButton size="small" onClick={onToggle} aria-label="close chat" sx={{ color: 'inherit' }}>
              <CloseIcon fontSize="small" />
            </IconButton>
          </Stack>

          <Stack spacing={1} sx={{ flex: 1, overflowY: 'auto', p: 1.5, bgcolor: 'background.default' }}>
            {messages.length === 0 && (
              <Typography color="text.secondary" variant="body2" textAlign="center" py={4}>
                Ask a question about your devices or consumption. An administrator can also answer you here.
              </Typography>
            )}
            {messages.map((message) => (
              <MessageBubble key={message.messageId} message={message} viewer="CLIENT" />
            ))}
            <div ref={end} />
          </Stack>

          <Box sx={{ p: 1, borderTop: '1px solid #e5e9ef' }}>
            <Stack direction="row" spacing={1} alignItems="flex-end">
              <TextField
                fullWidth
                size="small"
                multiline
                maxRows={3}
                placeholder={connected ? 'Write a message' : 'Waiting for the connection'}
                value={text}
                error={failed}
                helperText={failed ? 'Not connected, try again in a moment' : undefined}
                onChange={(e) => setText(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' && !e.shiftKey) {
                    e.preventDefault();
                    submit();
                  }
                }}
                slotProps={{ htmlInput: { maxLength: 1000 } }}
              />
              <IconButton color="primary" onClick={submit} disabled={!connected || !text.trim()} aria-label="send">
                <SendIcon />
              </IconButton>
            </Stack>
          </Box>
        </Paper>
      )}

      <Fab color="primary" onClick={onToggle} aria-label="open chat" sx={{ position: 'fixed', right: 24, bottom: 24, zIndex: 1200 }}>
        <Badge color="error" badgeContent={unread}>
          <ChatIcon />
        </Badge>
      </Fab>
    </>
  );
}
