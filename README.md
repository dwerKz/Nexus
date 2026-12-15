# Energy Management System

Distributed Systems 2026, Assignment 3 (WebSockets and Load Balancing). The application lets users log in and manage smart energy metering devices. Admins manage users and devices, clients see their devices and their hourly energy consumption.

Assignments 1 and 2 are the base of this project (Authorization, User Management, Device Management and Monitoring microservices, RabbitMQ, Traefik, React frontend, Device Data Simulator). Assignment 3 adds:

- a **WebSocket Microservice** that pushes the overconsumption alerts and the chat messages to the browser in real time (STOMP over WebSocket);
- a **Customer Support Microservice** with a rule-based chatbot (10 rules), an AI assistant used when no rule matches, and a client to administrator chat;
- a **Load Balancing Service**, the only consumer of the data collection queue, which spreads the device readings over several **Monitoring replicas** (consistent hashing, one ingest queue per replica);
- **overconsumption detection** in the Monitoring service, which now also communicates (publishes an alert when the hourly total of a device passes its maximum);
- a **Docker Swarm** deployment (`stack.yaml`) with a specific number of replicas for each new service.

![Deployment diagram](docs/deployment-diagram.png)

The UML deployment diagram is in `docs/deployment-diagram.png` (also `.svg` and the PlantUML source `.puml`).

## Project structure

```text
.
├── backend/
│   ├── stack.yaml
│   ├── .env.example
│   ├── requests.http
│   ├── scripts/                              deploy, remove, dump-databases (.sh and .ps1)
│   ├── Authorization Microservice/
│   ├── User Management Microservice/
│   ├── Device Management Microservice/
│   ├── Monitoring Microservice/              (replicated, now also sends alerts)
│   ├── Load Balancer Service/                (new)
│   ├── WebSocket Microservice/               (new)
│   └── Customer Support Microservice/        (new)
├── device-data-simulator/                    (runs outside Docker, unchanged)
├── frontend/
└── docs/
```

| Service | Replicas | What it does | Storage |
|---|---|---|---|
| Authorization | 1 | register, login, BCrypt hashes, JWT creation and validation (`forwardAuth`) | credentialdb |
| User Management | 1 | CRUD for user profiles, publishes `user.*` events | userdb |
| Device Management | 1 | CRUD for devices and assignment, publishes `device.*`, consumes `user.*` | devicedb |
| **Load Balancing** | 1 | consumes `device.measurements`, forwards every reading to `ingest.k` of the replica chosen by consistent hashing | none |
| **Monitoring & Communication** | 3 | consumes its own `ingest.k` queue, computes hourly totals, publishes the overconsumption alert, serves the daily consumption | monitoringdb (shared) |
| **WebSocket** | 2 | STOMP endpoint `/ws`, pushes alerts and chat messages to the right browser sessions | none |
| **Customer Support** | 1 | chat logic: rules, AI assistant, forwarding to the administrator, conversation history | supportdb |
| Data Collection Broker | 1 | RabbitMQ, readings from the simulator and the ingest queues | none |
| Synchronization / Notification Broker | 1 | RabbitMQ, user and device events, alerts, chat | none |
| Traefik | 1 | reverse proxy / API gateway, `forwardAuth` for every protected request, WebSocket upgrade | none |
| Frontend | 1 | login, admin dashboard with the support chat, client dashboard with alerts and the chat widget | none |

The number of replicas of Monitoring, WebSocket and Customer Support comes from `MONITORING_REPLICAS`, `WEBSOCKET_REPLICAS` and `SUPPORT_REPLICAS` in `.env`.

## How the new parts work

### 1. Readings: Load Balancing Service and Monitoring replicas

```text
Simulator ──▶ [device.measurements] ──▶ Load Balancer ──▶ [ingest.1] ──▶ Monitoring replica 1 ─┐
                                        (consistent        [ingest.2] ──▶ Monitoring replica 2 ─┼──▶ monitoringdb
                                         hashing on        [ingest.3] ──▶ Monitoring replica 3 ─┘
                                         device_id)
```

- The simulator still publishes to the durable queue `device.measurements` of the Data Collection Broker, nothing changed on its side.
- The Load Balancing Service is the **only consumer** of that queue. For every reading it reads the `device_id`, selects a replica and publishes the unchanged message to the queue `ingest.<k>`. It publishes with broker confirmation and acknowledges the original message only after the confirmation, so a reading is not lost if the balancer crashes in the middle. A message without a valid `device_id` is rejected without requeue.
- **Replica selection: consistent hashing.** Every replica owns 160 virtual points on a hash ring (SHA-256 of `replica-<k>#<i>`, first 8 bytes). The reading goes to the first point clockwise from the hash of the device id. Optional weights (`REPLICA_WEIGHTS=1,1,2`) scale the number of points of a replica, which gives a **weighted** distribution with the same algorithm.
- Why hashing and not round robin: all the replicas write in the same database, and the hourly total of a device is a read-modify-write on one row. With consistent hashing **all the readings of a device go to the same replica**, one after the other, so the replicas do not compete for a row and the order of the readings of a device is kept. When the number of replicas changes only about 1/N of the devices move to another queue (the unit test checks that the moved devices go only to the new replica).
- As a second protection the Monitoring service reads the hourly row with a **pessimistic write lock** (`SELECT ... FOR UPDATE`), and `measurements` keeps its unique key on (device, timestamp), so even a device that moves between replicas during a rescale cannot lose an update or be counted twice.
- Every Monitoring replica reads **its own queue**. In Swarm the replica number comes from the service template `INGEST_QUEUE: "ingest.{{.Task.Slot}}"`. A task that is restarted keeps its slot, so it continues with the same queue, and the messages wait in the queue while it restarts.
- The balancer logs the number of readings sent to every queue every 100 messages (`docker service logs -f ems_load-balancer`). Keep the Load Balancing Service at **one replica**, otherwise the order of the readings is not guaranteed.

### 2. Overconsumption alerts: Monitoring, Synchronization Broker, WebSocket, browser

1. After adding a reading to the hourly total, Monitoring compares the total with the `maxConsumption` of the device (the maximum hourly energy). The alert is sent **once**, when the total crosses the maximum (the total before the reading was not above it, the total after is). The next readings of the same hour do not repeat it; a new hour starts again from zero.
2. The alert is published after the database commit to the **fanout exchange** `notifications.exchange` of the Synchronization Broker:

```json
{ "type": "overconsumption", "deviceId": "...", "deviceName": "Smart meter kitchen", "userId": "...",
  "hourStart": "2026-11-10T10:00:00Z", "totalKwh": 0.65, "maxConsumption": 0.5, "occurredAt": "..." }
```

3. Every WebSocket replica has its own exclusive queue bound to the exchange, so **all the replicas receive the alert**, and the one that holds a session of that user pushes it to `/user/queue/notifications`. This is why the WebSocket service can have several replicas without sticky sessions.
4. The client page shows a notification and keeps the alerts of the session in an "Overconsumption alerts" panel. A device that is not assigned to a user does not send alerts.

### 3. Chat: browser, WebSocket, Customer Support

```text
browser ──STOMP /app/chat.send──▶ WebSocket ──▶ [chat.inbound] ──▶ Customer Support ──▶ supportdb
   ▲                                                                   │  rules ▶ AI ▶ administrator
   └── /user/queue/chat, /topic/admin/chat ◀── WebSocket ◀── [chat.events fanout exchange] ◀┘
```

- The WebSocket service only does the transport. It checks who the sender is, builds the message (it never trusts the user id sent by a client) and puts it in the queue `chat.inbound`.
- The Customer Support service stores the message, publishes it as an event (so the sender, the administrators and the other tabs of the user see it) and decides the answer:
  1. If a rule matches, the **rule-based chatbot** answers with the predefined response.
  2. If no rule matches, the message is **forwarded to the AI assistant**. If the assistant is disabled or not available, the bot says that the message was forwarded to an administrator.
  3. Every message of a client is also sent to the administrators (`/topic/admin/chat`) together with the user identifier. An administrator answers from the **Support chat** tab, the answer reaches the user only (`/user/queue/chat`).
- **Active session.** After an administrator wrote in a conversation the bot stays silent for `SUPPORT_HANDOFF_MINUTES` (default 10), so it does not talk over a person.
- The messages are idempotent (the message id is the primary key and the id of a bot answer is derived from it), so a message delivered twice by the broker is stored once and the browser ignores duplicate events.

The 10 rules (first match wins, a message is compared with them in this order):

| Rule | Matches (examples) | Answer |
|---|---|---|
| password | password, forgot, reset, log in | only an administrator changes passwords |
| alerts | alert, notification, overconsumption, limit, maximum | explains the real-time alert and the maximum value |
| consumption | consumption, kWh, chart, history | how to read the chart |
| devices | device, meter, sensor | where the devices are listed |
| price | price, cost, bill, tariff | the app shows kWh, not prices |
| contact | contact, phone, email, admin | every message is also sent to the administrators, who answer in working hours |
| thanks | thanks, thank you | polite answer |
| bye | bye, goodbye | polite answer |
| greeting | hello, hi, good morning | greeting and what the assistant can do |
| help | help, how to, what can you do | list of topics |

Every rule is a list of keywords matched as whole words (a regular expression such as `\b(device|devices|meter)\b`), so a rule is easy to read and to extend. The order matters only when a message contains words of two rules: the more specific rules are first, which is why `hello, I forgot my password` gets the password answer and not the greeting.

**AI assistant.** The service calls any provider that offers the *chat completions* API (Gemini, OpenAI, Mistral, Hugging Face and others) with a short system prompt that limits the answer to three sentences about the system. It is configured only with environment variables and is disabled when `AI_API_KEY` is empty:

| Variable | Default | Meaning |
|---|---|---|
| `AI_API_KEY` | empty | key of the provider |
| `AI_BASE_URL` | `https://generativelanguage.googleapis.com/v1beta/openai` | Gemini. OpenAI: `https://api.openai.com/v1`, Mistral: `https://api.mistral.ai/v1`, Hugging Face: `https://router.huggingface.co/v1` |
| `AI_MODEL` | `gemini-flash-latest` | a model of the provider; model names change, check the provider's list if the call is refused (the reason is logged by the support service) |

### 4. WebSocket protocol

Endpoint: `ws://<host>/ws` (`wss://` behind TLS). Messages use STOMP 1.2 over a plain WebSocket.

| Direction | Destination | Allowed for | Payload |
|---|---|---|---|
| client to server | `/app/chat.send` | CLIENT, ADMIN | `{ "text": "...", "userId": "<conversation, administrators only>" }` |
| server to client | `/user/queue/notifications` | CLIENT | overconsumption alert |
| server to client | `/user/queue/chat` | CLIENT | chat message of its own conversation |
| server to client | `/user/queue/errors` | everyone | `{ "message": "..." }` |
| server to administrators | `/topic/admin/chat` | ADMIN | chat messages of all the conversations |

Security of the WebSocket service:

- The browser cannot set an `Authorization` header on a WebSocket, so the JWT is sent in the STOMP `CONNECT` frame (not in the URL, which would end in access logs). The service verifies the signature, the expiration, the subject and the role with the same `JWT_SECRET` as the Authorization service. A `CONNECT` without a valid token gets a STOMP `ERROR` frame and the session never becomes authenticated, so no subscription or message is accepted from it.
- Every frame is checked after the connection: only the destinations of the table above exist, `SUBSCRIBE` to `/topic/admin/chat` is allowed only for ADMIN, `SEND` is allowed only to `/app/chat.send` (otherwise a client could publish fake messages directly to a topic), and the frames of a session whose token expired are rejected.
- The conversation of a CLIENT is always its own id, whatever the client sends. The Customer Support service checks it again.
- Limits: 8 KB per STOMP message, 1000 characters per chat message.
- The origin is not restricted by default (`WS_ALLOWED_ORIGINS=*`) because the authentication is a bearer token in the first frame and not a cookie, so a malicious page cannot reuse the session of the user. Set the variable to your domain in production.
- Everything is shown by React as text, so a message cannot inject HTML.

## Requirements

- Docker with Docker Compose v2 and Swarm mode (Docker Desktop is enough, at least 6 GB of RAM for Docker: there are about ten Java containers)
- Java 21 or newer and Maven, to build the simulator and to run the services outside Docker
- Node.js 20.19 or newer, only if you run the frontend outside Docker

## Running the project (Docker Swarm)

From the `backend/` folder:

```bash
./scripts/deploy.sh          # Linux, macOS, Git Bash, WSL
.\scripts\deploy.ps1         # Windows PowerShell
```

The script creates `.env` from `.env.example` if it does not exist, runs `docker swarm init` if the node is not part of a swarm yet (set `SWARM_ADVERTISE_ADDR` if Docker asks for an address), builds the images and runs `docker stack deploy`. The same steps by hand:

```bash
cp .env.example .env
set -a; . ./.env; set +a
docker swarm init
docker compose -f stack.yaml build
docker stack deploy --resolve-image never -c stack.yaml ems
```

`docker stack deploy` does not read `.env` and does not build images, that is why the variables are exported first and the images are built with `docker compose build`. The example file works as it is for local testing. Change the passwords and secrets before using it anywhere else; `JWT_SECRET` needs at least 32 characters.

**The first start takes one to three minutes.** Swarm has no `depends_on`: the services that start before their database or broker is ready stop and are restarted by Swarm until they can connect. Check with:

```bash
docker stack services ems          # REPLICAS column: 3/3, 2/2, 1/1 ...
docker stack ps ems --no-trunc     # tasks and their errors
docker service logs -f ems_monitoring-service
docker service logs -f ems_load-balancer
```

Everything is available through Traefik on port 80:

- Frontend: `http://localhost`
- APIs: `http://localhost/api/auth`, `/api/users`, `/api/devices`, `/api/monitoring`, `/api/support`
- WebSocket: `ws://localhost/ws`
- Swagger: `http://localhost/swagger/{auth|users|devices|monitoring|support}/swagger-ui.html`

Directly on the host:

| What | Address | Login |
|---|---|---|
| Data Collection Broker, AMQP (for the simulator) | `localhost:5672` | `DATA_BROKER_USER` / `DATA_BROKER_PASSWORD` |
| Data Collection Broker, management UI | `http://localhost:15672` | same |
| Synchronization Broker, management UI | `http://localhost:15673` | `SYNC_BROKER_USER` / `SYNC_BROKER_PASSWORD` |

The databases and the microservices are only reachable inside the overlay network `energy-network`.

**Changing the number of replicas.** Edit `MONITORING_REPLICAS` (or `WEBSOCKET_REPLICAS`) in `.env` and run the deploy script again. Swarm adds or removes tasks, and the Load Balancing Service is restarted with the new number because it reads the same variable. When you lower the number, the messages still waiting in the queues of the removed replicas (`ingest.4` and so on) are not consumed any more; delete those queues from the management UI once they are empty.

**Stopping.** `./scripts/remove.sh` (or `.\scripts\remove.ps1`) removes the stack and keeps the volumes. `docker volume rm` the `ems_*` volumes to delete the data (do this once if you start from an older database).

**More than one machine.** Join the other machines with `docker swarm join`, push the images to a registry (put the registry in the `image:` names of `stack.yaml` and run `docker compose -f stack.yaml push`) and deploy again. The services that use a volume must stay on the node of that volume, add a placement constraint for them.

### Configuration (`backend/.env`)

| Variable | Meaning |
|---|---|
| `DB_USER`, `*_DB_PASSWORD` | PostgreSQL users and passwords (one database per service, including `supportdb`) |
| `JWT_SECRET`, `JWT_EXPIRATION_MS`, `INTERNAL_API_KEY` | token signing (shared by Authorization and WebSocket) and the key of the internal calls |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD`, `ADMIN_EMAIL` | admin account created on the first start |
| `SYNC_BROKER_*`, `DATA_BROKER_*` | RabbitMQ users and passwords |
| `MONITORING_REPLICAS` | replicas of Monitoring, and number of ingest queues of the Load Balancing Service (default 3) |
| `WEBSOCKET_REPLICAS`, `SUPPORT_REPLICAS` | replicas of the WebSocket and Customer Support services (default 2 and 1) |
| `REPLICA_WEIGHTS` | optional weights of the replicas, for example `1,1,2` (empty = equal) |
| `SUPPORT_HANDOFF_MINUTES` | how long the bot stays silent after an administrator wrote |
| `AI_API_KEY`, `AI_BASE_URL`, `AI_MODEL` | AI assistant, see above |
| `WS_ALLOWED_ORIGINS` | allowed origin patterns of the WebSocket endpoint |
| `JAVA_OPTS` | JVM options of the Java containers (default `-XX:+UseSerialGC -XX:MaxRAMPercentage=70`) |

### Default admin

On the first start an admin account is created from `ADMIN_USERNAME`, `ADMIN_PASSWORD` and `ADMIN_EMAIL`. With the values from `.env.example` you can log in with `admin` / `admin123`. Accounts created from the register page get the CLIENT role. Admins can create more ADMIN or CLIENT users from the Users tab.

## Trying all the new features

1. Open `http://localhost`, log in as `admin` and create a CLIENT user (Users tab), for example `client01`.
2. Create a device with a small maximum, for example `0.5`, and assign it to `client01`. The maximum is compared with the energy (kWh) consumed in one hour. Copy the device id from its card.
3. Open a second browser (or a private window) and log in as `client01`.
4. Build and start the simulator (see below) for that device, with a high speed so an hour passes in a few seconds. Every ten simulated minutes one reading is sent.
5. **Alerts:** when the total of the hour passes the maximum, a notification appears on the client page and the alert is added to the "Overconsumption alerts" panel. Only that user gets it.
6. **Chat with the bot:** on the client page open the chat button (bottom right) and write `hello`, `how do I see my consumption?`, `why did I get an alert?`. These match rules. `what is the capital of France` matches no rule: it goes to the AI assistant, or, with no `AI_API_KEY`, the bot says the message was forwarded to an administrator.
7. **Client to administrator chat:** as admin open the **Support chat** tab. The conversation of `client01` is there with a counter of unread messages. Answer it: the client receives the answer immediately and the bot stays silent while you talk to the user.
8. **Load balancing:** start the simulator with at least six device ids. Look at `docker service logs -f ems_load-balancer` (readings per queue) and at the queues `ingest.1`, `ingest.2`, `ingest.3` in the management UI at `http://localhost:15672`. Each replica of Monitoring logs the devices it processes (`docker service logs ems_monitoring-service`). A device always appears in the same replica.
9. **Self healing:** `docker kill $(docker ps -q -f name=ems_monitoring-service.2)` stops one replica. Swarm starts a new one that continues with `ingest.2`; the readings sent meanwhile wait in the queue.

## Device Data Simulator

Standalone desktop application (Java, Swing) that plays the role of the smart meters. Every interval it generates, for each device id, an energy value that follows a daily pattern (a random base load of the device, lower at night, a small peak in the morning and a bigger one in the evening, a few percent of noise) and sends it as JSON to the Data Collection Broker.

Build (once):

```bash
cd device-data-simulator
mvn package
```

Run the window (broker settings are pre-filled from `simulator.properties` if the file exists, see `simulator.properties.example`):

```bash
java -jar target/device-data-simulator.jar
```

Or without a window (console):

```bash
java -jar target/device-data-simulator.jar --headless \
  --user data --password <DATA_BROKER_PASSWORD> \
  --devices <device-uuid>[,<device-uuid>...]
```

| Option | Default | Meaning |
|---|---|---|
| `--host`, `--port` | `localhost`, `5672` | Data Collection Broker |
| `--user`, `--password` | `guest`, `guest` | use `DATA_BROKER_USER` and `DATA_BROKER_PASSWORD` from `.env` |
| `--devices` | none | ids of the devices (copy them from the device cards in the application) |
| `--interval-minutes` | `10` | simulated time between two readings |
| `--speed` | `1` | `1` = real time, one reading every 10 minutes. `600` = one reading per second |
| `--start` | now | first timestamp, e.g. `2026-11-09T00:00:00Z` to generate history |
| `--stop-at-now` | off | stop when the simulated time reaches the real time |

The message sent to `device.measurements`:

```json
{ "timestamp": "2026-11-10T10:10:00Z", "device_id": "3fa85f64-5717-4562-b3fc-2c963f66afa6", "measurement_value": 0.1234 }
```

`measurement_value` is the energy (kWh) consumed during the 10 minutes.

## Asynchronous communication (from Assignment 2)

| Event (routing key) | Published by | Consumed by | Effect |
|---|---|---|---|
| `user.created` | User Management (create, register, startup) | Device Management | inserts the user id in `known_users` |
| `user.deleted` | User Management | Device Management | removes the user id |
| `device.created`, `device.updated` | Device Management (create, update, assign, unassign, startup) | Monitoring | inserts or updates the device and its owner |
| `device.deleted` | Device Management | Monitoring | removes the device and its consumption data |

All of them go through the topic exchange `sync.exchange` of the Synchronization Broker, with one queue per consumer service (`sync.device-service` gets `user.*`, `sync.monitoring-service` gets `device.*`). Events are published after the database commit, every service declares the whole topology (idempotent), at startup each service republishes what it owns, and queues and messages are durable. With several Monitoring replicas the queue `sync.monitoring-service` is shared by them (each event is taken by one replica, which writes it in the shared database).

Messages on the Synchronization Broker, all of them new in this assignment except the first row:

| Name | Type | Published by | Consumed by |
|---|---|---|---|
| `sync.exchange` | topic exchange | User, Device | Device, Monitoring |
| `notifications.exchange` | fanout exchange | Monitoring replicas | every WebSocket replica |
| `chat.inbound` | durable queue (point-to-point) | WebSocket replicas | Customer Support |
| `chat.events` | fanout exchange | Customer Support | every WebSocket replica |

On the Data Collection Broker: `device.measurements` (consumed only by the Load Balancing Service) and `ingest.1` ... `ingest.N` (one consumer each, a Monitoring replica).

## Monitoring API (`/api/monitoring`)

| Method | Path | Description |
|---|---|---|
| GET | `/consumption?userId=<id>&date=<yyyy-MM-dd>&tz=<zone>&deviceId=<id>` | energy (kWh) of every hour of the day |

`date` defaults to today and `tz` to `UTC` (the frontend sends the time zone of the browser). `deviceId` is optional; without it the devices of the user are summed. A client can only ask for its own `userId` (checked by the gateway); a `deviceId` that does not belong to the user answers 404. With several replicas Traefik balances these REST calls between them; all of them read the same database.

## Support API (`/api/support`)

| Method | Path | Who | Description |
|---|---|---|---|
| GET | `/history?userId=<id>` | CLIENT (own id), ADMIN | the last 200 messages of a conversation, oldest first |
| GET | `/conversations` | ADMIN | all the conversations, newest first, with the last message |

The live messages do not use these endpoints, they arrive through the WebSocket. The history is loaded when the chat or the Support chat tab opens.

## How authorization works

1. The browser sends `POST /api/auth/login` with username and password.
2. The Authorization service checks the password and returns a JWT. The token has the user id as `sub` and the `username` and `role` as claims.
3. The frontend keeps the token in `sessionStorage` and sends it as `Authorization: Bearer <token>` on every REST call, and in the STOMP `CONNECT` frame for the WebSocket.
4. For `/api/users/**`, `/api/devices/**`, `/api/monitoring/**` and `/api/support/**`, Traefik first calls `/auth/validate` on the Authorization service (`forwardAuth`) with the original URI and method.
5. If the token is valid and the role is allowed, the request is forwarded with the headers `X-User-Id` and `X-User-Role`. Otherwise Traefik answers with 401 or 403.

Rules:

- ADMIN can manage users and devices, read the consumption of any user and read every support conversation.
- CLIENT can only call `GET /api/devices?userId=<own id>`, `GET /api/monitoring/consumption?userId=<own id>` and `GET /api/support/history?userId=<own id>`.
- `/api/users/internal/**` and `DELETE /api/devices/assignment/user/{userId}` are blocked for everyone at the gateway. `/api/auth/internal/**` is not routed by Traefik at all.
- `/ws` is not behind `forwardAuth`: the token is validated by the WebSocket service itself.

The frontend also redirects users to the page of their role, but this is only for convenience. The real checks are done by the gateway and the services.

## REST API (Assignments 1 and 2)

All requests and responses use JSON. The file `backend/requests.http` has a ready-made request for each endpoint.

| Service | Method and path | Description |
|---|---|---|
| Authorization (`/api/auth`) | `POST /login`, `POST /register` | log in and get a JWT, create a CLIENT account |
| Users (`/api/users`) | `GET /`, `GET /{id}`, `POST /`, `PUT /{id}`, `DELETE /{id}` | user profiles and credentials (admin) |
| Devices (`/api/devices`) | `GET /` (a client sends its own `userId`), `GET /{id}`, `POST /`, `PUT /{id}`, `PUT /{id}/assign/{userId}`, `DELETE /{id}/assignment`, `DELETE /{id}` | devices and assignments (admin, except the list) |

Device body: `{ "name": "Smart meter kitchen", "maxConsumption": 4.5, "description": "...", "userId": null }`. User body: `{ "username": "client01", "password": "change-me-123", "email": "client01@example.com", "role": "CLIENT" }`.

## Frontend

React, TypeScript, Vite, React Router, Material UI, Recharts and `@stomp/stompjs`. Pages:

- `/login` has the login and register forms
- `/admin` has the users and devices management and the **Support chat** tab (conversations on the left, messages and the reply box on the right, a badge with the unread messages)
- `/client` shows the devices, the historical energy consumption, the **overconsumption alerts** and the **chat button**

To run it outside Docker:

```bash
cd frontend
npm install
npm run dev
```

The dev server proxies `/api` and `/ws` to `http://localhost`, so the backend has to be running.

## Errors and tests

The services return JSON errors from a `@RestControllerAdvice`. Status codes used: 400 for invalid input, 401 for a missing or invalid token, 403 for a role that is not allowed, 404 for something that does not exist, 409 for a duplicate username and 503 when another service is down.

Run the tests inside each service folder (and in `device-data-simulator/`):

```bash
mvn test
```

New tests of this assignment: `ConsistentHashRingTest` (stability, spread, adding a replica, weights), `MeasurementServiceTest` (overconsumption is sent once when the maximum is crossed), `RuleEngineTest`, `SupportServiceTest`, `OpenAiCompatibleAssistantTest`, `SupportControllerTest`, `StompAuthInterceptorTest` (token and destination checks), `ChatControllerTest` and the new gateway cases in `ForwardAuthControllerTest`. The frontend is type-checked and bundled with `npm run build`.

## Database dumps

After adding some data, run this from `backend/`:

```bash
./scripts/dump-databases.sh        # .\scripts\dump-databases.ps1 on Windows
```

It writes `userdb.sql`, `devicedb.sql`, `credentialdb.sql`, `monitoringdb.sql` and `supportdb.sql` to `database-dumps/` (it finds the running containers of the stack). If `DB_USER` is not `postgres`, the script uses the value from your environment.

## Questions about the assignment

### Load balancing

**What and why.** A load balancer distributes the work between several instances of a service so that no instance is overloaded, the throughput grows with the number of instances (horizontal scaling) and the failure of one instance does not stop the system (availability). The balancer must know which instances are alive (health checks) and must choose one for every request or message.

**Strategies.** Round robin (in turn), weighted round robin (stronger instances get more), least connections or least load (load detection, for example the length of a queue), random, IP or key hash, and consistent hashing. Hash based strategies give *affinity*: the same key always reaches the same instance. Consistent hashing places instances and keys on a ring and gives every key to the next instance on the ring, so adding or removing an instance moves only about 1/N of the keys (a plain `hash(key) mod N` would move almost all of them). Virtual nodes make the distribution even.

**Layers.** Traefik is a layer 7 (HTTP) load balancer: it spreads the REST calls and the WebSocket connections over the replicas of a service, and in Swarm the routing mesh and the virtual IP of a service balance at layer 4. The Load Balancing Service of this assignment balances **messages**: it consumes the readings and routes them to a queue per replica. A queue shared by the replicas (competing consumers) would balance automatically, but it would not keep the readings of a device on the same replica.

**Here.** The key is the device id, the algorithm is consistent hashing with virtual nodes and optional weights, and the result is one ingest queue per replica. The affinity is needed because the replicas update the same hourly row of the database. It is paired with a database lock to stay correct while the number of replicas changes. A queue also protects the replicas from bursts (a replica works at its own speed) and keeps the messages while a replica restarts.

### Docker Swarm

**What.** Swarm mode is the orchestrator built in Docker. A set of machines (**nodes**: managers, which keep the cluster state with the Raft protocol, and workers) works as one Docker engine. You describe **services** (an image, a number of replicas, ports, networks, update policy) and Swarm creates and supervises the **tasks** (containers) that run them on the nodes. If a task or a node fails, Swarm starts another task to reach the desired number of replicas (self healing); `docker service scale` or the `replicas` key changes the number, and rolling updates replace tasks gradually.

**Stack.** A stack is a group of services described in one Compose file and deployed with `docker stack deploy -c stack.yaml ems`. Differences from `docker compose up`: images are not built (they must already exist, in a registry when there are several nodes), `container_name` and `depends_on` are ignored, the `deploy:` section (replicas, placement, update and restart policies, labels) is used, the volumes and networks get the stack name as prefix, and `.env` is not read.

**Networking.** An **overlay network** connects the containers of all the nodes. Inside it a service name is resolved to a virtual IP that balances over the tasks of the service. Published ports use the **routing mesh**: every node accepts the connection and forwards it to a task of the service, even if that task runs on another node.

**Templates.** Environment values can contain placeholders such as `{{.Task.Slot}}` (the number 1..N of the task), `{{.Service.Name}}` or `{{.Node.Hostname}}`. Here `INGEST_QUEUE: "ingest.{{.Task.Slot}}"` gives every Monitoring replica its own queue, and a restarted task gets the same slot back.

**In this project.** The `stack.yaml` has the replicas of Monitoring (3), WebSocket (2), Customer Support (1) and of the other services (1), one overlay network `energy-network`, the Traefik Swarm provider (`--providers.swarm`, which reads the Traefik labels from `deploy.labels` and must run on a manager node), volumes for the databases, and health checks for the databases and brokers. As there is no `depends_on`, a service that starts too early exits and Swarm restarts it until the dependency is ready. It replaces the Docker Compose deployment of Assignment 2.

### Sockets and WebSockets

**Sockets.** A socket is the endpoint of a connection between two processes, identified by an IP address, a port and a protocol. With TCP the server `bind`s a port, `listen`s and `accept`s connections, the client `connect`s, and both then `send` and `receive` a reliable ordered stream of bytes. The protocol on top of the bytes (the framing of the messages) is up to the application.

**The problem of HTTP.** HTTP is request-reply: the server cannot send data to the browser on its own. Workarounds: **polling** (a request on a timer, many empty answers, delays), **long polling** (the server keeps the request open until it has data; one new request after every answer, HTTP headers on every message) and **Server-Sent Events** (a one-way stream from the server).

**WebSocket (RFC 6455).** The client starts with an HTTP request that contains `Upgrade: websocket`, `Connection: Upgrade` and a `Sec-WebSocket-Key`; the server answers `101 Switching Protocols` and the same TCP connection continues as a WebSocket: **full-duplex**, **bi-directional**, kept open, with small frames (text, binary, ping, pong, close) instead of full HTTP messages. The server can push data at any moment and the cost per message is low. The URL scheme is `ws://` (or `wss://` over TLS). Because it is only a transport, a **sub-protocol** is used for the meaning of the messages: **STOMP** adds the commands `CONNECT`, `SUBSCRIBE`, `SEND`, `MESSAGE`, destinations and headers, which is what Spring (`@EnableWebSocketMessageBroker`, `@MessageMapping`, `SimpMessagingTemplate`, user destinations) and `@stomp/stompjs` use.

**Here.** The browser opens one WebSocket to `/ws` through Traefik (which passes the upgrade), authenticates with the JWT in the `CONNECT` frame and subscribes to its queues. The server pushes alerts and chat messages without any request from the browser. The server side is stateful (it must know which user is on which connection), so for several replicas the events are broadcast with a fanout exchange and every replica pushes to its own sessions. The client reconnects automatically (5 seconds) and subscribes again, and the chat history is read again from the REST endpoint.

### Security in web applications

- **Authentication and authorization.** Passwords are stored as BCrypt hashes; login gives a signed JWT (HMAC SHA, expiration, role claim); every protected request is validated by the gateway (`forwardAuth`) and the role decides what is allowed. The services check again what they can (defense in depth): the support service reads `X-User-Id` and `X-User-Role`, the WebSocket service validates the token itself and checks every frame.
- **Least privilege and internal calls.** Databases and microservices are not published, only Traefik, the simulator port and the broker UIs are. Calls between services use a secret API key and the `internal` routes are blocked at the gateway.
- **Injection.** JPA and Spring Data use bound parameters, so SQL injection is not possible through the API; request bodies are parsed to typed objects and validated (ids as UUID, length limits).
- **XSS.** React escapes everything it renders and the chat text is shown as plain text. The token is kept in `sessionStorage` (not shared between tabs, removed when the tab closes), which is exposed to XSS, so the escaping matters; a cookie with `HttpOnly` would be the alternative, but then CSRF protection is needed.
- **CSRF and CORS.** The API does not use cookies for authentication, the browser does not send the token by itself, so CSRF does not apply. The frontend and the API have the same origin behind Traefik, so no CORS is needed. For WebSocket the same reasoning applies (cross-site WebSocket hijacking needs cookie authentication); the origin patterns can still be restricted.
- **Secrets.** Passwords, keys and the JWT secret come from environment variables (`.env` is not committed); Swarm secrets would be the next step.
- **Transport.** The lab setup uses HTTP on port 80. In production Traefik terminates TLS (HTTPS, `wss://`), so tokens and messages are encrypted.
- **Availability.** Limits on the size of messages, a bounded number of attempts and the requeue policy protect the services; rate limiting and account lockout are not implemented.

### Lab recap (Docker, CI/CD, indirect communication)

- **Docker vs virtual machines.** A VM runs a complete guest operating system on a hypervisor (strong isolation, heavy). A container is a process (or a group of processes) of the host kernel, isolated with namespaces and cgroups, started from an image that has the files the process needs; it starts fast, uses less memory, and many containers share the host kernel.
- **Image, container, registry.** The `Dockerfile` describes an image (`FROM` a parent image, copy files, run commands, `ENTRYPOINT`); `docker build` creates it, the registry (Docker Hub, GitLab, Azure Container Registry) stores and distributes it, `docker run` or Compose creates the container. Multi-stage builds (as in the Dockerfiles here) build with Maven in one stage and copy only the jar into a small JRE image. Volumes keep the data outside the container, networks connect the containers, environment variables configure them, and `docker compose` or `docker stack` describe all of this in one file.
- **CI/CD.** Continuous integration builds, tests and checks the code at every push (build stage, test stage, code style, package the Docker image); continuous delivery/deployment takes the image from the registry and runs it on the server (Heroku or Azure in the labs, with a local agent that runs the pipeline). Here the same idea is a pipeline that builds the images and runs `docker stack deploy`.
- **Message oriented middleware.** Queues (point-to-point, one consumer for each message) and topics or exchanges (publish-subscribe), persistent and asynchronous communication; polling, long polling and WebSocket for the server to client direction. See the answers in the Assignment 2 sections above.

## Known limitations

- An alert is pushed in real time and is not stored, so a client that is offline when it happens does not see it later. The chat history is stored.
- A real-time chat event can be missed while the browser is reconnecting; the history endpoint repairs it when the chat is opened again.
- The Load Balancing Service is a single instance (Swarm restarts it, and the readings wait in `device.measurements`). Several instances would not keep the order of the readings of a device.
- When the number of Monitoring replicas is lowered, the messages left in the removed ingest queues have to be handled by hand.
- If RabbitMQ is down exactly when a service commits a change, the synchronization event is retried three times and then only logged; the resync at the next start repairs it (a transactional outbox would be the complete solution).
- The chatbot rules use English keywords. TLS and rate limiting are not configured in the lab setup.
