// Plugin and library versions live in gradle/libs.versions.toml.
buildscript {
    dependencies {
        // AGP 9 bundles Kotlin 2.2; this pins the newer compiler current kotlinx libraries need.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.navigation.safeargs) apply false
}
