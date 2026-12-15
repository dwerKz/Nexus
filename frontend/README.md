# Energy Management Frontend

React, TypeScript, Vite, React Router, Material UI, Recharts and `@stomp/stompjs`.

## Run locally

```bash
npm install
npm run dev
```

The app opens at `http://localhost:5173`. Requests to `/api` and the WebSocket `/ws` are proxied to `http://localhost` (Traefik), so start the backend first.

## Run with Docker

The frontend is built and served by Nginx. Start everything from `backend/`:

```bash
./scripts/deploy.sh
```

Then open `http://localhost`.

## Structure

- `src/api.ts` has the types and the `request` helper that adds the JWT
- `src/chat.ts` has the chat and alert types and the calls for the support history
- `src/realtime.ts` has the STOMP client and the `useRealtime` hook (JWT in the `CONNECT` frame, automatic reconnect)
- `src/App.tsx` has the routes (`/login`, `/admin`, `/client`) and keeps the session
- `src/pages/` has the three pages
- `src/components/` has the header, the device card, the dialogs, the consumption chart, the chat widget, the alerts panel and the admin support chat
