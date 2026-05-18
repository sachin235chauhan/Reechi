# Runbook — Voice Room (Phase 5A)

The Voice Room is the showstopper feature. This document explains how the
parts fit together, how to run it locally, and what to check when something
breaks.

## Components

```
                              ┌────────────────────────┐
   Compose UI                 │ feature:room           │
   (RoomScreen)               │   RoomComponent        │
        │  intents            │   RoomStore (MVI)      │
        ▼                     └─────────┬──────────────┘
   ┌─────────────────┐                 │
   │ data:room       │  WS via         │  voice via
   │  LiveRoomSession│  data:realtime  │  platform:voice
   └─────────────────┘  (RealtimeClient│  (VoiceEngine)
        │                ws://api/ws)  │       │
        ▼                              ▼       ▼
   ┌──────────────────────┐    ┌────────────────────┐
   │ NestJS RealtimeGateway│   │ Agora SD-RTN       │
   │ + RoomService         │   │ (channels = rooms) │
   │ + Redis pub/sub       │   └────────────────────┘
   └──────────────────────┘
```

## Local dev

### Prereqs
- Postgres 14+, Redis 7+ (`docker compose up -d postgres redis`)
- Node 20, pnpm 9
- Agora trial App ID + certificate (free)

### Bootstrap

```bash
cd apps/backend
cp .env.example .env.local         # fill in FIREBASE_*, AGORA_*, JWT_SECRET
pnpm install
pnpm prisma:generate
pnpm prisma migrate dev --name init
pnpm dev                           # http://localhost:3000, ws://localhost:3000/ws
```

### REST smoke test

```bash
# 1. Trade a Firebase ID token for a Reechi JWT
curl -sX POST http://localhost:3000/api/v1/auth/firebase-exchange \
  -H 'Content-Type: application/json' \
  -d '{"firebaseIdToken":"<from-firebase-cli>"}'

# 2. Create a room (use jwt from step 1)
curl -sX POST http://localhost:3000/api/v1/rooms \
  -H "Authorization: Bearer $JWT" \
  -H 'Content-Type: application/json' \
  -d '{"title":"Test","category":"chitchat","language":"hi","maxSeats":8}'

# 3. List live rooms
curl -s http://localhost:3000/api/v1/rooms?language=hi -H "Authorization: Bearer $JWT"
```

### WS smoke test (browser console)

```js
const ws = new WebSocket('ws://localhost:3000/ws');
ws.onmessage = (e) => console.log('<<', e.data);
ws.onopen = () => ws.send(JSON.stringify({ v: 1, t: 'auth.hello', p: { jwt: '<JWT>' } }));
// after auth.ok:
ws.send(JSON.stringify({ v: 1, t: 'room.join', p: { roomId: '<UUID>' } }));
ws.send(JSON.stringify({ v: 1, t: 'chat.send', p: { roomId: '<UUID>', text: 'hi', clientMsgId: 'c-1' } }));
```

You should see `room.snapshot` with the Agora token and channel, then your
own `chat.broadcast` echoed back.

## Failure modes

| Symptom | Likely cause | Fix |
|---|---|---|
| WS closes with code 4401 | JWT expired or invalid signature | Re-run firebase-exchange |
| `room.snapshot` never arrives | room is not live (`isLive=false`) or wrong `roomId` | Check Postgres `rooms` row |
| Chat broadcast not received | not a member of the room | Ensure `room.join` ran first |
| `RATE_LIMITED` on chat | >1 msg/sec or >30 msgs/min | Honest user error or test bot — back off |
| Two pods, joiner doesn't see chat | Redis pub/sub not connected | Check `REDIS_URL` and PSUBSCRIBE state |
| Audio joins channel but no sound | Agora token expired or wrong UID | Each user has a deterministic UID derived from their userId; if you mutate it, generate a fresh token |

## Capacity notes

- Each WS pod handles ~5k concurrent sockets (Node default fd limit raised).
- One Redis subscriber per pod, `PSUBSCRIBE room:*`. Total pub/sub bandwidth
  scales with `rooms × events/s × pods`; budget ~30 MB/s at 50k concurrent.
- Agora channel ≈ 1 room. We allow 4× `maxSeats` audience cap; tweak via
  `FeatureFlag` table.
