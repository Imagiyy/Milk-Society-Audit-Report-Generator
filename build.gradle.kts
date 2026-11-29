plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}

// Glossary & bilingual build-time guard tasks are registered here so CI / ./gradlew check
// verifies glossary completeness, values/ vs values-ta/ key parity, and no hardcoded UI text.
apply(from = file("gradle/glossary-codegen.gradle.kts"))

