# Reechi — System Architecture

> Companion to the README. Source of truth for how things fit together.

## High-level diagram

```
                    Compose Multiplatform Clients
                Android  ·  iOS  ·  Web (Wasm/JS)
                    │           │           │
                    │ HTTPS     │ WSS       │ Voice (UDP/SRTP)
                    ▼           ▼           ▼
              Cloudflare WAF · Cloudflare WS · Agora SD-RTN
                    │           │           (managed)
                    ▼           ▼
                NGINX / Traefik load balancer
                    │           │
              ┌─────▼─────┐ ┌───▼──────────┐
              │ NestJS API│ │ NestJS Gateway│
              │ stateless │ │ Socket.IO +   │
              │   pods    │ │ Redis adapter │
              └──┬─────┬──┘ └───────┬──────┘
                 │     │            │
        ┌────────▼─┐ ┌─▼───────┐ ┌──▼──────┐
        │PostgreSQL│ │  Redis  │ │ BullMQ  │
        │ (primary │ │ presence│ │ workers │
        │ +replica)│ │ leaderbd│ │ (gifts, │
        └──────────┘ │ pubsub  │ │  push)  │
                     └─────────┘ └─────────┘
```

## Why these choices

- **Stateless REST + stateful WS gateway**: lets us scale the API tier
  horizontally and keep the gateway tier sticky-sessioned. Redis pub/sub
  bridges them so any pod can broadcast to any room.
- **Authoritative server for games**: clients send intents (`ROLL_DICE`),
  server validates, computes state, broadcasts. Prevents trivial Ludo/UNO
  cheats.
- **Voice is out-of-band**: Agora handles the SFU; we issue tokens. Removes
  the biggest infra burden from us in the MVP.
- **Postgres + double-entry ledger** for all coin/diamond movement. Wallet
  balances are derived from the ledger; impossible to "lose" money to a race.

## Module dependency rules (mobile)

```
composeApp ──> feature:* ──> domain ──> core:common
                  │            ▲
                  ▼            │
               data:* ─────────┘
```

- `feature:*` modules cannot depend on each other.
- `data:*` cannot depend on `feature:*`.
- `domain` cannot depend on `data:*` or `feature:*` or platform code.

Enforced via Konsist tests in `composeApp` (added in Phase 5).

## Key flows

### Joining a voice room
1. Client `POST /rooms/:id/join` → server returns Agora token + WS URL.
2. Client opens Socket.IO, sends `auth.hello` with JWT.
3. Server replies `room.snapshot` (members, seats, agora channel).
4. Client connects to Agora using the token and channel name.
5. Heartbeat every 30s; idle-disconnect at 90s.

### Sending a gift (idempotent + atomic)
1. Client generates `clientTxnId`, POSTs `/gifts/send` with
   `Idempotency-Key`.
2. Server runs a SERIALIZABLE transaction: debit sender wallet, write
   `LedgerEntry`, credit receiver diamonds, write `GiftTxn`.
3. Server publishes `gift.broadcast` to room channel via Redis.
4. All connected clients animate the gift; combo count increments if same
   sender → same receiver within 4s window.

## Capacity targets

| Metric | MVP | 6-month |
|---|---|---|
| Concurrent users | 1k | 50k |
| Voice rooms | 200 | 5k |
| Messages/s | 500 | 25k |
| API p99 | <300ms | <150ms |
| Voice latency (IN) | <200ms | <120ms |
