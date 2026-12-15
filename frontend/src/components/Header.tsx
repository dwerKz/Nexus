import { AppBar, Box, Chip, IconButton, Toolbar, Typography } from '@mui/material';
import LogoutIcon from '@mui/icons-material/Logout';
import type { AuthSession } from '../api';

interface Props {
  session: AuthSession;
  onLogout: () => void;
}

export default function Header({ session, onLogout }: Props) {
  return (
    <AppBar position="static" color="inherit" elevation={0}>
      <Toolbar>
        <Box sx={{ flexGrow: 1 }}>
          <Typography fontWeight={800} color="primary">
            Energy Management
          </Typography>
        </Box>
        <Chip label={session.role} color={session.role === 'ADMIN' ? 'primary' : 'success'} sx={{ mr: 2 }} />
        <Typography sx={{ mr: 2 }}>{session.username}</Typography>
        <IconButton onClick={onLogout} aria-label="logout">
          <LogoutIcon />
        </IconButton>
      </Toolbar>
    </AppBar>
  );
}
