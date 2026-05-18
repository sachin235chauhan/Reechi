---
inclusion: always
---

# Reechi project conventions

## Decisions already made (don't relitigate)

- **Backend:** NestJS + Prisma + Postgres + Redis. Firebase only for Auth + FCM.
- **Realtime voice:** Agora SDK for MVP. LiveKit migration is a post-scale choice; keep voice behind a `VoiceEngine` interface.
- **Realtime data:** Plain WebSocket (`@nestjs/platform-ws` on server, Ktor WebSockets on KMP client) + Redis pub/sub for cross-pod fan-out. Not Socket.IO (no first-class KMP client). Not Firebase RTDB.
- **Mobile architecture:** MVIKotlin (state) + Decompose (navigation). Not ViewModel + Voyager.
- **Languages at launch:** English, Hindi, Hinglish (3). Other 9 ship in v1.1.
- **Currencies:** Coins (purchased, spent on gifts) and Diamonds (earned by hosts, withdrawable). Two-currency model.
- **Repo layout:** Monorepo via pnpm workspaces + Turborepo for JS/TS. Gradle for the mobile app.

## Coding rules

### Mobile (Kotlin)
- `domain/` is pure Kotlin. No platform deps. No Ktor. No Android imports.
- `feature:*` modules cannot depend on each other.
- Every feature exposes one `Component` (Decompose) + one `Store` (MVIKotlin) + stateless `@Composable` screens.
- Repository methods return `ReechiResult<T>` from `core:common`. Never throw across the boundary.
- All money math is `Long`. Never `Int`.

### Backend (TypeScript)
- Strict TS — no `any` without an `// intentional:` comment explaining why.
- All money math uses `BigInt`.
- Every coin movement creates a `LedgerEntry` row. Wallet balance is a cache.
- Idempotency: any POST that mutates money requires an `Idempotency-Key` header. Server stores key → response for 24h.
- Validation via `class-validator` DTOs. Controllers do not call repos directly — go through services.
- WS messages use `@reechi/contracts`'s envelope. Never invent ad-hoc shapes.

### Anti-spam baseline
- Global `ThrottlerModule`: 10 req/s, 200 req/min.
- Chat: 1 msg/s/user/room, 30 msgs/min/user/room.
- Gifts: 5/min/user (combo bursts allowed inside that window).
- Reports: 5/day/user.

### Style
- Prefer composition over inheritance.
- Functions over classes when there's no state.
- One concept per file.
- Tests next to code: `Foo.kt` + `FooTest.kt`.

## Commit / PR rules

- Branch name: `feat/<area>/<short-desc>` or `fix/<area>/<short-desc>` or `chore/<short-desc>`.
- Commit subject: imperative, ≤ 70 chars, no trailing period.
- One feature per PR. If you need >500 LOC of net change, split.
- PR description must include: what changed, why, testing notes.

## Don'ts

- Don't add a new third-party dependency without justifying it in the PR description.
- Don't commit `.env*` files (only `.env.example`).
- Don't widen `ReechiResult.Failure` types without updating `ReechiError`.
- Don't bypass the gateway for room state — Postgres is source of truth, Redis is hot cache, period.
