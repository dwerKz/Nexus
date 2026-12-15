export type Role = 'ADMIN' | 'CLIENT';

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

export interface Device {
  id: string;
  name: string;
  maxConsumption: number;
  description: string;
  userId: string | null;
}

export class ApiError extends Error {
  status: number;

  constructor(message: string, status: number) {
    super(message);
    this.status = status;
  }
}

export async function request<T>(path: string, session: AuthSession | null, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (session) {
    headers.set('Authorization', `Bearer ${session.token}`);
  }

  const response = await fetch(`/api${path}`, { cache: 'no-store', ...options, headers });
  if (response.status === 204) {
    return undefined as T;
  }

  const body = await response.json().catch(() => null);
  if (!response.ok) {
    throw new ApiError(body?.message || `Request failed (${response.status})`, response.status);
  }
  return body as T;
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

export interface HourValue {
  hour: number;
  label: string;
  kwh: number;
}

export interface DailyConsumption {
  date: string;
  timezone: string;
  userId: string;
  deviceId: string | null;
  totalKwh: number;
  hours: HourValue[];
}

export function fetchConsumption(session: AuthSession, date: string, deviceId?: string) {
  const timezone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
  const params = new URLSearchParams({ userId: session.userId, date, tz: timezone });
  if (deviceId) {
    params.set('deviceId', deviceId);
  }
  return request<DailyConsumption>(`/monitoring/consumption?${params.toString()}`, session);
}
