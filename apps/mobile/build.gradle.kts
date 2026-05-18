// Root build file. Plugins are declared here with `apply false` and applied
// by individual modules. This keeps version resolution centralised via the
// version catalog (gradle/libs.versions.toml).

plugins {
    alias(libs.plugins.kotlin.multiplatform)   apply false
    alias(libs.plugins.kotlin.android)         apply false
    alias(libs.plugins.kotlin.serialization)   apply false
    alias(libs.plugins.compose)                apply false
    alias(libs.plugins.compose.compiler)       apply false
    alias(libs.plugins.android.application)    apply false
    alias(libs.plugins.android.library)        apply false
    alias(libs.plugins.sqldelight)             apply false
    alias(libs.plugins.ksp)                    apply false
}
