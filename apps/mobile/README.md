# Reechi Mobile (Compose Multiplatform)

Targets: **Android · iOS · Web (Wasm)**

## Module structure

```
composeApp/                    Per-platform entry points
core/                          Cross-cutting concerns (designsystem, ui, network, ...)
domain/                        Pure Kotlin: models + use cases + repository interfaces
data/                          Repository implementations (network + local)
feature/                       Self-contained features (onboarding, room, game, ...)
platform/                      Native integrations (voice, push, permissions)
```

## Module dependency rules (enforced via Konsist tests)

- `feature/*` MUST NOT depend on other `feature/*`
- `data/*` MUST NOT depend on `feature/*`
- `domain` MUST NOT depend on `data/*` or `feature/*` or any platform code
- Only `composeApp` knows about all modules (it composes the graph)

## Build (when JDK 17 + Android SDK are available)

```bash
./gradlew :composeApp:assembleDebug          # Android
./gradlew :composeApp:iosSimulatorArm64Test  # iOS
./gradlew :composeApp:jsBrowserDevelopmentRun # Web
```
