# Security setup

1. Keep `backend/.env` private and out of version control. The distributed source archive intentionally excludes local `.env` files; create one from `backend/.env.example` and replace every placeholder before deployment.
2. Rotate database, broker, administrator, JWT and internal API credentials if this archive has been shared with anyone else.
3. Set `WS_ALLOWED_ORIGINS` in `backend/.env` to the exact browser origin(s) that serve the frontend (for example, `https://nexus.example.com`). Do not use `*` in production.
4. The Docker stack and application configs intentionally fail startup when required passwords, signing keys, internal API keys or WebSocket origins are missing. They no longer fall back to known development credentials.
5. Only the reverse proxy and the data broker AMQP port (5672, used by the device-data-simulator) are published. Restrict port 5672 with a firewall to the machines that run the simulator, or remove it from `backend/stack.yaml`. The RabbitMQ management ports and the databases are not published.
6. Traefik reads the Swarm state through a read-only `socket-proxy` on an internal network; the Docker socket is not mounted into Traefik. Login and registration are rate limited by Traefik.
7. Use unique high-entropy values for all passwords and keys. Use at least 32 random bytes for `JWT_SECRET`.
8. Access tokens are short lived (15 minutes) and are kept in memory only. The refresh token lives in an httpOnly, SameSite=Strict cookie scoped to `/api/auth` (Secure behind HTTPS), is rotated on every use and stored as a SHA-256 hash. Reusing a token revokes every session of that user, and changing or deleting an account revokes its tokens. Keep `JWT_EXPIRATION_MS` low.
9. Set `NEXUS_TLS=true` (see README) or terminate TLS in front of Traefik before exposing the platform. Without TLS the tokens travel in clear text.
10. The Java services run as an unprivileged user and the frontend uses an unprivileged Nginx image. Actuator endpoints are not routed by Traefik; do not publish the service ports.
11. `simulator.properties` holds the data broker password. Keep it out of version control; only `simulator.properties.example` with a placeholder belongs in the repository.
12. Secrets are Docker secrets (see README); `backend/.secrets/` must stay out of version control. Agents authenticate with per-host API keys that are stored as hashes and can be replaced at any time; the key is shown once.
13. Nginx sends a Content-Security-Policy, X-Frame-Options, X-Content-Type-Options, Referrer-Policy and, behind HTTPS, Strict-Transport-Security. Every change made by an administrator is recorded in the audit log.
