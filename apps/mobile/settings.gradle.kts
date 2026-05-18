rootProject.name = "reechi-mobile"

pluginManagement {
    repositories {
        gradlePluginPortal()
        google {
            content {
                includeGroupByRegex(".*google.*")
                includeGroupByRegex(".*android.*")
            }
        }
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

// Entrypoint
include(":composeApp")

// Core
include(":core:designsystem")
include(":core:common")
include(":core:network")
include(":core:realtime")
include(":core:voice")
include(":core:persistence")
include(":core:navigation")

// Domain (pure Kotlin)
include(":domain:auth")
include(":domain:user")
include(":domain:room")
include(":domain:gift")
include(":domain:wallet")
// Other domain modules (social, chat, game, leaderboard, notifications)
// will be added in their respective phases.

// Data (repository implementations)
include(":data:auth")
include(":data:room")
include(":data:gift")
include(":data:wallet")

// Features
include(":feature:onboarding")
include(":feature:home")
include(":feature:room")
// Other feature modules (games, chat, profile, wallet, leaderboard,
// notifications, settings) will be added in their respective phases.
