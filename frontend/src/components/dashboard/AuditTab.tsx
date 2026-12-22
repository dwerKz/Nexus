import { Box, Chip, Typography } from '@mui/material';
import type { AuditEntry } from '../../api';
import { label, line } from '../../theme';
import LoadMore from './LoadMore';
import { Empty, Panel, Row } from './primitives';

interface Props {
  entries: AuditEntry[];
  hasMore: boolean;
  onLoadMore: () => void;
}

export default function AuditTab({ entries, hasMore, onLoadMore }: Props) {
  return (
    <Panel sx={{ overflow: 'hidden' }}>
      {entries.map((entry) => (
        <Row key={entry.id} color={line}>
          <Box sx={{ flex: 1, minWidth: 0 }}>
            <Typography fontWeight={700}>{label(entry.action)}</Typography>
            <Typography variant="body2" color="text.secondary" sx={{ overflowWrap: 'anywhere' }}>
              {entry.details || entry.targetId || 'No details'}
            </Typography>
            <Typography variant="caption" color="text.secondary">
              by {entry.actor} at {new Date(entry.createdAt).toLocaleString()}
            </Typography>
          </Box>
          {entry.targetType && <Chip size="small" variant="outlined" label={label(entry.targetType)} />}
        </Row>
      ))}
      {entries.length === 0 && <Empty text="Nothing has been changed yet." />}
      <LoadMore visible={hasMore} onClick={onLoadMore} />
    </Panel>
  );
}
