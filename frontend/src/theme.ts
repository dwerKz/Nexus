import { createTheme } from '@mui/material';

export const ink = '#0B0C10';
export const line = '#262B36';
export const mono = '"JetBrains Mono", ui-monospace, SFMono-Regular, Menlo, monospace';
export const hues = {
  cyan: '#22D3EE',
  purple: '#A855F7',
  orange: '#F97316',
  green: '#22C55E',
  indigo: '#818CF8',
  amber: '#EAB308',
  red: '#EF4444',
};

const severities: Record<string, string> = {
  CRITICAL: hues.red,
  HIGH: hues.orange,
  MEDIUM: hues.amber,
  LOW: hues.cyan,
  INFO: hues.cyan,
};

export function severityColor(value: string | null | undefined): string {
  return severities[(value || '').toUpperCase()] ?? '#6B7280';
}

export function label(value: string | null | undefined): string {
  const text = (value || '').replace(/_/g, ' ').toLowerCase();
  return text.charAt(0).toUpperCase() + text.slice(1);
}

export default createTheme({
  palette: {
    mode: 'dark',
    primary: { main: hues.cyan, contrastText: '#04141A' },
    secondary: { main: hues.purple, light: '#2A2142' },
    error: { main: hues.red },
    warning: { main: hues.amber },
    success: { main: hues.green },
    background: { default: '#0A0B0F', paper: '#0D0F14' },
    text: { primary: '#E8EAF0', secondary: '#8A90A0' },
    divider: line,
    grey: { 200: '#1A1D26' },
  },
  shape: { borderRadius: 8 },
  typography: {
    fontFamily: 'Inter, system-ui, -apple-system, "Segoe UI", sans-serif',
    h4: { fontWeight: 700, letterSpacing: '-0.02em', lineHeight: 1.2 },
    h5: { fontWeight: 700 },
    h6: { fontWeight: 600, fontSize: '0.95rem' },
    button: { textTransform: 'none', fontWeight: 600 },
  },
  components: {
    MuiCssBaseline: {
      styleOverrides: {
        body: { fontVariantNumeric: 'tabular-nums' },
        ':focus-visible': { outline: `2px solid ${hues.cyan}`, outlineOffset: 2 },
        '@keyframes trace': { from: { strokeDashoffset: 1 }, to: { strokeDashoffset: 0 } },
        '@media (prefers-reduced-motion: reduce)': { '*': { animation: 'none !important', transition: 'none !important' } },
      },
    },
    MuiPaper: {
      defaultProps: { elevation: 0 },
      styleOverrides: { root: { border: `1px dashed ${line}`, borderRadius: 10, backgroundImage: 'none' } },
    },
    MuiButton: { defaultProps: { disableElevation: true }, styleOverrides: { root: { borderRadius: 8 } } },
    MuiChip: { styleOverrides: { root: { borderRadius: 6, fontWeight: 600, height: 24 } } },
    MuiOutlinedInput: { styleOverrides: { root: { borderRadius: 8, backgroundColor: '#0A0B0F' } } },
    MuiDialog: { styleOverrides: { paper: { borderRadius: 12, border: `1px dashed ${line}`, backgroundImage: 'none' } } },
  },
});
