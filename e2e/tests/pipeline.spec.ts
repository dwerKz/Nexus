import { randomUUID } from 'node:crypto';
import { expect, test } from '@playwright/test';
import type { APIRequestContext } from '@playwright/test';
import { connect } from 'amqplib';

const admin = {
  username: process.env.E2E_ADMIN_USER ?? 'admin',
  password: process.env.E2E_ADMIN_PASSWORD ?? '',
};

interface Host {
  id: string;
  name: string;
}

async function authorization(request: APIRequestContext): Promise<Record<string, string>> {
  const response = await request.post('/api/auth/login', { data: admin });
  expect(response.ok()).toBeTruthy();
  const session = await response.json();
  return { Authorization: `Bearer ${session.token}` };
}

async function registerHost(request: APIRequestContext, headers: Record<string, string>, name: string): Promise<Host> {
  const response = await request.post('/api/nexus/hosts', {
    headers,
    data: { name, hostname: name, ipAddress: '10.9.9.9', environment: 'development', monitoringEnabled: true },
  });
  expect(response.ok()).toBeTruthy();
  return response.json();
}

function reading(hostId: string, cpuPercent: number) {
  return {
    hostId,
    eventType: 'INFRASTRUCTURE_METRIC',
    timestamp: new Date().toISOString(),
    cpuPercent,
    ramPercent: 40,
    diskPercent: 40,
  };
}

test.describe('NEXUS pipeline', () => {
  test.skip(!admin.password, 'E2E_ADMIN_PASSWORD is not set');

  test('a reading sent with a host key raises an alert that can be acknowledged', async ({ page, request }) => {
    const name = `e2e-${Date.now()}`;

    await page.goto('/login');
    await page.getByLabel('Username').fill(admin.username);
    await page.getByLabel('Password').fill(admin.password);
    await page.getByRole('button', { name: 'Sign in' }).click();

    await page.getByRole('button', { name: 'Register host' }).click();
    await page.getByLabel('Display name').fill(name);
    await page.getByRole('dialog').getByRole('button', { name: 'Register host' }).click();
    await page.getByRole('button', { name: /^Hosts/ }).click();
    await expect(page.getByText(name)).toBeVisible();

    const headers = await authorization(request);
    const hosts: Host[] = await (await request.get('/api/nexus/hosts', { headers })).json();
    const host = hosts.find((item) => item.name === name);
    expect(host).toBeDefined();

    const key = await request.post(`/api/nexus/hosts/${host!.id}/api-key`, { headers });
    expect(key.ok()).toBeTruthy();
    const { apiKey } = await key.json();

    const sent = await request.post('/api/ingest/telemetry', { headers: { 'X-Host-Key': apiKey }, data: reading(host!.id, 99) });
    expect(sent.ok()).toBeTruthy();

    await page.getByRole('button', { name: /^Alerts/ }).click();
    await expect(page.getByText(new RegExp(`on ${name}`))).toBeVisible({ timeout: 20000 });

    await page.getByRole('combobox', { name: 'Status' }).first().click();
    await page.getByRole('option', { name: 'Acknowledged' }).click();
    await expect(page.getByRole('combobox', { name: 'Status' }).first()).toHaveText('Acknowledged');
  });

  test('a wrong host key is refused', async ({ request }) => {
    const headers = await authorization(request);
    const host = await registerHost(request, headers, `e2e-keys-${Date.now()}`);
    await request.post(`/api/nexus/hosts/${host.id}/api-key`, { headers });

    const refused = await request.post('/api/ingest/telemetry', {
      headers: { 'X-Host-Key': 'nxk_wrong' },
      data: reading(host.id, 10),
    });

    expect(refused.status()).toBe(401);
  });

  test('an administrator token cannot be used as a host key', async ({ request }) => {
    const headers = await authorization(request);
    const host = await registerHost(request, headers, `e2e-token-${Date.now()}`);

    const refused = await request.post('/api/ingest/telemetry', { headers, data: reading(host.id, 10) });

    expect(refused.status()).toBe(401);
  });

  test('a reading published to the broker reaches the dashboard', async ({ request }) => {
    test.skip(!process.env.E2E_AMQP_URL, 'E2E_AMQP_URL is not set');
    const headers = await authorization(request);
    const host = await registerHost(request, headers, `e2e-amqp-${Date.now()}`);

    const connection = await connect(process.env.E2E_AMQP_URL!);
    const channel = await connection.createChannel();
    await channel.checkQueue(process.env.E2E_SOURCE_QUEUE ?? 'nexus.events');
    channel.sendToQueue(
      process.env.E2E_SOURCE_QUEUE ?? 'nexus.events',
      Buffer.from(JSON.stringify({
        event_id: randomUUID(),
        event_type: 'INFRASTRUCTURE_METRIC',
        host_id: host.id,
        timestamp: new Date().toISOString(),
        payload: { cpuPercent: 20, ramPercent: 30, diskPercent: 40 },
      })),
      { persistent: true },
    );
    await channel.close();
    await connection.close();

    await expect
      .poll(async () => (await (await request.get(`/api/nexus/metrics?hostId=${host.id}`, { headers })).json()).length, {
        timeout: 60000,
      })
      .toBeGreaterThan(0);
  });
});
