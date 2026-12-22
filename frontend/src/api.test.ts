import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { AuthSession } from './api';

function session(token: string): AuthSession {
  return { token, tokenType: 'Bearer', expiresIn: 900, userId: 'user-1', username: 'admin', role: 'ADMIN' };
}

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

type Api = typeof import('./api');

describe('request', () => {
  let api: Api;
  const fetchMock = vi.fn();

  beforeEach(async () => {
    vi.resetModules();
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
    api = await import('./api');
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('sends the bearer token and returns the parsed body', async () => {
    fetchMock.mockResolvedValueOnce(json(200, { ok: true }));

    const result = await api.request<{ ok: boolean }>('/nexus/hosts', session('token-1'));

    expect(result).toEqual({ ok: true });
    const headers = fetchMock.mock.calls[0][1].headers as Headers;
    expect(headers.get('Authorization')).toBe('Bearer token-1');
  });

  it('reports the message of an error response', async () => {
    fetchMock.mockResolvedValueOnce(json(404, { message: 'Host not found' }));

    await expect(api.request('/nexus/hosts/1', session('token-1'))).rejects.toMatchObject({
      status: 404,
      message: 'Host not found',
    });
  });

  it('renews an expired session with the refresh cookie and retries the request', async () => {
    const listener = vi.fn();
    api.onSessionRefresh(listener);
    fetchMock
      .mockResolvedValueOnce(json(401, { message: 'expired' }))
      .mockResolvedValueOnce(json(200, session('token-2')))
      .mockResolvedValueOnce(json(200, [{ id: 'host' }]));

    const result = await api.request<unknown[]>('/nexus/hosts', session('token-1'));

    expect(result).toEqual([{ id: 'host' }]);
    expect(fetchMock.mock.calls[1][0]).toBe('/api/auth/refresh');
    expect(fetchMock.mock.calls[1][1].method).toBe('POST');
    expect(fetchMock.mock.calls[1][1].body).toBeUndefined();
    expect(fetchMock.mock.calls[1][1].headers).toEqual({ 'X-Requested-With': 'nexus-web' });
    const retryHeaders = fetchMock.mock.calls[2][1].headers as Headers;
    expect(retryHeaders.get('Authorization')).toBe('Bearer token-2');
    expect(listener).toHaveBeenCalledWith(expect.objectContaining({ token: 'token-2' }));
  });

  it('shares one renewal between concurrent requests', async () => {
    fetchMock.mockImplementation(async (url: string, init: RequestInit) => {
      if (url === '/api/auth/refresh') {
        return json(200, session('token-2'));
      }
      const authorization = (init.headers as Headers).get('Authorization');
      return authorization === 'Bearer token-2' ? json(200, []) : json(401, { message: 'expired' });
    });

    await Promise.all([
      api.request('/nexus/hosts', session('token-1')),
      api.request('/nexus/alerts', session('token-1')),
      api.request('/nexus/incidents', session('token-1')),
    ]);

    const refreshCalls = fetchMock.mock.calls.filter(([url]) => url === '/api/auth/refresh');
    expect(refreshCalls).toHaveLength(1);
  });

  it('signs the user out when the refresh cookie is rejected', async () => {
    const listener = vi.fn();
    api.onSessionRefresh(listener);
    fetchMock
      .mockResolvedValueOnce(json(401, { message: 'expired' }))
      .mockResolvedValueOnce(json(401, { message: 'Invalid or expired refresh token.' }));

    await expect(api.request('/nexus/hosts', session('token-1'))).rejects.toMatchObject({ status: 401 });

    expect(listener).toHaveBeenCalledWith(null);
  });

  it('keeps the session when the renewal fails because of a server error', async () => {
    const listener = vi.fn();
    api.onSessionRefresh(listener);
    fetchMock
      .mockResolvedValueOnce(json(401, { message: 'expired' }))
      .mockResolvedValueOnce(json(503, { message: 'unavailable' }));

    await expect(api.request('/nexus/hosts', session('token-1'))).rejects.toMatchObject({ status: 503 });

    expect(listener).not.toHaveBeenCalled();
  });

  it('restores a session from the refresh cookie when the page loads', async () => {
    fetchMock.mockResolvedValueOnce(json(200, session('restored')));

    const restored = await api.restoreSession();

    expect(restored?.token).toBe('restored');
    fetchMock.mockResolvedValueOnce(json(200, []));
    await api.request('/nexus/hosts', session('stale'));
    expect((fetchMock.mock.calls[1][1].headers as Headers).get('Authorization')).toBe('Bearer restored');
  });

  it('shares one restore between the two mounts of React strict mode', async () => {
    fetchMock.mockResolvedValue(json(200, session('restored')));

    const [first, second] = await Promise.all([api.restoreSession(), api.restoreSession()]);

    expect(first?.token).toBe('restored');
    expect(second?.token).toBe('restored');
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('has no session to restore without a valid cookie', async () => {
    fetchMock.mockResolvedValueOnce(json(401, { message: 'Invalid or expired refresh token.' }));

    expect(await api.restoreSession()).toBeNull();
  });

  it('has no session to restore when the server cannot be reached', async () => {
    fetchMock.mockRejectedValueOnce(new TypeError('network'));

    expect(await api.restoreSession()).toBeNull();
  });

  it('revokes the refresh cookie on logout', async () => {
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));

    await api.endSession();

    expect(fetchMock.mock.calls[0][0]).toBe('/api/auth/logout');
    expect(fetchMock.mock.calls[0][1].method).toBe('POST');
    expect(fetchMock.mock.calls[0][1].headers).toEqual({ 'X-Requested-With': 'nexus-web' });
  });
});
