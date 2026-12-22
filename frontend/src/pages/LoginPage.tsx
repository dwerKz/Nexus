import { useState } from 'react';
import type { FormEvent } from 'react';
import { Alert, Box, Button, Stack, TextField, Typography } from '@mui/material';
import type { AuthSession } from '../api';
import { login, register } from '../api';
import { ink } from '../theme';

interface Props {
  onLogin: (session: AuthSession) => void;
}

const beat = 'M0 60 H120 L140 60 L152 18 L168 100 L182 60 H260 L274 60 L284 38 L296 74 L306 60 H420 L436 60 L448 8 L466 112 L482 60 H640';

export default function LoginPage({ onLogin }: Props) {
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [email, setEmail] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const session = mode === 'login'
        ? await login(username, password)
        : await register(username, password, email);
      onLogin(session);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Sign in failed. Check your details and try again.');
    } finally {
      setBusy(false);
    }
  }

  function switchMode() {
    setMode(mode === 'login' ? 'register' : 'login');
    setError('');
  }

  return (
    <Box sx={{ minHeight: '100vh', display: 'grid', gridTemplateColumns: { xs: '1fr', md: '1.1fr 1fr' } }}>
      <Box sx={{ bgcolor: ink, color: '#fff', borderRight: { md: '1px dashed #262B36' }, p: { xs: 3, md: 7 }, display: 'flex', flexDirection: 'column', justifyContent: 'space-between', gap: 4 }}>
        <Typography sx={{ fontWeight: 800, fontSize: { xs: '2.2rem', md: '4.5rem' }, letterSpacing: '0.03em', lineHeight: 1 }}>NEXUS</Typography>
        <Box>
          <Box component="svg" viewBox="0 0 640 120" aria-hidden sx={{ width: '100%', maxWidth: 640, display: { xs: 'none', md: 'block' }, mb: 3 }}>
            <path d={beat} pathLength={1} fill="none" stroke="#22D3EE" strokeWidth={2.5} strokeLinejoin="round"
              style={{ strokeDasharray: 1, animation: 'trace 2.4s ease-out both' }} />
          </Box>
          <Typography sx={{ fontSize: { xs: 16, md: 20 }, maxWidth: 440, color: '#9AA1B2', lineHeight: 1.5 }}>
            See which hosts are down, which alerts are firing and which incidents need an owner.
          </Typography>
        </Box>
      </Box>

      <Box sx={{ display: 'grid', placeItems: 'center', p: { xs: 3, md: 6 } }}>
        <Box component="form" onSubmit={submit} sx={{ width: '100%', maxWidth: 380 }}>
          <Typography variant="h4" mb={1}>{mode === 'login' ? 'Sign in' : 'Create account'}</Typography>
          <Typography color="text.secondary" mb={3}>
            {mode === 'login'
              ? 'Use your NEXUS account to open the console.'
              : 'New accounts are created with the client role.'}
          </Typography>
          <Stack spacing={2}>
            <TextField label="Username" value={username} onChange={(e) => setUsername(e.target.value)} required autoFocus />
            {mode === 'register' && (
              <TextField label="Email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
            )}
            <TextField
              label="Password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
              helperText={mode === 'register' ? 'At least 8 characters' : undefined}
              slotProps={{ htmlInput: { minLength: 8 } }}
            />
            {error && <Alert severity="error">{error}</Alert>}
            <Button type="submit" variant="contained" size="large" disabled={busy}>
              {mode === 'login' ? 'Sign in' : 'Create account'}
            </Button>
            <Button onClick={switchMode}>
              {mode === 'login' ? 'Need an account? Create one' : 'Have an account? Sign in'}
            </Button>
          </Stack>
        </Box>
      </Box>
    </Box>
  );
}
