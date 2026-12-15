import { Box, Typography } from '@mui/material';
import type { Role } from '../api';
import type { ChatMessage } from '../chat';
import { formatTime } from '../chat';

interface Props {
  message: ChatMessage;
  viewer: Role;
}

function labelOf(message: ChatMessage, viewer: Role): string {
  switch (message.source) {
    case 'BOT_RULE':
      return 'Support bot';
    case 'BOT_AI':
      return 'AI assistant';
    case 'ADMIN':
      return viewer === 'ADMIN' ? message.senderName || 'Administrator' : 'Administrator';
    default:
      return viewer === 'CLIENT' ? 'You' : message.senderName || message.username || 'User';
  }
}

export default function MessageBubble({ message, viewer }: Props) {
  const own = viewer === 'CLIENT' ? message.source === 'USER' : message.source === 'ADMIN';
  const bot = message.source === 'BOT_RULE' || message.source === 'BOT_AI';
  let background = 'secondary.light';
  if (own) {
    background = 'primary.main';
  } else if (bot) {
    background = 'grey.200';
  }

  return (
    <Box sx={{ display: 'flex', justifyContent: own ? 'flex-end' : 'flex-start' }}>
      <Box
        sx={{
          maxWidth: '84%',
          px: 1.5,
          py: 1,
          borderRadius: 2,
          bgcolor: background,
          color: own ? 'primary.contrastText' : 'text.primary',
        }}
      >
        <Typography variant="caption" sx={{ display: 'block', opacity: 0.75 }}>
          {labelOf(message, viewer)} · {formatTime(message.sentAt)}
        </Typography>
        <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>
          {message.text}
        </Typography>
      </Box>
    </Box>
  );
}
