import { useState } from 'react';
import { Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle, TextField, Typography } from '@mui/material';
import { mono } from '../../theme';

interface Props {
  hostName: string;
  apiKey: string;
  onClose: () => void;
}

export default function ApiKeyDialog({ hostName, apiKey, onClose }: Props) {
  const [copied, setCopied] = useState(false);

  async function copy() {
    try {
      await navigator.clipboard.writeText(apiKey);
      setCopied(true);
    } catch {
      setCopied(false);
    }
  }

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="sm">
      <DialogTitle>API key for {hostName}</DialogTitle>
      <DialogContent sx={{ display: 'grid', gap: 2, pt: 2 }}>
        <Alert severity="warning">This key is shown only once. Store it now; creating a new key replaces this one.</Alert>
        <TextField
          label="Host key"
          value={apiKey}
          slotProps={{ input: { readOnly: true, sx: { fontFamily: mono } } }}
          onFocus={(event) => event.target.select()}
        />
        <Typography variant="body2" color="text.secondary">
          Send it in the X-Host-Key header to /api/ingest/telemetry, /api/ingest/security-events,
          /api/ingest/application-events or /api/ingest/batch.
        </Typography>
      </DialogContent>
      <DialogActions sx={{ p: 2 }}>
        <Button onClick={copy}>{copied ? 'Copied' : 'Copy key'}</Button>
        <Button variant="contained" onClick={onClose}>Done</Button>
      </DialogActions>
    </Dialog>
  );
}
