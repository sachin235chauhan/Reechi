# Reechi - Mobile Architecture

Compose Multiplatform app under `apps/mobile/`. This doc is the entrypoint for
new mobile contributors; it complements `docs/architecture.md` (system-wide).

## 1. Module graph

```
                    +-------------------+
                    |    composeApp     |  <- entrypoint (Android Activity, iOS UIViewController)
                    +---------+---------+
                              |
        +---------------------+---------------------+
        v                     v                     v
+----------------+   +-------------------+   +---------------+
| feature/room   |   | feature/onboarding|   | feature/home  |
+----+-----------+   +---------+---------+   +-------+-------+
     |                         |                     |
     +-----------+-------------+--------+------------+
                 v                      v
        +-----------------+      +-----------------+
        | core/navigation |      | core/designsys. |
        +--------+--------+      +-----------------+
                 |
                 v
+----------------+----------------+
|         domain/* (pure Kotlin)  |
|  auth, user, room, gift, wallet |
+----------------+----------------+
                 |
                 v
+----------------+----------------+
|           data/* (impls)        |  <- Phase 4-5 will fill these
|  auth, room, gift, wallet       |
+----------------+----------------+
                 |
                 v
+----------------+----------------+
|        core/*  (infra)          |
|  network, realtime, voice,      |
|  persistence, common            |
+---------------------------------+
```

Layering rule: `feature` -> `domain` -> `data` -> `core`. `feature` never
imports `data` directly; bindings happen in `composeApp/di/AppModule.kt`.

## 2. Stack

- **Compose Multiplatform 1.7** for Android + iOS UI.
- **Decompose 3.x** for type-safe, KMP-first navigation.
- **Molecule** for Compose-driven MVI presenters that work the same on both
  platforms.
- **Koin 4** for DI (Hilt is Android-only).
- **Ktor 3** for HTTP, **WebSockets** via `ktor-client-websockets`.
- **SQLDelight 2** for local cache, **DataStore** (KMP) for settings + tokens.
- **Coil 3** for images, **Lottie KMP** for gift animations.
- **Agora SDK** for voice, hidden behind a `Voice` `expect class` so we can
  swap to LiveKit / 100ms later without touching UI code.
- **Sentry KMP** for crash reporting, **Kermit** for logs.

## 3. State pattern - MVI via Molecule

Each feature exposes:

- `<Feature>UiState`: data class consumed by Composables.
- `<Feature>Intent`: sealed interface of user actions.
- `<Feature>Effect`: sealed interface of one-shot side effects (snackbars,
  navigation, sound).
- `<Feature>Presenter`: holds a `StateFlow<UiState>` produced by Molecule.

The reducer is a Composable function; we read realtime flows with
`collectAsState()` and produce new state on every recomposition. Side effects
go to a `MutableSharedFlow` consumed by the screen.

See `feature/room/src/commonMain/kotlin/app/reechi/feature/room/RoomPresenter.kt`
for the canonical example.

## 4. Navigation

`core/navigation` defines the `RootComponent` and child component contracts.
Both Android (`MainActivity`) and iOS (`MainViewController.kt`) instantiate
`DefaultRootComponent` and pass it to the shared `ReechiApp` Composable.

Top-level destinations:

```
Splash -> Onboarding -> Main (bottom bar)
                            |
                            +-- modal: Room
                            +-- modal: Payment
```

Room is modal so users can minimise the room to browse home while still
talking - an explicit improvement over WePlay.

## 5. Voice abstraction

`core/voice/Voice.kt` is the only file the UI knows about. Concrete impls
(`AgoraVoiceAndroid`, `AgoraVoiceIos`) are bound by `VoiceFactory` per
platform. Phase 5 will replace `StubVoice` with the real Agora bindings.

## 6. What lands per phase

| Phase | Mobile slice                                                                  |
| ----- | ----------------------------------------------------------------------------- |
| 3     | Module skeleton, design system, navigation graph, RoomPresenter shape.        |
| 4     | Real onboarding (phone OTP -> profile), :data:auth, token storage, DI wiring. |
| 5     | :data:room, real RoomScreen with Agora voice, gift sheet, member sheet.       |
| 6     | :feature:games, server-authoritative quiz first.                              |
| 7     | :feature:wallet + Razorpay top-up, payouts.                                   |
| 8     | Admin web app (separate repo / folder).                                       |
| 9     | Performance, observability, store submissions.                                |

## 7. Build

```bash
cd apps/mobile

# Android
./gradlew :composeApp:installDebug

# iOS - open ./iosApp/iosApp.xcodeproj in Xcode and run on a simulator,
# or use the KMP "Compose iOS" run config in IntelliJ / Fleet.
```

The Xcode project itself will be added in Phase 4 (it requires a generated
`.xcodeproj`). For now, the iOS Swift sources live under
`apps/mobile/iosApp/iosApp/` so we don't lose them.
