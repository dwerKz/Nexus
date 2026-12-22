# Operations runbook

## Deploy and upgrade

`backend/scripts/deploy.sh` (or `deploy.ps1`) reads `backend/.env`, writes the secrets to `backend/.secrets/`, builds the images, tags them with the short git SHA (`IMAGE_TAG` overrides it) and deploys the stack. Set `IMAGE_PREFIX` (for example `ghcr.io/owner/`, with the trailing slash) to push the images to a registry and deploy on several nodes.

Secrets are Docker secrets named `nexus_<name>_<SECRETS_TAG>`. Changing a value in `.env` and deploying again creates new secrets and updates the services. Database passwords are only read when a database is created, so change them with `ALTER USER` as well.

## Backups

- `backend/scripts/dump-databases.sh` writes one SQL dump per database to `database-dumps/`.
- `backend/scripts/backup-schedule.sh` runs the dump and keeps dated copies in `database-backups/` for `BACKUP_KEEP_DAYS` days (14 by default). Schedule it with cron, for example `15 2 * * * /path/to/nexus/backend/scripts/backup-schedule.sh`, or with Task Scheduler on Windows.
- `backend/scripts/restore-databases.sh [dump-directory]` drops and recreates the four databases from the dumps. Stop the services that use them first (`docker service scale nexus_monitoring-service=0`, and so on) and scale them back afterwards. Restore into a test stack regularly to prove the dumps work.

## Dead letters

Messages that cannot be processed are moved to the `ingest.dead` queue. The dashboard shows a warning with the number of messages and an administrator can replay them from there, or with `POST /api/nexus/dead-letters/replay`. The Prometheus gauge `nexus_ingest_dead_letters` reports the same number. Messages that fail again return to the queue.

## Host API keys

`POST /api/nexus/hosts/{id}/api-key` creates a new key for a host (the old key stops working) and returns it once. Agents send it in the `X-Host-Key` header to `POST /api/ingest/telemetry`, `/api/ingest/security-events`, `/api/ingest/application-events` or `/api/ingest/batch`.

## Monitoring the platform

Every Java service exposes `/actuator/prometheus` on its port inside the Docker network. Point a Prometheus server on the `nexus-network` overlay at `<service>:<port>/actuator/prometheus`.

## Notifications

Set `NOTIFY_WEBHOOK_URL` (a Slack-compatible incoming webhook) and/or `NOTIFY_EMAIL_TO` with the `SPRING_MAIL_*` settings in `backend/.env` to receive alerts and incidents of at least `NOTIFY_MIN_SEVERITY` (HIGH by default).
