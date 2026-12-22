# NEXUS

NEXUS is a distributed cloud infrastructure observability and cybersecurity monitoring platform.

## Capabilities

- Register monitored hosts and control monitoring state.
- Ingest infrastructure metrics, application events, and security events.
- Persist metrics, alerts, incidents, detection rules, and incident history.
- Detect repeated authentication failures and infrastructure/application anomalies.
- Acknowledge or resolve alerts and track incidents with their related events and history.
- Raise a critical incident when a login succeeds after repeated failures, and attach later failures to the open incident.
- Scope detection rules to one host, schedule maintenance windows that silence alerts, and keep an audit log of every change.
- Receive HIGH and CRITICAL alerts and incidents by webhook (Slack compatible) or email.
- Let agents send readings with a per-host API key, one by one or in batches.
- Give read-only access to analysts (the `ANALYST` role).
- Publish real-time NEXUS updates through STOMP/WebSocket.
- Preserve distributed RabbitMQ, consistent-hash load balancing, PostgreSQL, Traefik, and Docker Swarm patterns.

## Main Services

- Authorization
- User Management
- Monitoring/NEXUS processing
- Load Balancer
- WebSocket
- Customer Support
- Frontend

## Run Locally

```powershell
cd backend
.\scripts\deploy.ps1
```

```powershell
cd frontend
npm install
npm run build
```

Run the checks from the project root of each part:

```bash
cd backend && mvn -B verify
cd frontend && npm run lint && npm test && npm run build
```

## Main API Routes

- `POST /api/nexus/hosts`
- `GET /api/nexus/hosts`
- `POST /api/nexus/hosts/{id}/api-key` (returns a new key once)
- `POST /api/ingest/telemetry`, `/api/ingest/security-events`, `/api/ingest/application-events`, `/api/ingest/batch` with the `X-Host-Key` header
- `POST /api/nexus/telemetry`
- `POST /api/nexus/security-events`
- `POST /api/nexus/application-events`
- `GET /api/nexus/overview`
- `GET /api/nexus/metrics`
- `GET /api/nexus/metrics/series?hostId=&hours=6&bucketMinutes=5`
- `GET /api/nexus/alerts?page=0&size=50`
- `GET /api/nexus/incidents?page=0&size=50`
- `PUT /api/nexus/alerts/{id}/status` with `OPEN`, `ACKNOWLEDGED` or `RESOLVED`
- `PUT /api/nexus/incidents/{id}/status`
- `GET /api/nexus/incidents/{id}/history`
- `GET/POST /api/nexus/rules`, `DELETE /api/nexus/rules/{id}`
- `GET/POST /api/nexus/maintenance`, `DELETE /api/nexus/maintenance/{id}`
- `GET /api/nexus/audit?page=0&size=50`
- `GET /api/nexus/dead-letters`, `POST /api/nexus/dead-letters/replay?limit=100`
- `POST /api/auth/login`, `POST /api/auth/refresh`, `POST /api/auth/logout`


## Behaviour notes

- Hosts that stop sending data are marked OFFLINE after `OFFLINE_AFTER_SECONDS` (default 120).
- At most one performance or application alert per host is raised every `ALERT_COOLDOWN_SECONDS` (default 300).
- Detection thresholds come from enabled rules: `cpuThreshold`, `ramThreshold`, `diskThreshold`, `apiResponseMsThreshold` for `INFRASTRUCTURE` and `failureThreshold`, `windowMinutes` for `SECURITY`. Disabling the infrastructure rule turns off threshold detections only; server-unavailable and application-DOWN alerts stay active. Invalid or out-of-range numeric thresholds are rejected.
- Authentication-failure correlation aggregates `FAILED_LOGIN`, `AUTH_FAILURE`, and `UNAUTHORIZED_ACCESS` events together, regardless of the incoming event-type casing.
- Invalid messages from the ingest queues are moved to the `ingest.dead` queue instead of being dropped.
- Failures that keep arriving while an incident is OPEN or INVESTIGATING are attached to that incident (up to 200 related events). The incident reports how many distinct source IPs were involved.
- Metrics, security events and application events older than `RETENTION_DAYS` (default 30) are deleted every night at 03:30. Set `RETENTION_DAYS=0` to keep everything.
- Access tokens last 15 minutes (`JWT_EXPIRATION_MS`). The frontend renews them with a rotating refresh token (`REFRESH_TOKEN_EXPIRATION_MS`, default 7 days). Refresh tokens are stored hashed, a token that is used twice revokes every session of that user, and logging out revokes the token.
- Every Java service exposes `/actuator/health/liveness` (used by the Swarm health checks) and `/actuator/prometheus` on its own port. Traefik does not route `/actuator`, so they are reachable only inside the Docker network.
- Built images are tagged with `IMAGE_TAG` (default `1.0.0`).

- Rules apply to all hosts unless they are scoped to one host; a rule scoped to a host replaces the global rule of the same category for that host. Rules are created and edited in the Detection rules tab.
- Alerts and incidents are not created for a host while a maintenance window covers it. Readings are still stored.
- A successful login (`SUCCESSFUL_LOGIN`, `LOGIN_SUCCESS` or `AUTH_SUCCESS`) after the configured number of failures for the same account opens a CRITICAL `POSSIBLE_COMPROMISE` incident and raises the open brute-force incident to CRITICAL.
- Resolving an incident also resolves the alerts that were raised for its events.
- Messages that cannot be processed wait in the `ingest.dead` queue. The dashboard shows how many and an administrator can replay them.
- `ANALYST` accounts can read everything under `/api/nexus` and receive live updates, but cannot change anything. Create them in the Users tab.
- Set `NOTIFY_WEBHOOK_URL` (Slack, Teams and Discord incoming webhooks work) and/or `NOTIFY_EMAIL_TO` together with `SPRING_MAIL_HOST` to get notified. `NOTIFY_MIN_SEVERITY` (default HIGH) sets the lowest severity that is sent.

## Load balancing

The load balancer hashes every host id to one replica queue (`ingest.1` to `ingest.N`, N = `MONITORING_REPLICAS`) and each Monitoring replica consumes the queue of its Swarm slot. Readings of a host therefore stay ordered on one replica. If a replica is down, its queue is durable and keeps the readings until Swarm restarts the replica in the same slot; the other hosts are not affected. `MONITORING_REPLICAS` must match the number of Monitoring replicas.

## Database migrations

Schemas are managed by Flyway (`src/main/resources/db/migration` in each service) and Hibernate only validates them (`DDL_AUTO=validate`). Databases created by earlier versions are baselined at version 1 and receive the later migrations automatically. If validation fails after an upgrade, `DDL_AUTO=update` in `backend/.env` restores the previous behaviour until the mismatch is fixed.

## HTTPS

By default Traefik serves HTTP on port 80. Set `NEXUS_TLS=true` in `backend/.env` before running the deploy script to also load `backend/stack.tls.yaml`: Traefik then listens on 443, redirects port 80 to it and serves its default self-signed certificate. Add the HTTPS origin (for example `https://localhost`) to `WS_ALLOWED_ORIGINS`. For a public domain configure an ACME certificate resolver in `stack.tls.yaml`.

## Secrets

`backend/scripts/deploy.sh` and `deploy.ps1` write the values of `backend/.env` to `backend/.secrets/` (not committed) and the stack mounts them as Docker secrets, so passwords and keys do not appear in the container environment or in `docker inspect`. Spring Boot reads them from `/run/secrets` and the database and broker images read them through their `_FILE` variables. Change a value in `.env` and deploy again to rotate it.

## Deployment on several nodes

Set `IMAGE_PREFIX` in `backend/.env` (for example `ghcr.io/owner/`) and log in to the registry; the deploy script then pushes the images and deploys with registry credentials. Images are tagged with the short git SHA unless `IMAGE_TAG` is set. Traefik publishes ports 80 (and 443 with `NEXUS_TLS=true`) in host mode so that client addresses are preserved for rate limiting; run it on the node that receives the traffic.

## Tests

- `cd backend && mvn -B verify` runs the unit tests and the H2 based ingest tests of every module.
- The Flyway migrations are verified against PostgreSQL in CI (the `migrations` job): a fresh install and the upgrade of a schema created by Hibernate. To run it locally set `MIGRATION_TEST_DB_URL` (an empty database) and run `mvn test -Dtest=MigrationValidationTest` in a service folder.
- `cd frontend && npm run lint && npm test && npm run build`.
- `e2e/` holds the Playwright tests that drive a running stack (login, host registration, key based ingestion, alert acknowledgement and the broker pipeline). Run them with `E2E_BASE_URL`, `E2E_ADMIN_USER`, `E2E_ADMIN_PASSWORD` and optionally `E2E_AMQP_URL`; CI runs them weekly and on demand.

## Simulator

`device-data-simulator` publishes one `INFRASTRUCTURE_METRIC` message per host and interval, and a `FAILED_LOGIN` message every few readings. List the monitored host ids in `hosts=` (one UUID per host) in `simulator.properties`; the old `devices=` key is still accepted.

## Security configuration

Before deployment, follow [SECURITY.md](SECURITY.md). Do not overwrite an existing `backend/.env`. This project requires `WS_ALLOWED_ORIGINS` to be set to the exact browser origin(s) that host the frontend (for example, `https://nexus.example.com`). If the key is not already in `.env`, set it in the deployment shell environment (`export WS_ALLOWED_ORIGINS=https://nexus.example.com` in Bash or `$env:WS_ALLOWED_ORIGINS = 'https://nexus.example.com'` in PowerShell) without editing `.env`. The deployment stack fails fast if required secrets or allowed origins are missing; it no longer falls back to weak passwords, placeholder JWT/API secrets, or wildcard WebSocket origins. Never commit the real `.env` file. Rotate any credentials that were included in earlier copies of this project.
