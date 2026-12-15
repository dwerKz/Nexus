import { useState } from 'react';
import type { FormEvent } from 'react';
import { Alert, Box, Button, Card, CardContent, Stack, TextField, Typography } from '@mui/material';
import type { AuthSession } from '../api';
import { login, register } from '../api';

interface Props {
  onLogin: (session: AuthSession) => void;
}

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
      setError(err instanceof Error ? err.message : 'Authentication failed');
    } finally {
      setBusy(false);
    }
  }

  function switchMode() {
    setMode(mode === 'login' ? 'register' : 'login');
    setError('');
  }

  return (
    <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center', p: 2 }}>
      <Card sx={{ width: '100%', maxWidth: 430 }}>
        <CardContent sx={{ p: 4 }}>
          <Typography variant="overline" color="primary">
            Energy Management System
          </Typography>
          <Typography variant="h4" fontWeight={700} mb={1}>
            {mode === 'login' ? 'Sign in' : 'Create account'}
          </Typography>
          <Typography color="text.secondary" mb={3}>
            {mode === 'login'
              ? 'Log in to see your devices.'
              : 'New accounts get the CLIENT role.'}
          </Typography>

          <Box component="form" onSubmit={submit}>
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
                inputProps={{ minLength: 8 }}
              />
              {error && <Alert severity="error">{error}</Alert>}
              <Button type="submit" variant="contained" size="large" disabled={busy}>
                {mode === 'login' ? 'Sign in' : 'Register'}
              </Button>
              <Button onClick={switchMode}>
                {mode === 'login' ? "Don't have an account? Register" : 'Already have an account? Sign in'}
              </Button>
            </Stack>
          </Box>
        </CardContent>
      </Card>
    </Box>
  );
}
