import { Alert, Button } from '@mui/material';

interface Props {
  count: number;
  readOnly: boolean;
  onReplay: () => void;
}

export default function DeadLetterBanner({ count, readOnly, onReplay }: Props) {
  if (count <= 0) {
    return null;
  }
  return (
    <Alert
      severity="warning"
      sx={{ mb: 2 }}
      action={readOnly ? undefined : <Button color="inherit" size="small" onClick={onReplay}>Replay</Button>}
    >
      {count} {count === 1 ? 'message' : 'messages'} could not be processed and {count === 1 ? 'is' : 'are'} waiting in the dead-letter queue.
    </Alert>
  );
}
