# Reechi

A social voice + games platform for India. Compose Multiplatform on the
client, NestJS on the server, Agora for voice, Razorpay for payments.

> **Status:** scaffolding (Phase 4 of the build plan). Skeleton only — feature
> code is wired in Phase 5.

---

## What this repo is

| Path | What lives there |
|---|---|
| `apps/mobile/` | Compose Multiplatform app (Android · iOS · Web) |
| `apps/backend/` | NestJS API + Socket.IO gateway + workers |
| `apps/admin/` | Refine.dev admin panel (added in Phase 6) |
| `packages/contracts/` | OpenAPI + WS protocol — single source of truth |
| `infra/` | Dockerfiles, Terraform, Helm charts |
| `docs/` | Architecture notes and runbooks |
| `.kiro/steering/` | Project conventions enforced across PRs |

Differentiators we're committing to:
1. **Regional-first UX** — Hindi + English + Hinglish at launch, 9 more in v1.1
2. **Spatial / proximity voice** inside game rooms
3. **Squad Battles** — team-vs-team rooms with shared XP pool
4. **Data Saver Mode** — designed for 2G/3G fallbacks

See `docs/architecture.md` for the full system design.

## Quick start

```bash
pnpm install                # install all workspace deps
pnpm --filter @reechi/backend dev   # start NestJS in watch mode
```

For the mobile app you need JDK 17 + Android SDK + (optional) Xcode:

```bash
cd apps/mobile
./gradlew :composeApp:assembleDebug                 # Android
./gradlew :composeApp:iosSimulatorArm64Test         # iOS simulator
./gradlew :composeApp:wasmJsBrowserDevelopmentRun   # Web (Wasm)
```

## Tech stack

- **Client:** Kotlin Multiplatform · Compose Multiplatform · Decompose · MVIKotlin · Ktor · SQLDelight · Koin
- **Backend:** NestJS · Prisma · PostgreSQL · Redis · Socket.IO · BullMQ
- **Realtime voice:** Agora SDK (MVP) → LiveKit (post-scale)
- **Auth/Push:** Firebase Auth + FCM
- **Payments:** Razorpay (UPI + cards)

## Module rules (mobile)

Enforced by Konsist tests (added in Phase 5):

- `feature/*` MUST NOT depend on other `feature/*`
- `data/*` MUST NOT depend on `feature/*`
- `domain/*` MUST NOT depend on `data/*`, `feature/*`, or any platform module

## Roadmap

| Phase | Status |
|---|---|
| 1. Architecture | Done |
| 2. Database schema | Done |
| 3. UI structure & nav | Done |
| 4. Skeleton scaffold | Done (this commit) |
| 5. Voice room vertical slice | Next |
| 6. Games + admin | Pending |

## License

Proprietary. Do not redistribute.
