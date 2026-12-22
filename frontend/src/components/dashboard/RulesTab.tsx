import { useState } from 'react';
import { Box, Button, Chip, Stack, Switch, Typography } from '@mui/material';
import type { DetectionRule, MonitoredHost } from '../../api';
import type { RuleRequest } from '../../hooks/useNexusData';
import { describeParameters } from '../../rules';
import { label, line, severityColor } from '../../theme';
import ConfirmDialog from './ConfirmDialog';
import RuleDialog from './RuleDialog';
import { Empty, Panel, Row } from './primitives';

interface Props {
  rules: DetectionRule[];
  hosts: MonitoredHost[];
  readOnly: boolean;
  onToggle: (rule: DetectionRule) => void;
  onSave: (request: RuleRequest) => Promise<boolean>;
  onDelete: (id: string) => Promise<boolean>;
}

export default function RulesTab({ rules, hosts, readOnly, onToggle, onSave, onDelete }: Props) {
  const [editing, setEditing] = useState<DetectionRule | 'new' | null>(null);
  const [removing, setRemoving] = useState<DetectionRule | null>(null);
  const names = new Map(hosts.map((host) => [host.id, host.name]));

  async function remove(rule: DetectionRule) {
    setRemoving(null);
    await onDelete(rule.id);
  }

  return (
    <>
      {!readOnly && (
        <Box sx={{ mb: 2 }}>
          <Button variant="outlined" color="inherit" onClick={() => setEditing('new')}>New rule</Button>
        </Box>
      )}
      <Panel sx={{ overflow: 'hidden' }}>
        {rules.map((rule) => (
          <Row key={rule.id} color={rule.enabled ? severityColor(rule.severity) : line}>
            <Box sx={{ flex: 1, minWidth: 0 }}>
              <Typography fontWeight={700}>{rule.name}</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ overflowWrap: 'anywhere' }}>
                {label(rule.category)}: {describeParameters(rule)}
              </Typography>
              <Typography variant="caption" color="text.secondary">
                {rule.hostId ? `Only ${names.get(rule.hostId) ?? rule.hostId}` : 'All hosts'}
              </Typography>
            </Box>
            <Chip size="small" variant="outlined" label={label(rule.severity)} />
            <Stack direction="row" alignItems="center">
              <Switch
                checked={rule.enabled}
                disabled={readOnly}
                onChange={() => onToggle(rule)}
                slotProps={{ input: { 'aria-label': `${rule.enabled ? 'Disable' : 'Enable'} ${rule.name}` } }}
              />
              <Typography variant="body2" sx={{ width: 40 }}>{rule.enabled ? 'On' : 'Off'}</Typography>
            </Stack>
            {!readOnly && (
              <Stack direction="row" spacing={1}>
                <Button size="small" variant="outlined" color="inherit" onClick={() => setEditing(rule)}>Edit</Button>
                <Button size="small" variant="outlined" color="error" onClick={() => setRemoving(rule)}>Delete</Button>
              </Stack>
            )}
          </Row>
        ))}
        {rules.length === 0 && <Empty text="No detection rules. Without an enabled rule, threshold alerts are not raised." />}
      </Panel>
      {editing && (
        <RuleDialog
          key={editing === 'new' ? 'new' : editing.id}
          rule={editing === 'new' ? null : editing}
          hosts={hosts}
          onClose={() => setEditing(null)}
          onSave={onSave}
        />
      )}
      <ConfirmDialog
        open={removing !== null}
        title="Delete this rule?"
        text={`${removing?.name ?? ''} will stop detecting anything.`}
        confirmLabel="Delete rule"
        onConfirm={() => removing && remove(removing)}
        onClose={() => setRemoving(null)}
      />
    </>
  );
}
