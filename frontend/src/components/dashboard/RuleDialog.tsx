import { useState } from 'react';
import { Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle, FormControlLabel, MenuItem, Switch, TextField } from '@mui/material';
import type { DetectionRule, MonitoredHost } from '../../api';
import type { RuleRequest } from '../../hooks/useNexusData';
import { PARAMETER_FIELDS, buildParametersJson, parseParameters, validateParameters } from '../../rules';
import { label } from '../../theme';

interface Props {
  rule: DetectionRule | null;
  hosts: MonitoredHost[];
  onClose: () => void;
  onSave: (request: RuleRequest) => Promise<boolean>;
}

const SEVERITIES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

export default function RuleDialog({ rule, hosts, onClose, onSave }: Props) {
  const [name, setName] = useState(rule?.name ?? '');
  const [category, setCategory] = useState<DetectionRule['category']>(rule?.category ?? 'INFRASTRUCTURE');
  const [severity, setSeverity] = useState(rule?.severity ?? 'MEDIUM');
  const [hostId, setHostId] = useState(rule?.hostId ?? 'all');
  const [enabled, setEnabled] = useState(rule?.enabled ?? true);
  const [values, setValues] = useState<Record<string, string>>(parseParameters(category, rule?.parametersJson ?? null));
  const [error, setError] = useState('');

  function changeCategory(next: DetectionRule['category']) {
    setCategory(next);
    setValues(parseParameters(next, null));
  }

  async function submit() {
    const invalid = validateParameters(category, values);
    if (invalid) {
      setError(invalid);
      return;
    }
    const saved = await onSave({
      id: rule?.id,
      name: name.trim(),
      category,
      enabled,
      parametersJson: buildParametersJson(category, values),
      severity,
      hostId: hostId === 'all' ? null : hostId,
    });
    if (saved) {
      onClose();
    }
  }

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>{rule ? 'Edit rule' : 'New rule'}</DialogTitle>
      <DialogContent sx={{ display: 'grid', gap: 2, pt: 2 }}>
        {error && <Alert severity="error">{error}</Alert>}
        <TextField label="Name" value={name} onChange={(e) => setName(e.target.value)} sx={{ mt: 1 }} />
        <TextField select label="Category" value={category} disabled={rule !== null}
          onChange={(e) => changeCategory(e.target.value as DetectionRule['category'])}>
          <MenuItem value="INFRASTRUCTURE">Infrastructure</MenuItem>
          <MenuItem value="SECURITY">Security</MenuItem>
        </TextField>
        <TextField select label="Applies to" value={hostId} onChange={(e) => setHostId(e.target.value)}>
          <MenuItem value="all">All hosts</MenuItem>
          {hosts.map((host) => <MenuItem key={host.id} value={host.id}>{host.name}</MenuItem>)}
        </TextField>
        <TextField select label="Severity" value={severity} onChange={(e) => setSeverity(e.target.value)}>
          {SEVERITIES.map((value) => <MenuItem key={value} value={value}>{label(value)}</MenuItem>)}
        </TextField>
        {PARAMETER_FIELDS[category].map((field) => (
          <TextField
            key={field.key}
            label={field.label}
            type="number"
            value={values[field.key] ?? ''}
            onChange={(e) => setValues({ ...values, [field.key]: e.target.value })}
          />
        ))}
        <FormControlLabel control={<Switch checked={enabled} onChange={(e) => setEnabled(e.target.checked)} />} label="Rule enabled" />
      </DialogContent>
      <DialogActions sx={{ p: 2 }}>
        <Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" onClick={submit} disabled={!name.trim()}>Save rule</Button>
      </DialogActions>
    </Dialog>
  );
}
