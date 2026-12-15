import { useState } from 'react';
import type { FormEvent } from 'react';
import { Alert, Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Stack, TextField } from '@mui/material';
import type { Device, User } from '../api';

export interface DeviceForm {
  name: string;
  maxConsumption: string;
  description: string;
  userId: string;
}

interface Props {
  device: Device | null;
  users: User[];
  error: string;
  onClose: () => void;
  onSave: (form: DeviceForm) => void;
}

export default function DeviceDialog({ device, users, error, onClose, onSave }: Props) {
  const [form, setForm] = useState<DeviceForm>({
    name: device?.name ?? '',
    maxConsumption: device ? String(device.maxConsumption) : '',
    description: device?.description ?? '',
    userId: device?.userId ?? '',
  });

  function submit(e: FormEvent) {
    e.preventDefault();
    onSave(form);
  }

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="sm">
      <Box component="form" onSubmit={submit}>
        <DialogTitle>{device ? 'Edit device' : 'Create device'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {error && <Alert severity="error">{error}</Alert>}
            <TextField
              label="Name"
              required
              value={form.name}
              onChange={(e) => setForm({ ...form, name: e.target.value })}
            />
            <TextField
              label="Maximum consumption (kW)"
              type="number"
              required
              inputProps={{ min: 0.001, step: 0.001 }}
              value={form.maxConsumption}
              onChange={(e) => setForm({ ...form, maxConsumption: e.target.value })}
            />
            <TextField
              label="Description"
              multiline
              minRows={2}
              value={form.description}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
            />
            <TextField
              select
              label="Assign to user"
              value={form.userId}
              onChange={(e) => setForm({ ...form, userId: e.target.value })}
            >
              <MenuItem value="">Unassigned</MenuItem>
              {users.map((u) => (
                <MenuItem key={u.id} value={u.id}>{u.username}</MenuItem>
              ))}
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
