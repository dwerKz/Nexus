import { expect, test } from '@playwright/test';
import type { APIRequestContext } from '@playwright/test';

const admin = {
  username: process.env.E2E_ADMIN_USER ?? 'admin',
  password: process.env.E2E_ADMIN_PASSWORD ?? '',
};
const outputDir = process.env.E2E_SCREENSHOT_DIR ?? '../docs/screenshots';

test.use({ viewport: { width: 1440, height: 900 } });

interface Host {
  id: string;
  apiKey: string;
  name: string;
}

async function authorization(request: APIRequestContext): Promise<Record<string, string>> {
  const response = await request.post('/api/auth/login', { data: admin });
  expect(response.ok()).toBeTruthy();
  const session = await response.json();
  return { Authorization: `Bearer ${session.token}` };
}

async function createHost(request: APIRequestContext, headers: Record<string, string>, name: string, ip: string): Promise<Host> {
  const created = await request.post('/api/nexus/hosts', {
    headers,
    data: { name, hostname: `${name}.internal`, ipAddress: ip, environment: 'production', monitoringEnabled: true },
  });
  expect(created.ok()).toBeTruthy();
  const host = await created.json();
  const key = await request.post(`/api/nexus/hosts/${host.id}/api-key`, { headers });
  expect(key.ok()).toBeTruthy();
  const { apiKey } = await key.json();
  return { id: host.id, apiKey, name };
}

function readings(host: Host, base: number, peak: number) {
  const now = Date.now();
  return Array.from({ length: 36 }, (_, index) => {
    const age = 35 - index;
    const wave = Math.sin(index / 4) * 8;
    const cpu = index >= 33 ? peak : Math.min(95, base + wave + (index % 5));
    return {
      hostId: host.id,
      eventType: 'INFRASTRUCTURE_METRIC',
      timestamp: new Date(now - age * 5 * 60000).toISOString(),
      cpuPercent: Math.round(cpu * 10) / 10,
      ramPercent: Math.round((48 + wave + index / 3) * 10) / 10,
      diskPercent: 42 + (index % 3),
      networkRxMbps: 40 + (index % 9) * 6,
      networkTxMbps: 25 + (index % 7) * 4,
      apiResponseMs: 110 + (index % 6) * 15,
    };
  });
}

function loginEvents(host: Host) {
  const now = Date.now();
  const failures = Array.from({ length: 6 }, (_, index) => ({
    hostId: host.id,
    eventType: 'FAILED_LOGIN',
    timestamp: new Date(now - (6 - index) * 20000).toISOString(),
    username: 'root',
    sourceIp: `203.0.113.${10 + index}`,
    outcome: 'FAILURE',
  }));
  const success = {
    hostId: host.id,
    eventType: 'SUCCESSFUL_LOGIN',
    timestamp: new Date(now).toISOString(),
    username: 'root',
    sourceIp: '203.0.113.15',
    outcome: 'SUCCESS',
  };
  return [...failures, success];
}

test.describe('README screenshots', () => {
  test.skip(!process.env.E2E_SCREENSHOTS || !admin.password, 'Set E2E_SCREENSHOTS=1 and E2E_ADMIN_PASSWORD');

  test('capture the dashboard', async ({ page, request }) => {
    test.setTimeout(180000);
    const headers = await authorization(request);
    const stamp = Date.now().toString().slice(-4);
    const web = await createHost(request, headers, `web-${stamp}`, '10.0.1.11');
    const api = await createHost(request, headers, `api-${stamp}`, '10.0.1.12');
    const db = await createHost(request, headers, `db-${stamp}`, '10.0.1.13');

    const targets: Array<[Host, number, number]> = [[web, 34, 38], [api, 44, 52], [db, 58, 97]];
    for (const [host, base, peak] of targets) {
      const sent = await request.post('/api/ingest/batch', {
        headers: { 'X-Host-Key': host.apiKey },
        data: { hostId: host.id, metrics: readings(host, base, peak) },
      });
      expect(sent.ok()).toBeTruthy();
    }
    const attack = await request.post('/api/ingest/batch', {
      headers: { 'X-Host-Key': web.apiKey },
      data: { hostId: web.id, securityEvents: loginEvents(web) },
    });
    expect(attack.ok()).toBeTruthy();

    const now = Date.now();
    const window = await request.post('/api/nexus/maintenance', {
      headers,
      data: {
        hostId: api.id,
        startsAt: new Date(now - 60000).toISOString(),
        endsAt: new Date(now + 2 * 3600000).toISOString(),
        reason: 'Kernel patching',
      },
    });
    expect(window.ok()).toBeTruthy();

    await page.goto('/login');
    await page.getByLabel('Username').fill(admin.username);
    await page.getByLabel('Password').fill(admin.password);
    await page.getByRole('button', { name: 'Sign in' }).click();
    await expect(page.getByText(db.name).first()).toBeVisible({ timeout: 30000 });
    await page.locator('.recharts-wrapper').first().waitFor();
    await page.waitForTimeout(1500);
    await page.screenshot({ path: `${outputDir}/overview.png` });

    const tabs: Array<[RegExp, string]> = [
      [/^Hosts/, 'hosts'],
      [/^Alerts/, 'alerts'],
      [/^Incidents/, 'incidents'],
      [/^Maintenance/, 'maintenance'],
    ];
    for (const [name, file] of tabs) {
      await page.getByRole('button', { name }).click();
      await page.waitForTimeout(800);
      await page.screenshot({ path: `${outputDir}/${file}.png` });
    }
  });
});
