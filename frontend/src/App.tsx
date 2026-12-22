import { useCallback, useEffect, useState } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { Box, CircularProgress } from '@mui/material';
import type { AuthSession } from './api';
import { endSession, onSessionRefresh, renewSession, restoreSession, trackSession } from './api';
import AdminPage from './pages/AdminPage';
import ClientPage from './pages/ClientPage';
import LoginPage from './pages/LoginPage';

function homeFor(session: AuthSession | null): string {
  if (!session) return '/login';
  return session.role === 'CLIENT' ? '/app' : '/admin';
}

function App() {
  const [session, setSession] = useState<AuthSession | null>(null);
  const [restoring, setRestoring] = useState(true);

  const saveSession = useCallback((value: AuthSession | null) => {
    trackSession(value);
    setSession(value);
  }, []);

  useEffect(() => {
    let cancelled = false;
    restoreSession().then((restored) => {
      if (!cancelled) {
        saveSession(restored);
        setRestoring(false);
      }
    });
    return () => {
      cancelled = true;
    };
  }, [saveSession]);

  const logout = useCallback(() => {
    void endSession();
    saveSession(null);
  }, [saveSession]);

  useEffect(() => onSessionRefresh(saveSession), [saveSession]);

  useEffect(() => {
    if (!session) {
      return;
    }
    const delay = Math.max(30, session.expiresIn * 0.8) * 1000;
    const timer = window.setTimeout(() => {
      renewSession(session).catch(() => undefined);
    }, delay);
    return () => window.clearTimeout(timer);
  }, [session]);

  if (restoring) {
    return (
      <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center' }}>
        <CircularProgress aria-label="Loading" />
      </Box>
    );
  }

  const staff = session?.role === 'ADMIN' || session?.role === 'ANALYST';

  return (
    <Routes>
      <Route
        path="/login"
        element={session ? <Navigate to={homeFor(session)} replace /> : <LoginPage onLogin={saveSession} />}
      />
      <Route
        path="/admin"
        element={staff && session ? <AdminPage session={session} onLogout={logout} /> : <Navigate to={homeFor(session)} replace />}
      />
      <Route
        path="/app"
        element={session?.role === 'CLIENT' ? <ClientPage session={session} onLogout={logout} /> : <Navigate to={homeFor(session)} replace />}
      />
      <Route path="*" element={<Navigate to={homeFor(session)} replace />} />
    </Routes>
  );
}

export default App;
