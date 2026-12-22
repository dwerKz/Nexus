export type Role = 'ADMIN' | 'ANALYST' | 'CLIENT';

export interface AuthSession {
  token: string;
  tokenType: string;
  expiresIn: number;
  userId: string;
  username: string;
  role: Role;
}

export interface User {
  id: string;
  username: string;
  email: string;
  role: Role;
}

export class ApiError extends Error {
  status: number;

  constructor(message: string, status: number) {
    super(message);
    this.status = status;
  }
}

const REQUEST_MARKER = { 'X-Requested-With': 'nexus-web' };

let activeSession: AuthSession | null = null;
let sessionListener: ((session: AuthSession | null) => void) | null = null;
let refreshing: Promise<AuthSession | null> | null = null;

export function trackSession(session: AuthSession | null) {
  activeSession = session;
}

export function onSessionRefresh(listener: (session: AuthSession | null) => void) {
  sessionListener = listener;
  return () => {
    if (sessionListener === listener) {
      sessionListener = null;
    }
  };
}

function current(session: AuthSession | null): AuthSession | null {
  return session && activeSession && activeSession.userId === session.userId ? activeSession : session;
}

async function parse<T>(response: Response): Promise<T> {
  if (response.status === 204) {
    return undefined as T;
  }
  const body = await response.json().catch(() => null);
  if (!response.ok) {
    throw new ApiError(body?.message || `Request failed (${response.status})`, response.status);
  }
  return body as T;
}

function send(path: string, session: AuthSession | null, options: RequestInit): Promise<Response> {
  const headers = new Headers(options.headers);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (session) {
    headers.set('Authorization', `Bearer ${session.token}`);
  }
  return fetch(`/api${path}`, { cache: 'no-store', ...options, headers });
}

async function exchange(): Promise<AuthSession | null> {
  const response = await fetch('/api/auth/refresh', { method: 'POST', headers: REQUEST_MARKER, cache: 'no-store' });
  if (response.status === 400 || response.status === 401 || response.status === 403) {
    return null;
  }
  if (!response.ok) {
    throw new ApiError(`Could not renew the session (${response.status})`, response.status);
  }
  return (await response.json()) as AuthSession;
}

function startRenewal(): Promise<AuthSession | null> {
  if (!refreshing) {
    refreshing = exchange()
      .then((next) => {
        activeSession = next;
        sessionListener?.(next);
        return next;
      })
      .finally(() => {
        refreshing = null;
      });
  }
  return refreshing;
}

export function renewSession(stale: AuthSession): Promise<AuthSession | null> {
  if (activeSession && activeSession.userId === stale.userId && activeSession.token !== stale.token) {
    return Promise.resolve(activeSession);
  }
  return startRenewal();
}

let restoring: Promise<AuthSession | null> | null = null;

export function restoreSession(): Promise<AuthSession | null> {
  if (!restoring) {
    restoring = exchange()
      .then((restored) => {
        activeSession = restored;
        return restored;
      })
      .catch(() => null)
      .finally(() => {
        restoring = null;
      });
  }
  return restoring;
}

export async function request<T>(path: string, session: AuthSession | null, options: RequestInit = {}): Promise<T> {
  const used = current(session);
  const response = await send(path, used, options);
  if (response.status === 401 && used) {
    const renewed = await renewSession(used);
    if (renewed) {
      return parse<T>(await send(path, renewed, options));
    }
  }
  return parse<T>(response);
}

export async function endSession(): Promise<void> {
  try {
    await fetch('/api/auth/logout', { method: 'POST', headers: REQUEST_MARKER, cache: 'no-store' });
  } catch {
    return;
  }
}

export function login(username: string, password: string) {
  return request<AuthSession>('/auth/login', null, {
    method: 'POST',
    body: JSON.stringify({ username, password }),
  });
}

export function register(username: string, password: string, email: string) {
  return request<AuthSession>('/auth/register', null, {
    method: 'POST',
    body: JSON.stringify({ username, password, email }),
  });
}

export interface MonitoredHost {
  id: string;
  name: string;
  hostname: string;
  ipAddress: string;
  environment: string;
  monitoringEnabled: boolean;
  status: 'ONLINE' | 'OFFLINE' | 'UNKNOWN';
  lastSeen: string | null;
  createdAt: string;
  apiKeyConfigured: boolean;
}

export interface InfrastructureMetric {
  id: string;
  eventId: string;
  hostId: string;
  measuredAt: string;
  cpuPercent: number;
  ramPercent: number;
  diskPercent: number;
  networkRxMbps: number | null;
  networkTxMbps: number | null;
  apiResponseMs: number | null;
  serverAvailable: boolean;
  applicationAvailable: boolean;
  simulated: boolean;
  source: string;
}

export interface SecurityEvent {
  id: string;
  eventId: string;
  hostId: string;
  eventType: string;
  occurredAt: string;
  username: string;
  sourceIp: string;
  outcome: string;
  details: string;
  simulated: boolean;
  source: string;
}

export interface NexusAlert {
  id: string;
  hostId: string;
  category: string;
  severity: string;
  title: string;
  description: string;
  status: 'OPEN' | 'ACKNOWLEDGED' | 'RESOLVED';
  createdAt: string;
  sourceEventId: string;
}

export interface NexusIncident {
  id: string;
  title: string;
  description: string;
  category: string;
  severity: string;
  affectedHost: string;
  status: 'OPEN' | 'INVESTIGATING' | 'RESOLVED' | 'FALSE_POSITIVE';
  createdAt: string;
  updatedAt: string;
  relatedEvents: string[];
}

export interface DetectionRule {
  id: string;
  name: string;
  category: 'INFRASTRUCTURE' | 'SECURITY';
  enabled: boolean;
  parametersJson: string;
  severity: string;
  hostId: string | null;
}

export interface MaintenanceWindow {
  id: string;
  hostId: string | null;
  startsAt: string;
  endsAt: string;
  reason: string | null;
  createdBy: string | null;
  createdAt: string;
}

export interface AuditEntry {
  id: string;
  actor: string;
  action: string;
  targetType: string | null;
  targetId: string | null;
  details: string | null;
  createdAt: string;
}

export interface MetricBucket {
  start: string;
  cpuPercent: number;
  ramPercent: number;
  diskPercent: number;
  samples: number;
}
