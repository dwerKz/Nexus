import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import App from './App';

class SilentSocket {
  readyState = 0;
  binaryType = 'blob';
  onopen: (() => void) | null = null;
  onclose: (() => void) | null = null;
  onerror: (() => void) | null = null;
  onmessage: (() => void) | null = null;
  close() {}
  send() {}
}

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>
  );
}

describe('App', () => {
  const fetchMock = vi.fn();

  beforeEach(() => {
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
    vi.stubGlobal('WebSocket', SilentSocket);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('shows the sign in page when there is no refresh cookie', async () => {
    fetchMock.mockResolvedValue(json(401, { message: 'Invalid or expired refresh token.' }));

    renderAt('/admin');

    expect(await screen.findByRole('heading', { name: 'Sign in' })).toBeInTheDocument();
    expect(fetchMock.mock.calls[0][0]).toBe('/api/auth/refresh');
  });

  it('restores a client session from the cookie and opens the support page', async () => {
    fetchMock.mockImplementation(async (url: string) => {
      if (url === '/api/auth/refresh') {
        return json(200, { token: 't', tokenType: 'Bearer', expiresIn: 900, userId: 'u1', username: 'client01', role: 'CLIENT' });
      }
      return json(200, []);
    });

    renderAt('/login');

    expect(await screen.findByRole('heading', { name: 'How can we help?' })).toBeInTheDocument();
  });

  it('keeps a client out of the administration console', async () => {
    fetchMock.mockImplementation(async (url: string) => {
      if (url === '/api/auth/refresh') {
        return json(200, { token: 't', tokenType: 'Bearer', expiresIn: 900, userId: 'u1', username: 'client01', role: 'CLIENT' });
      }
      return json(200, []);
    });

    renderAt('/admin');

    expect(await screen.findByRole('heading', { name: 'How can we help?' })).toBeInTheDocument();
  });
});
