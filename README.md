<h1 align="center">NEXUS</h1>

<p align="center">
  Infrastructure observability and security monitoring platform built from Java microservices, RabbitMQ and a React dashboard.
</p>

<p align="center">
  <a href="https://github.com/dwerKz/Nexus/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/dwerKz/Nexus/actions/workflows/ci.yml/badge.svg"></a>
  <img alt="Java 25" src="https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white">
  <img alt="Spring Boot 4" src="https://img.shields.io/badge/Spring%20Boot-4-6DB33F?logo=springboot&logoColor=white">
  <img alt="React 19" src="https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black">
  <img alt="TypeScript" src="https://img.shields.io/badge/TypeScript-5-3178C6?logo=typescript&logoColor=white">
  <img alt="PostgreSQL 17" src="https://img.shields.io/badge/PostgreSQL-17-4169E1?logo=postgresql&logoColor=white">
  <img alt="RabbitMQ 4" src="https://img.shields.io/badge/RabbitMQ-4-FF6600?logo=rabbitmq&logoColor=white">
  <img alt="Docker Swarm" src="https://img.shields.io/badge/Docker-Swarm-2496ED?logo=docker&logoColor=white">
  <img alt="Traefik 3" src="https://img.shields.io/badge/Traefik-3-24A1C1?logo=traefikproxy&logoColor=white">
  <img alt="License MIT" src="https://img.shields.io/badge/License-MIT-blue">
</p>

![Overview dashboard](docs/screenshots/overview.png)

NEXUS collects infrastructure metrics, security events and application events from hosts, detects anomalies with configurable rules, opens alerts and incidents, and pushes every change to the browser in real time. It started as a Distributed Systems course project at UTCN and was rebuilt into a monitoring platform with a complete operations story: migrations, secrets, CI, backups and a runbook.

## Screenshots

| Hosts | Alerts |
| --- | --- |
| ![Hosts](docs/screenshots/hosts.png) | ![Alerts](docs/screenshots/alerts.png) |
| **Incidents** | **Maintenance windows** |
| ![Incidents](docs/screenshots/incidents.png) | ![Maintenance](docs/screenshots/maintenance.png) |

## Features

**Collection**
- Hosts register once and receive a per-host API key (shown once, stored as a hash). Agents send readings to `/api/ingest/*`, one by one or in batches of up to 500.
- A second path goes through RabbitMQ: the load balancer routes each host to one Monitoring replica with consistent hashing, so readings of a host stay ordered.
- Idempotent ingestion by event id. Messages that cannot be processed move to a dead-letter queue that administrators can replay from the dashboard.

**Detection**
- Threshold rules for CPU, RAM, disk and API response time, global or scoped to one host, editable from the UI.
- Authentication failure bursts per time window, with the number of distinct source IPs. A successful login after repeated failures for the same account opens a CRITICAL incident.
- Maintenance windows silence alerts for chosen hosts. Hosts that stop reporting become OFFLINE.

**Response**
- Alerts move through OPEN, ACKNOWLEDGED and RESOLVED. Incidents move through OPEN, INVESTIGATING, RESOLVED and FALSE_POSITIVE with a full history, and resolving an incident resolves its alerts.
- Live updates over WebSocket (STOMP), plus webhook (Slack, Teams, Discord) and email notifications for HIGH and CRITICAL findings.
- Audit log of every administrative change, and a customer support chat with a rule engine and an optional OpenAI-compatible assistant.

**Access**
- Roles: `ADMIN` (full access), `ANALYST` (read-only) and `CLIENT` (support chat).

## Architecture

![Deployment diagram](docs/deployment-diagram.png)

```mermaid
flowchart LR
    SIM[Simulator or host agent] -->|AMQP nexus.events| LB[Load balancer<br/>consistent hashing]
    AG[Host agent] -->|HTTPS + X-Host-Key| MON
    LB -->|ingest.N| MON[Monitoring service<br/>N replicas]
    MON --> PG[(PostgreSQL)]
    MON -->|alerts, incidents| WS[WebSocket service]
    WS -->|STOMP /topic/nexus| UI[React dashboard]
    MON -->|webhook, email| NOTIFY[Notifications]
    MON -.->|invalid messages| DLQ[(ingest.dead)]
    UI -->|REST via Traefik| MON
```

| Service | Role |
| --- | --- |
| Authorization | Login, JWT, rotating refresh tokens, forward-auth for the gateway |
| User Management | Users and roles, synchronised with Authorization over RabbitMQ |
| Monitoring | Ingestion, detection rules, alerts, incidents, maintenance, audit, retention |
| Load Balancer | Consistent-hash routing of readings to Monitoring replicas |
| WebSocket | Real-time push of alerts, incidents and chat messages |
| Customer Support | Chat history, rule engine and optional LLM replies |
| Frontend | React dashboard served by unprivileged Nginx |
| Simulator | Desktop app that publishes realistic host metrics and failed logins |

## Tech stack

| Area | Technology |
| --- | --- |
| Backend | Java 25, Spring Boot 4, Spring Data JPA, Flyway, Micrometer |
| Messaging | RabbitMQ 4 |
| Data | PostgreSQL 17, one database per service |
| Gateway | Traefik 3 with forward authentication, rate limiting and optional TLS |
| Frontend | React 19, TypeScript, Vite, Material UI, Recharts, STOMP |
| Operations | Docker Swarm, Docker secrets, GitHub Actions, Trivy, backup and restore scripts |
| Testing | JUnit 5, Mockito, H2, Vitest, Testing Library, Playwright |

## Quick start

Requirements: Docker with Swarm mode, and Git.

```bash
git clone https://github.com/dwerKz/Nexus.git
cd Nexus/backend
cp .env.example .env
./scripts/deploy.sh
```

On Windows run `.\scripts\deploy.ps1` instead. The script writes the values of `.env` to Docker secrets, builds the images and deploys the stack. When it finishes, open `http://localhost` and sign in with `ADMIN_USERNAME` and `ADMIN_PASSWORD` from `.env`.

Feed it with data:

```bash
cd device-data-simulator
mvn -q package
java -jar target/device-data-simulator-0.0.1-SNAPSHOT.jar
```

Or send a reading from any host with its API key:

```bash
curl -X POST http://localhost/api/ingest/telemetry \
  -H "X-Host-Key: $HOST_KEY" \
  -H "Content-Type: application/json" \
  -d '{"hostId":"<host-id>","eventType":"INFRASTRUCTURE_METRIC","timestamp":"2026-12-24T10:00:00Z","cpuPercent":97.5,"ramPercent":61,"diskPercent":44}'
```

Set `NEXUS_TLS=true` in `.env` to serve HTTPS, and `IMAGE_PREFIX` to push the images to a registry and deploy on several nodes.

## API overview

| Endpoint | Purpose |
| --- | --- |
| `POST /api/auth/login`, `/refresh`, `/logout` | Session handling |
| `POST /api/ingest/telemetry`, `/security-events`, `/application-events`, `/batch` | Host ingestion with `X-Host-Key` |
| `GET /api/nexus/hosts`, `/alerts`, `/incidents`, `/security-events` | Read the platform state |
| `GET /api/nexus/metrics/series` | Averaged metrics per host and interval |
| `PUT /api/nexus/alerts/{id}/status`, `/incidents/{id}/status` | Work through alerts and incidents |
| `GET/POST /api/nexus/rules`, `/maintenance` | Detection rules and maintenance windows |
| `GET /api/nexus/audit` | Audit log |
| `GET /api/nexus/dead-letters`, `POST .../replay` | Inspect and replay failed messages |

Every Java service also exposes `/actuator/health/liveness` and `/actuator/prometheus` inside the Docker network.

## Security

- Access tokens live for 15 minutes and stay in memory. The refresh token is an httpOnly, SameSite=Strict cookie, rotated on every use and stored hashed; reusing a token revokes the whole session family.
- Passwords and keys are Docker secrets and never appear in the container environment.
- Nginx sends a Content-Security-Policy and the usual hardening headers, containers run as an unprivileged user, and the gateway rate limits authentication.
- Every administrative change is written to the audit log.

See [SECURITY.md](SECURITY.md) for the full list and [docs/runbook.md](docs/runbook.md) for operations: backups and restore, dead-letter replay, secret rotation and notifications.

## Testing

```bash
cd backend && mvn -B verify
cd frontend && npm run lint && npm test && npm run build
```

GitHub Actions runs the backend and frontend suites, validates the Flyway migrations on PostgreSQL (fresh install and upgrade), builds and scans every image with Trivy, and runs the Playwright end-to-end tests on a schedule. The tests in `e2e/` drive a running stack: login, host registration, key based ingestion, alert acknowledgement and the RabbitMQ pipeline.

## Repository layout

```
backend/                 Spring Boot services, stack.yaml, scripts
frontend/                React dashboard
device-data-simulator/   Desktop metric generator
e2e/                     Playwright tests and the screenshot generator
docs/                    Diagrams, screenshots and the operations runbook
```

## License

Released under the [MIT License](LICENSE).
