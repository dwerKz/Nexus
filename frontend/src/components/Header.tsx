import type { ReactNode } from 'react';
import { Box, ButtonBase, IconButton, Typography } from '@mui/material';
import LogoutIcon from '@mui/icons-material/Logout';
import type { AuthSession } from '../api';
import { hues, ink, line, mono } from '../theme';

export interface RailItem {
  label: string;
  icon: ReactNode;
  color: string;
  section: string;
  count?: number;
}

interface Props {
  session: AuthSession;
  items: RailItem[];
  active: number;
  health: number;
  onSelect: (index: number) => void;
  onLogout: () => void;
}

export default function Header({ session, items, active, health, onSelect, onLogout }: Props) {
  const sections = Array.from(new Set(items.map((item) => item.section)));
  return (
    <Box
      component="aside"
      sx={{
        bgcolor: ink,
        borderRight: { md: `1px dashed ${line}` },
        borderBottom: { xs: `1px dashed ${line}`, md: 0 },
        display: 'flex',
        flexDirection: { xs: 'row', md: 'column' },
        alignItems: { xs: 'center', md: 'stretch' },
        gap: { xs: 1, md: 0 },
        width: { md: 236 },
        flexShrink: 0,
        position: { md: 'sticky' },
        top: 0,
        height: { md: '100vh' },
        px: 2,
        py: { xs: 1, md: 2.5 },
        overflow: { xs: 'auto hidden', md: 'hidden auto' },
      }}
    >
      <Typography sx={{ fontFamily: mono, fontWeight: 700, fontSize: { xs: '1.1rem', md: '1.35rem' }, letterSpacing: '0.06em', px: { md: 1 }, mr: { xs: 1, md: 0 }, mb: { md: 3 } }}>
        NEXUS
      </Typography>

      <Box component="nav" sx={{ display: 'flex', flexDirection: { xs: 'row', md: 'column' }, gap: { xs: 0.5, md: 0 }, flex: 1 }}>
        {sections.map((section) => (
          <Box key={section} sx={{ display: 'flex', flexDirection: { xs: 'row', md: 'column' }, gap: 0.25, mb: { md: 2.5 } }}>
            <Typography sx={{ display: { xs: 'none', md: 'block' }, px: 1.5, mb: 0.75, fontSize: 11, fontWeight: 600, letterSpacing: '0.08em', textTransform: 'uppercase', color: '#5B6275' }}>
              {section}
            </Typography>
            {items.map((item, index) => item.section !== section ? null : (
              <ButtonBase
                key={item.label}
                onClick={() => onSelect(index)}
                aria-current={index === active ? 'page' : undefined}
                sx={{
                  justifyContent: 'flex-start',
                  gap: 1.5,
                  px: 1.5,
                  py: 1,
                  borderRadius: '8px',
                  whiteSpace: 'nowrap',
                  fontFamily: 'inherit',
                  fontSize: 14,
                  fontWeight: 500,
                  color: index === active ? '#fff' : '#A3A9B8',
                  bgcolor: index === active ? 'rgba(129,140,248,0.12)' : 'transparent',
                  '&:hover': { bgcolor: 'rgba(255,255,255,0.05)' },
                  '& svg': { fontSize: 18, color: item.color },
                }}
              >
                {item.icon}
                <Box component="span" sx={{ flex: 1, textAlign: 'left' }}>{item.label}</Box>
                {item.count !== undefined && <Box component="span" sx={{ fontFamily: mono, fontSize: 12, color: '#6B7285' }}>{item.count}</Box>}
              </ButtonBase>
            ))}
          </Box>
        ))}
      </Box>

      <Box sx={{ display: { xs: 'none', md: 'block' }, border: `1px dashed ${hues.green}66`, borderRadius: '10px', p: 1.5, mb: 2 }}>
        <Typography sx={{ fontSize: 11, fontWeight: 600, letterSpacing: '0.06em', textTransform: 'uppercase', color: hues.green }}>
          Fleet health
        </Typography>
        <Typography sx={{ fontFamily: mono, fontWeight: 700, fontSize: 24, mt: 0.5 }}>{health.toFixed(0)}%</Typography>
        <Typography sx={{ fontSize: 12, color: '#6B7285' }}>of hosts online right now</Typography>
      </Box>

      <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, ml: { xs: 'auto', md: 0 } }}>
        <Box sx={{ flex: 1, minWidth: 0, px: { md: 1 }, display: { xs: 'none', md: 'block' } }}>
          <Typography noWrap sx={{ fontWeight: 600, fontSize: 14 }}>{session.username}</Typography>
          <Typography sx={{ fontSize: 12, color: '#6B7285' }}>{session.role === 'ADMIN' ? 'Administrator' : session.role === 'ANALYST' ? 'Analyst' : 'Client'}</Typography>
        </Box>
        <IconButton onClick={onLogout} aria-label="Sign out" sx={{ color: '#A3A9B8' }}>
          <LogoutIcon fontSize="small" />
        </IconButton>
      </Box>
    </Box>
  );
}
