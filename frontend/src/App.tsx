import { useState } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import type { AuthSession } from './api';
import AdminPage from './pages/AdminPage';
import ClientPage from './pages/ClientPage';
import LoginPage from './pages/LoginPage';

const STORAGE_KEY = 'energy-session';

function readSession(): AuthSession | null {
  try {
    return JSON.parse(sessionStorage.getItem(STORAGE_KEY) || 'null');
  } catch {
    return null;
  }
}

function App() {
  const [session, setSession] = useState<AuthSession | null>(readSession);

  function saveSession(value: AuthSession | null) {
    setSession(value);
    if (value) {
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify(value));
    } else {
      sessionStorage.removeItem(STORAGE_KEY);
    }
  }

  let home = '/login';
  if (session) {
    home = session.role === 'ADMIN' ? '/admin' : '/client';
  }

  return (
    <Routes>
      <Route
        path="/login"
        element={session ? <Navigate to={home} replace /> : <LoginPage onLogin={saveSession} />}
      />
      <Route
        path="/admin"
        element={
          session?.role === 'ADMIN'
            ? <AdminPage session={session} onLogout={() => saveSession(null)} />
            : <Navigate to={home} replace />
        }
      />
      <Route
        path="/client"
        element={
          session?.role === 'CLIENT'
            ? <ClientPage session={session} onLogout={() => saveSession(null)} />
            : <Navigate to={home} replace />
        }
      />
      <Route path="*" element={<Navigate to={home} replace />} />
    </Routes>
  );
}

export default App;
