# Reechi - Data Model

Single source of truth: `backend/prisma/migrations/0001_init/migration.sql`.
This document is the human-readable companion.

## 1. Storage tiers

| Tier               | Tech            | Used for                                                                |
| ------------------ | --------------- | ----------------------------------------------------------------------- |
| Durable / OLTP     | PostgreSQL 16   | Users, social graph, room metadata, ledger, payments, audit-grade data. |
| Hot live state     | Redis 7         | Presence, room members, mic seats (mirror), leaderboards, rate limits.  |
| Object storage     | Cloudflare R2   | Avatars, gift Lottie + thumbnails, recordings (if enabled).             |

When a row is "live" (room is currently open, game in progress) we keep both
copies in sync via write-through: server first updates Redis (low-latency
broadcast), then asynchronously persists to Postgres (durable record).

## 2. Domains and tables

### Auth & user
- `users` - profile, status, language, country.
- `user_sessions` - per-device refresh tokens + FCM tokens.
- `interests`, `user_interests` - onboarding tags for room recommendations.

### Social graph
- `follows` - asymmetric (A follows B).
- `friendships` - symmetric, request -> accept (stored with `user_a < user_b`).
- `blocks` - one-directional mute / ban.

### Voice rooms
- `rooms` - metadata, visibility, language, agora channel.
- `room_members` - currently joined users (also mirrored in Redis SET).
- `mic_seats` - seat -> user assignment; authoritative server state.
- `room_bans` - per-room bans, optionally time-limited.

### Chat (partitioned monthly)
- `messages` - room or DM messages, append-only.
- `dm_threads` - DM conversation pairs.

### Games
- `games_catalog` - which games exist, entry costs.
- `games` - one row per match, includes RNG seed for verifiable fairness.
- `game_players` - per-player score / result / coin delta.
- `game_events` - append-only event log; partitioned monthly. Authoritative move-by-move history.

### Economy
- `wallets` - per-user current balances (cached sums of `coin_ledger`).
- `coin_ledger` - append-only, partitioned monthly, source of truth for balances.
- `wallet_idem` - non-partitioned idempotency keys for `wallet_apply()`.
- `gifts_catalog` - gift definitions.
- `gift_transactions` - one row per gift sent.
- `payments` - Razorpay orders + webhook results.
- `payouts` - creator withdrawals via RazorpayX.

### XP & rewards
- `xp_levels`, `user_xp` - level curve and current XP.
- `daily_streaks`, `daily_rewards_config` - login streak ladder.

### Moderation
- `reports`, `moderation_actions`, `otp_attempts`.

### Notifications & admin
- `notifications`, `admins`, `feature_flags`.

## 3. Money rules (non-negotiable)

1. Money lives in `BIGINT paise`, never floats.
2. The **only** way to change a wallet balance is the `wallet_apply()` plpgsql
   function. Direct `UPDATE wallets` is forbidden in app code.
3. Every wallet movement writes one `coin_ledger` row. Balances are recomputable
   from the ledger alone (audit + recovery).
4. Idempotency keys are stored in `wallet_idem` (non-partitioned, true unique
   PK). `wallet_apply()` looks them up before doing anything; webhook retries
   are safe.
5. Gift fan-out happens inside a single SQL transaction, holding row locks via
   `wallet_apply` -> guarantees atomic debit + credit.

## 4. Currency model

| Currency  | Earned via              | Spent on             | Withdrawable |
| --------- | ----------------------- | -------------------- | ------------ |
| coins     | Razorpay top-up, daily rewards, game wins | gift sends, room boosts, game entry | no  |
| diamonds  | receiving gifts         | (creators only) payout in INR        | yes via KYC |

This is the standard Hago/Yalla model. Keeps fraud-prone "buy = withdraw"
loops impossible.

## 5. Redis key map (live state)

| Key                          | Type                | TTL         | Purpose                                  |
| ---------------------------- | ------------------- | ----------- | ---------------------------------------- |
| `presence:{userId}`          | STRING              | 60 s        | Online status, refreshed every 30 s      |
| `room:{roomId}:members`      | SET                 | room-life   | Currently joined user IDs                |
| `room:{roomId}:meta`         | HASH                | room-life   | title, host, seat count, flags           |
| `room:{roomId}:seats`        | HASH                | room-life   | seat_no -> user_id                       |
| `room:{roomId}:msgbuf`       | LIST (capped 50)    | 1 h         | Last N chat messages for late joiners    |
| `lb:gifts:weekly`            | ZSET                | 7 d         | Top creators by diamonds received        |
| `lb:room:{id}:contrib`       | ZSET                | room-life   | Top gifters in this room                 |
| `rl:otp:{phone}`             | STRING (counter)    | 1 h         | OTP rate limit (max 5/hour)              |
| `rl:msg:{userId}:{roomId}`   | STRING              | 10 s        | Anti-spam (max 5 msgs / 10 s)            |
| `otp:{phone}`                | STRING              | 5 min       | Hashed OTP (when not delegating)         |
| `game:{gameId}:state`        | HASH                | game-life   | Active board state for fast resume       |
| `pubsub:room:{id}`           | Pub/Sub             | -           | Cross-pod broadcast channel              |

## 6. Partitioning policy

- `messages`, `coin_ledger`, `game_events` are RANGE-partitioned by month.
- Two partitions are pre-created in `0001_init`. A monthly cron (or `pg_partman`)
  must roll new partitions before the 1st of each month.
- Old partitions older than 12 months can be detached and exported to S3.

## 7. Indexing summary

| Table              | Hot index                                              |
| ------------------ | ------------------------------------------------------ |
| users              | trigram on `username` for search                       |
| follows            | (followee_id) for "who follows me?"                    |
| rooms              | (language, category) WHERE is_live                     |
| messages           | (room_id, created_at DESC), (dm_thread_id, created_at) |
| coin_ledger        | (user_id, created_at DESC)                             |
| gift_transactions  | (receiver_id, created_at DESC)                         |
| notifications      | (user_id, created_at DESC) WHERE read_at IS NULL       |

## 8. Migration roadmap

| Migration | Purpose                                                                |
| --------- | ---------------------------------------------------------------------- |
| 0001_init | Everything in this doc (initial bootstrap).                            |
| 0002_*    | Add full-text search columns and `clans` (reserved for Phase 5).       |
| 0003_*    | RLS policies once auth model is live.                                  |
| 0004_*    | Materialized view for weekly leaderboard fallback.                     |
