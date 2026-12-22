import { useCallback, useEffect, useState } from 'react';
import { Alert, Box, Button, Chip, Stack, Typography } from '@mui/material';
import type { AuthSession, User } from '../../api';
import { ApiError, request } from '../../api';
import UserDialog from '../UserDialog';
import type { UserForm } from '../UserDialog';
import ConfirmDialog from './ConfirmDialog';
import { Empty, Panel, Row } from './primitives';
import { line } from '../../theme';

interface Props {
  session: AuthSession;
  onUnauthorized: () => void;
}

export default function UsersTab({ session, onUnauthorized }: Props) {
  const [users, setUsers] = useState<User[]>([]);
  const [editing, setEditing] = useState<User | 'new' | null>(null);
  const [removing, setRemoving] = useState<User | null>(null);
  const [error, setError] = useState('');
  const [dialogError, setDialogError] = useState('');

  const fail = useCallback((failure: unknown, fallback: string) => {
    if (failure instanceof ApiError && failure.status === 401) {
      onUnauthorized();
      return fallback;
    }
    return failure instanceof Error ? failure.message : fallback;
  }, [onUnauthorized]);

  const load = useCallback(async () => {
    try {
      setUsers(await request<User[]>('/users', session));
    } catch (failure) {
      setError(fail(failure, 'Could not load the users'));
    }
  }, [session, fail]);

  useEffect(() => {
    void load();
  }, [load]);

  async function save(form: UserForm) {
    setDialogError('');
    const creating = editing === 'new';
    const body = creating
      ? { username: form.username, password: form.password, email: form.email, role: form.role }
      : { username: form.username, password: form.password || undefined, email: form.email, role: form.role };
    try {
      await request(creating ? '/users' : `/users/${(editing as User).id}`, session, {
        method: creating ? 'POST' : 'PUT',
        body: JSON.stringify(body),
      });
      setEditing(null);
      await load();
    } catch (failure) {
      setDialogError(fail(failure, 'Could not save the user'));
    }
  }

  async function remove(user: User) {
    setRemoving(null);
    try {
      await request(`/users/${user.id}`, session, { method: 'DELETE' });
      await load();
    } catch (failure) {
      setError(fail(failure, 'Could not delete the user'));
    }
  }

  return (
    <Stack spacing={2}>
      {error && <Alert severity="error" onClose={() => setError('')}>{error}</Alert>}
      <Box>
        <Button variant="outlined" color="inherit" onClick={() => { setDialogError(''); setEditing('new'); }}>New user</Button>
      </Box>
      <Panel sx={{ overflow: 'hidden' }}>
        {users.map((user) => (
          <Row key={user.id} color={line}>
            <Box sx={{ flex: 1, minWidth: 0 }}>
              <Typography fontWeight={700}>{user.username}</Typography>
              <Typography variant="body2" color="text.secondary">{user.email}</Typography>
            </Box>
            <Chip size="small" variant="outlined" label={user.role} />
            <Stack direction="row" spacing={1}>
              <Button size="small" variant="outlined" color="inherit" onClick={() => { setDialogError(''); setEditing(user); }}>Edit</Button>
              {user.id !== session.userId && (
                <Button size="small" variant="outlined" color="error" onClick={() => setRemoving(user)}>Delete</Button>
              )}
            </Stack>
          </Row>
        ))}
        {users.length === 0 && <Empty text="No users." />}
      </Panel>
      {editing && (
        <UserDialog
          user={editing === 'new' ? null : editing}
          error={dialogError}
          onClose={() => setEditing(null)}
          onSave={save}
        />
      )}
      <ConfirmDialog
        open={removing !== null}
        title="Delete this user?"
        text={`${removing?.username ?? ''} will no longer be able to sign in.`}
        confirmLabel="Delete user"
        onConfirm={() => removing && remove(removing)}
        onClose={() => setRemoving(null)}
      />
    </Stack>
  );
}
