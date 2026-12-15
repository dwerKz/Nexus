import { useEffect, useState } from 'react';
import { Alert, Badge, Box, Button, Chip, Container, IconButton, MenuItem, Paper, Stack, Tab, Tabs, TextField, Typography } from '@mui/material';
import DeleteOutlineIcon from '@mui/icons-material/DeleteOutline';
import EditOutlinedIcon from '@mui/icons-material/EditOutlined';
import type { AuthSession, Device, User } from '../api';
import { ApiError, request } from '../api';
import AdminChatPanel from '../components/AdminChatPanel';
import DeviceCard from '../components/DeviceCard';
import DeviceDialog from '../components/DeviceDialog';
import type { DeviceForm } from '../components/DeviceDialog';
import Header from '../components/Header';
import UserDialog from '../components/UserDialog';
import type { UserForm } from '../components/UserDialog';

interface Props {
  session: AuthSession;
  onLogout: () => void;
}

export default function AdminPage({ session, onLogout }: Props) {
  const [users, setUsers] = useState<User[]>([]);
  const [devices, setDevices] = useState<Device[]>([]);
  const [tab, setTab] = useState(0);
  const [supportUnread, setSupportUnread] = useState(0);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [userDialogOpen, setUserDialogOpen] = useState(false);
  const [editingUser, setEditingUser] = useState<User | null>(null);
  const [deviceDialogOpen, setDeviceDialogOpen] = useState(false);
  const [editingDevice, setEditingDevice] = useState<Device | null>(null);

  function handleError(e: unknown) {
    if (e instanceof ApiError && e.status === 401) {
      onLogout();
      return;
    }
    setError(e instanceof Error ? e.message : 'Something went wrong');
  }

  async function load() {
    try {
      const [u, d] = await Promise.all([
        request<User[]>('/users', session),
        request<Device[]>('/devices', session),
      ]);
      if (!Array.isArray(u) || !Array.isArray(d)) {
        throw new Error('Unexpected response from the server (is /api/users and /api/devices routed?)');
      }
      setUsers(u);
      setDevices(d);
      setUsers(u);
      setDevices(d);
    } catch (e) {
      handleError(e);
    }
  }

  useEffect(() => {
    load();
  }, []);

  async function run(action: () => Promise<unknown>, message: string): Promise<boolean> {
    setError('');
    setNotice('');
    try {
      await action();
      setNotice(message);
      await load();
      return true;
    } catch (e) {
      handleError(e);
      return false;
    }
  }

  function openUserDialog(user: User | null) {
    setError('');
    setEditingUser(user);
    setUserDialogOpen(true);
  }

  function openDeviceDialog(device: Device | null) {
    setError('');
    setEditingDevice(device);
    setDeviceDialogOpen(true);
  }

  async function saveUser(form: UserForm) {
    const body = { ...form, password: form.password || null };
    const path = editingUser ? `/users/${editingUser.id}` : '/users';
    const ok = await run(
      () => request(path, session, { method: editingUser ? 'PUT' : 'POST', body: JSON.stringify(body) }),
      editingUser ? 'User updated' : 'User created'
    );
    if (ok) {
      setUserDialogOpen(false);
    }
  }

  async function saveDevice(form: DeviceForm) {
    const body = {
      name: form.name,
      maxConsumption: Number(form.maxConsumption),
      description: form.description,
      userId: form.userId || null,
    };
    const path = editingDevice ? `/devices/${editingDevice.id}` : '/devices';
    const ok = await run(
      () => request(path, session, { method: editingDevice ? 'PUT' : 'POST', body: JSON.stringify(body) }),
      editingDevice ? 'Device updated' : 'Device created'
    );
    if (ok) {
      setDeviceDialogOpen(false);
    }
  }

  function deleteUser(user: User) {
    run(() => request(`/users/${user.id}`, session, { method: 'DELETE' }), 'User deleted');
  }

  function deleteDevice(device: Device) {
    run(() => request(`/devices/${device.id}`, session, { method: 'DELETE' }), 'Device deleted');
  }

  function assign(device: Device, userId: string) {
    const action = userId
      ? () => request(`/devices/${device.id}/assign/${userId}`, session, { method: 'PUT' })
      : () => request(`/devices/${device.id}/assignment`, session, { method: 'DELETE' });
    run(action, 'Device assignment updated');
  }

  return (
    <>
      <Header session={session} onLogout={onLogout} />
      <Container maxWidth="xl" sx={{ py: 4 }}>
        <Stack direction="row" justifyContent="space-between" alignItems="center" mb={3}>
          <Box>
            <Typography variant="h4" fontWeight={800}>Dashboard</Typography>
            <Typography color="text.secondary">Manage user accounts, devices and assignments.</Typography>
          </Box>
          <Button variant="contained" onClick={() => openDeviceDialog(null)}>Add device</Button>
        </Stack>

        {error && <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError('')}>{error}</Alert>}
        {notice && <Alert severity="success" sx={{ mb: 2 }} onClose={() => setNotice('')}>{notice}</Alert>}

        <Tabs value={tab} onChange={(_, value) => setTab(value)} sx={{ mb: 2 }}>
          <Tab label={`Devices (${devices.length})`} />
          <Tab label={`Users (${users.length})`} />
          <Tab
            label={
              <Badge color="error" badgeContent={supportUnread} sx={{ '& .MuiBadge-badge': { right: -14 } }}>
                Support chat
              </Badge>
            }
          />
        </Tabs>

        {tab === 0 && (
          <Paper sx={{ p: 2 }}>
            <Typography variant="h6" mb={2}>All devices</Typography>
            <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(260px, 1fr))', gap: 2 }}>
              {devices.map((d) => (
                <DeviceCard
                  key={d.id}
                  device={d}
                  actions={
                    <Stack direction="row">
                      <IconButton size="small" onClick={() => openDeviceDialog(d)}>
                        <EditOutlinedIcon fontSize="small" />
                      </IconButton>
                      <IconButton size="small" color="error" onClick={() => deleteDevice(d)}>
                        <DeleteOutlineIcon fontSize="small" />
                      </IconButton>
                    </Stack>
                  }
                  footer={
                    <TextField
                      select
                      fullWidth
                      size="small"
                      label="Assigned user"
                      value={d.userId || ''}
                      onChange={(e) => assign(d, e.target.value)}
                      sx={{ mt: 2 }}
                    >
                      <MenuItem value="">Unassigned</MenuItem>
                      {users.map((u) => (
                        <MenuItem key={u.id} value={u.id}>{u.username} ({u.role})</MenuItem>
                      ))}
                    </TextField>
                  }
                />
              ))}
            </Box>
            {devices.length === 0 && (
              <Typography color="text.secondary" py={5} textAlign="center">No devices found.</Typography>
            )}
          </Paper>
        )}

        {tab === 1 && (
          <Paper sx={{ p: 2 }}>
            <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
              <Typography variant="h6">User accounts</Typography>
              <Button variant="contained" onClick={() => openUserDialog(null)}>Add user</Button>
            </Stack>
            {users.map((u) => (
              <Stack
                key={u.id}
                direction={{ xs: 'column', sm: 'row' }}
                alignItems={{ sm: 'center' }}
                spacing={1}
                sx={{ p: 1.5, borderBottom: '1px solid #e5e9ef' }}
              >
                <Box sx={{ flex: 1 }}>
                  <Typography fontWeight={700}>{u.username}</Typography>
                  <Typography variant="body2" color="text.secondary">{u.email}</Typography>
                </Box>
                <Chip label={u.role} size="small" />
                <IconButton onClick={() => openUserDialog(u)}>
                  <EditOutlinedIcon />
                </IconButton>
                <IconButton color="error" onClick={() => deleteUser(u)}>
                  <DeleteOutlineIcon />
                </IconButton>
              </Stack>
            ))}
          </Paper>
        )}

        <Box sx={{ display: tab === 2 ? 'block' : 'none' }}>
          <AdminChatPanel
            session={session}
            active={tab === 2}
            onUnreadChange={setSupportUnread}
            onUnauthorized={onLogout}
          />
        </Box>
      </Container>

      {userDialogOpen && (
        <UserDialog
          key={editingUser?.id ?? 'new'}
          user={editingUser}
          error={error}
          onClose={() => setUserDialogOpen(false)}
          onSave={saveUser}
        />
      )}
      {deviceDialogOpen && (
        <DeviceDialog
          key={editingDevice?.id ?? 'new'}
          device={editingDevice}
          users={users}
          error={error}
          onClose={() => setDeviceDialogOpen(false)}
          onSave={saveDevice}
        />
      )}
    </>
  );
}
