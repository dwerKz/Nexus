import { useState } from 'react';
import type { FormEvent } from 'react';
import { Alert, Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Stack, TextField } from '@mui/material';
import type { Role, User } from '../api';

export interface UserForm {
  username: string;
  password: string;
  email: string;
  role: Role;
}

interface Props {
  user: User | null;
  error: string;
  onClose: () => void;
  onSave: (form: UserForm) => void;
}

export default function UserDialog({ user, error, onClose, onSave }: Props) {
  const [form, setForm] = useState<UserForm>({
    username: user?.username ?? '',
    password: '',
    email: user?.email ?? '',
    role: user?.role ?? 'CLIENT',
  });

  function submit(e: FormEvent) {
    e.preventDefault();
    onSave(form);
  }

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="sm">
      <Box component="form" onSubmit={submit}>
        <DialogTitle>{user ? 'Edit user' : 'Create user'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {error && <Alert severity="error">{error}</Alert>}
            <TextField
              label="Username"
              required
              inputProps={{ minLength: 3 }}
              value={form.username}
              onChange={(e) => setForm({ ...form, username: e.target.value })}
            />
            <TextField
              label="Email"
              type="email"
              required
              value={form.email}
              onChange={(e) => setForm({ ...form, email: e.target.value })}
            />
            <TextField
              label={user ? 'New password (optional)' : 'Password'}
              type="password"
              required={!user}
              inputProps={{ minLength: 8 }}
              value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })}
            />
            <TextField
              select
              label="Role"
              value={form.role}
              onChange={(e) => setForm({ ...form, role: e.target.value as Role })}
            >
              <MenuItem value="CLIENT">CLIENT</MenuItem>
              <MenuItem value="ANALYST">ANALYST</MenuItem>
              <MenuItem value="ADMIN">ADMIN</MenuItem>
            </TextField>
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose}>Cancel</Button>
          <Button type="submit" variant="contained">Save</Button>
        </DialogActions>
      </Box>
    </Dialog>
  );
}
