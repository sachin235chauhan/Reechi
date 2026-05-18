rootProject.name = "reechi-mobile"

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":composeApp")

// Core modules
include(":core:designsystem")
include(":core:common")
include(":core:ui")
include(":core:network")
include(":core:localization")
include(":core:analytics")

// Domain (pure Kotlin)
include(":domain")

// Data modules
include(":data:auth")
include(":data:user")
include(":data:room")
include(":data:chat")
include(":data:gift")
include(":data:game")
include(":data:wallet")
include(":data:realtime")

// Feature modules
include(":feature:onboarding")
include(":feature:home")
include(":feature:room")
include(":feature:game")
include(":feature:chat")
include(":feature:profile")
include(":feature:friends")
include(":feature:wallet")
include(":feature:leaderboard")
include(":feature:notifications")
include(":feature:settings")

// Platform integrations
include(":platform:voice")
include(":platform:push")
include(":platform:permissions")
