# NEXUS Frontend

React, TypeScript, Vite, React Router, Material UI, Recharts and `@stomp/stompjs`.

## Run locally

```bash
npm install
npm run dev
```

The app opens at `http://localhost:5173`. Requests to `/api` and the WebSocket `/ws` are proxied to `http://localhost` (Traefik), so start the backend first.

## Checks

```bash
npm run lint
npm test
npm run build
```

## Run with Docker

The frontend is built and served by Nginx. Start everything from `backend/`:

```bash
./scripts/deploy.sh
```

Then open `http://localhost`.

## Structure

- `src/api.ts` has the types and the `request` helper that adds the JWT, renews it with the refresh token when the server answers 401 and signs the user out when the refresh token is rejected
- `src/hooks/` has `useNexusData` (all dashboard data and actions) and `usePagedList` (paginated alerts and incidents with load more)
- `src/chat.ts` has the chat types and the calls for the support history
- `src/realtime.ts` has the STOMP client and the `useRealtime` hook (JWT in the `CONNECT` frame, automatic reconnect); administrators subscribe to `/topic/nexus` and `/topic/admin/chat`, clients to `/user/queue/chat`
- `src/App.tsx` has the routes and restores the session from the refresh cookie; the access token is kept in memory only
- `src/pages/` has the login and the administration pages
- `src/components/dashboard/` has one component per dashboard tab (overview, hosts, alerts, security events, incidents, rules, maintenance, audit log, users) plus the dialogs for hosts, API keys and rules
- `src/pages/ClientPage.tsx` is the support chat page of CLIENT accounts; analysts get the dashboard in read-only mode
- `src/components/` has the header, the user dialog, the chat widget, the message bubble and the admin support chat
