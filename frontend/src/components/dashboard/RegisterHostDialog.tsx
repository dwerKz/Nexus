import { useState } from 'react';
import { Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, TextField } from '@mui/material';
import type { HostForm } from '../../hooks/useNexusData';
import { emptyHostForm } from '../../hooks/useNexusData';
import { label } from '../../theme';

interface Props {
  open: boolean;
  onClose: () => void;
  onSubmit: (form: HostForm) => Promise<boolean>;
}

export default function RegisterHostDialog({ open, onClose, onSubmit }: Props) {
  const [form, setForm] = useState<HostForm>(emptyHostForm);

  async function submit() {
    if (await onSubmit(form)) {
      setForm(emptyHostForm);
      onClose();
    }
  }

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>Register host</DialogTitle>
      <DialogContent sx={{ display: 'grid', gap: 2, pt: 2 }}>
        <TextField label="Display name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} sx={{ mt: 1 }} />
        <TextField label="Hostname" value={form.hostname} onChange={(e) => setForm({ ...form, hostname: e.target.value })} />
        <TextField label="IP address" value={form.ipAddress} onChange={(e) => setForm({ ...form, ipAddress: e.target.value })} />
        <TextField select label="Environment" value={form.environment} onChange={(e) => setForm({ ...form, environment: e.target.value })}>
          {['production', 'staging', 'development'].map((value) => <MenuItem key={value} value={value}>{label(value)}</MenuItem>)}
        </TextField>
      </DialogContent>
      <DialogActions sx={{ p: 2 }}>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={submit} disabled={!form.name}>Register host</Button>
      </DialogActions>
    </Dialog>
  );
}
