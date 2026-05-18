# Reechi

Audio-first social gaming platform: voice rooms, multiplayer mini-games (Ludo,
UNO, Quiz, Truth or Dare), virtual gifting, friends and creator payouts.
Built mobile-first for India.

> Status: early scaffolding. Phase 1 (architecture) and Phase 2 (data model)
> are landed. UI and services follow.

## Stack

| Layer          | Choice                                          |
| -------------- | ----------------------------------------------- |
| Mobile UI      | Compose Multiplatform (Android + iOS)           |
| Admin UI       | React + Tailwind (separate web app)             |
| API            | NestJS (TypeScript, Node 20)                    |
| Realtime       | Socket.IO + Redis adapter                       |
| Voice          | Agora SDK (MVP) / LiveKit or 100ms.live (later) |
| Database       | PostgreSQL 16 + Prisma                          |
| Cache / live   | Redis 7                                         |
| Auth           | Firebase Auth (Google, Apple, Phone OTP)        |
| Push           | FCM                                             |
| Storage / CDN  | Cloudflare R2                                   |
| Payments       | Razorpay (UPI + cards) + RazorpayX (payouts)    |

See `docs/architecture.md` for the full picture and `docs/data-model.md` for
the database design.

## Repository layout

```
Reechi/
├── README.md
├── docs/
│   ├── architecture.md          # System architecture (backend + clients)
│   ├── data-model.md            # Tables, indexes, Redis keys, money rules
│   └── mobile-architecture.md   # Compose Multiplatform module graph + state
├── backend/
│   ├── package.json
│   ├── .env.example
│   └── prisma/
│       ├── schema.prisma
│       ├── seed.sql
│       └── migrations/
│           └── 0001_init/migration.sql
└── apps/
    └── mobile/                  # Compose Multiplatform (Android + iOS)
        ├── settings.gradle.kts
        ├── build.gradle.kts
        ├── gradle/libs.versions.toml
        ├── composeApp/          # entrypoint, navigation host, DI master
        ├── core/                # designsystem, navigation, network, realtime,
        │                        # voice (interface), persistence, common
        ├── domain/              # pure-Kotlin entities + repository contracts
        ├── data/                # repository implementations (Phase 4-5)
        ├── feature/             # screen modules (onboarding, home, room, ...)
        └── iosApp/              # SwiftUI host that mounts MainViewController
```

The React admin (`apps/admin/`) is added in Phase 8.

## Local backend setup (database only, for now)

Prerequisites: Docker, Node 20, `psql`.

```bash
# 1. Start Postgres + Redis locally
docker run -d --name reechi-pg \
  -e POSTGRES_USER=reechi -e POSTGRES_PASSWORD=reechi -e POSTGRES_DB=reechi \
  -p 5432:5432 postgres:16
docker run -d --name reechi-redis -p 6379:6379 redis:7

# 2. Configure env
cd backend
cp .env.example .env
# (defaults work against the docker containers above)

# 3. Install + apply migrations
npm install
npx prisma migrate deploy
npx prisma generate

# 4. Seed reference data
npm run prisma:seed
```

Verify:

```bash
psql "$DATABASE_URL" -c "\dt"
psql "$DATABASE_URL" -c "SELECT code, name_en FROM games_catalog;"
```

## Phase plan

- [x] Phase 1 - Architecture and stack lock
- [x] Phase 2 - Database schema and migrations
- [x] Phase 3 - Compose Multiplatform UI scaffold (screens, navigation, theme)
- [ ] Phase 4 - Auth + onboarding (mobile + backend)
- [ ] Phase 5 - Voice room MVP (rooms, seats, gifts)
- [ ] Phase 6 - First mini-game (Quiz, server-authoritative)
- [ ] Phase 7 - Payments + payouts
- [ ] Phase 8 - Admin dashboard + moderation
- [ ] Phase 9 - Hardening, observability, App Store / Play Store launch

## License

Private. All rights reserved (until a license is chosen).
