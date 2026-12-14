// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    // AGP 9 compiles Kotlin itself; declaring the Compose compiler plugin here also pins Kotlin to libs.versions.kotlin.
    alias(libs.plugins.kotlin.compose) apply false
}
