import { Box, Button } from '@mui/material';

export default function LoadMore({ visible, onClick }: { visible: boolean; onClick: () => void }) {
  if (!visible) {
    return null;
  }
  return (
    <Box sx={{ p: 2, textAlign: 'center' }}>
      <Button variant="outlined" color="inherit" onClick={onClick}>Load more</Button>
    </Box>
  );
}
