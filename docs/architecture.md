# Reechi - System Architecture

> Audio-first social gaming platform: voice rooms + multiplayer mini-games + virtual gifting,
> tuned for Indian networks and creators.

## 1. High-level diagram

```
┌─────────────────────────────────────────────────────────────────┐
│  CLIENTS  (Compose Multiplatform: Android, iOS, Web-admin)      │
└──────┬─────────────────┬──────────────────┬─────────────────────┘
       │ HTTPS/REST      │ WebSocket (WSS)  │ WebRTC (UDP)
       │                 │                  │
┌──────▼──────┐   ┌──────▼──────┐    ┌──────▼──────────┐
│  Cloudflare │   │  Cloudflare │    │   Agora SFU     │
│  CDN + WAF  │   │  WS Proxy   │    │   (voice-only)  │
└──────┬──────┘   └──────┬──────┘    └──────┬──────────┘
       │                 │                  │
┌──────▼─────────────────▼──────────────────▼──────────┐
│              NestJS API Gateway (stateless, k8s)      │
│  ┌────────┬────────┬────────┬────────┬────────┐       │
│  │ Auth   │ Rooms  │ Games  │ Wallet │ Social │ ...   │
│  └────────┴────────┴────────┴────────┴────────┘       │
└──┬────────┬────────┬────────┬─────────┬──────────────┘
   │        │        │        │         │
┌──▼─────┐ ┌▼────┐ ┌─▼───┐ ┌──▼─┐ ┌─────▼─────────┐
│Postgres│ │Redis│ │ S3  │ │NATS│ │ Firebase Auth │
│        │ │     │ │ R2  │ │    │ │      + FCM    │
└────────┘ └─────┘ └─────┘ └────┘ └───────────────┘
```

## 2. Locked stack

| Layer            | Choice                                    | Why                                                                      |
| ---------------- | ----------------------------------------- | ------------------------------------------------------------------------ |
| Mobile UI        | Compose Multiplatform (Android + iOS)     | Single Kotlin codebase, near-native performance.                         |
| Admin UI         | React + Tailwind (separate app)           | CMP Web is still maturing; admin doesn't need cross-platform.            |
| API              | NestJS (TypeScript, Node 20)              | Strong DI, modules map 1-to-1 to bounded contexts.                       |
| Realtime signal  | Socket.IO + Redis adapter                 | Rooms primitive, multi-pod fan-out, reconnect baked in.                  |
| Voice            | Agora SDK (MVP) / 100ms.live or LiveKit later | Lowest India latency, pay-per-minute, swap-friendly via Voice interface. |
| RDBMS            | PostgreSQL 16                             | ACID for money + ledger, JSONB where flexibility matters.                |
| ORM              | Prisma                                    | Cleanest TS DX; raw SQL escape hatch for partitioning + plpgsql.         |
| Cache / live     | Redis 7 (cluster)                         | Presence, room state, leaderboards (ZSET), rate limits, pub/sub.         |
| Auth             | Firebase Auth (Google, Apple, Phone OTP)  | Free OTP up to 10k/mo in India, mature SDKs.                             |
| Push             | FCM (covers iOS via APNs bridge)          | Free, reliable.                                                          |
| Storage / CDN    | Cloudflare R2                             | S3-compatible, no egress fees.                                           |
| Payments         | Razorpay (UPI + cards + RazorpayX)        | Best Indian DX, payouts via RazorpayX for creator withdrawals.           |
| Queue            | NATS JetStream (post-MVP)                 | Light, fast, simpler than Kafka for our volume.                          |
| Observability    | Sentry + BetterStack + OpenTelemetry      | Errors + uptime + traces.                                                |

## 3. Service modules (NestJS)

```
backend/src/
├── modules/
│   ├── auth/          # Firebase verify, JWT mint, refresh, sessions
│   ├── users/         # profile, interests, search
│   ├── social/        # follows, friends, blocks
│   ├── rooms/         # create, join, seats, roles
│   ├── chat/          # room messages + DMs
│   ├── games/         # catalog + match orchestration (server-authoritative)
│   ├── wallet/        # coins/diamonds, ledger
│   ├── gifts/         # send/receive, animations dispatch
│   ├── payments/      # Razorpay orders + webhooks
│   ├── payouts/       # creator withdrawals (RazorpayX)
│   ├── leaderboards/  # XP, gifts, rooms (Redis ZSETs)
│   ├── rewards/       # daily streaks, quests
│   ├── notifications/ # in-app + FCM
│   ├── moderation/    # reports, bans, mutes, AI hooks
│   └── admin/         # protected admin APIs
├── realtime/
│   ├── gateway.ts     # Socket.IO entrypoint
│   ├── rooms.gateway.ts
│   ├── chat.gateway.ts
│   └── games.gateway.ts
├── voice/
│   ├── voice.service.ts      # interface
│   ├── agora.provider.ts     # MVP impl
│   └── livekit.provider.ts   # later
├── infra/
│   ├── prisma.service.ts
│   ├── redis.service.ts
│   ├── s3.service.ts
│   └── firebase.service.ts
└── common/            # guards, pipes, filters, decorators
```

## 4. Realtime flow - "user joins room"

1. Client calls `POST /rooms/:id/join` (REST). Server validates ban list / capacity, writes `room_members`, returns:
   - `wsUrl` (Socket.IO endpoint)
   - `agoraToken`, `agoraChannel`, `agoraUid`
2. Client opens WS, emits `room:subscribe { roomId }`.
3. Server adds socket to Socket.IO room, fetches `room:{id}:meta`, `room:{id}:seats`, last 50 messages from `room:{id}:msgbuf` (Redis). Emits `room:state` snapshot.
4. Server broadcasts `member:joined` to other sockets in the room.
5. Client joins Agora channel using token; voice flows P2P-via-SFU, never through our API.
6. Mic seat ops (`seat:request`, `seat:assign`, `seat:mute`) flow over WS; server is authoritative, persists to `mic_seats` (write-behind).

## 5. Server-authoritative games

- Every move sent over WS as `game:action { gameId, type, payload, clientSeq }`.
- Server reducer applies the action against in-memory state in Redis (`game:{id}:state`), persists an immutable row in `game_events`, broadcasts `game:event` to all players.
- RNG (dice, card shuffle) is generated server-side from `seed = HMAC(server_secret, gameId)`. Seed is revealed at game end, allowing players to verify fairness.
- Disconnect handling: 30 s grace; if player doesn't reconnect, action is auto-played by AI (timeout move) and broadcast as such.

## 6. Money path (gift send example)

```
User A taps "Send Rose" in room R to user B.
   ↓ WS: gift:send { giftCode:'rose', toUserId:B, roomId:R }
NestJS ChatGateway → GiftsService.send()
   ↓ DB tx (single SQL transaction):
       wallet_apply(A, -10, 0,   'gift_send', 'gift', txId, idem)
       wallet_apply(B,   0,+5,   'gift_recv', 'gift', txId, idem)
       INSERT gift_transactions(...)
       INSERT messages(type='gift', payload={giftCode:'rose'})
   ↓ Broadcast `gift:played` to room (all sockets)
   ↓ Update Redis ZSETs: lb:gifts:weekly, lb:room:R:contrib
Client receives event → renders Lottie animation, updates wallet badge.
```

The `wallet_apply()` plpgsql function (see migration) is the **only** way to move
balances. Idempotency keys make webhook retries safe.

## 7. Anti-cheat and abuse controls

- **Server-authoritative state** for all games (no client-trusted scores).
- **Rate limits** in Redis: messages, OTP, gift sends, follow ops.
- **Verifiable RNG** for Ludo dice / UNO shuffles (seed reveal at end).
- **AI voice moderation** (post-MVP): on-device Whisper-tiny on the client, abuse score reported to server; server escalates if confidence > 0.8 across multiple users.
- **Shadow ban** for spammers: messages accepted but dropped before fan-out.

## 8. India optimizations

- Default Opus codec at 24 kbps, auto-step-down to 12 kbps when RTT > 300 ms.
- Low-data mode: no Lottie, text-only chat, smaller avatars.
- 9 languages from day 1 (en, hi, ta, te, bn, mr, gu, kn, ml).
- UPI Intent flow for Razorpay (one-tap to GPay/PhonePe/Paytm).
- APK budget under 25 MB via on-demand asset modules for gift packs.
- Aadhaar-friendly KYC for creator payouts via RazorpayX.

## 9. MVP cost (rough, monthly, 1k DAU @ 30 min/day)

| Item                       | USD / month |
| -------------------------- | -----------:|
| Hetzner CCX23 x 2 (NestJS) |          60 |
| Managed Postgres           |          40 |
| Redis (Upstash)            |          25 |
| Agora voice (~900k min)    |         890 |
| Cloudflare Pro             |          20 |
| R2 storage + egress        |          10 |
| Firebase Auth + FCM        |           0 |
| Razorpay                   |   2% of GMV |
| Sentry + BetterStack       |          30 |
| **Total**                  |     **~1,075** |

Voice is ~80% of cost. Negotiate Agora bulk rate, or migrate hot rooms to
self-hosted LiveKit, the moment we cross 50k DAU.
