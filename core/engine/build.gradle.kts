import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":core:model"))

    testImplementation(libs.junit5.api)
    testImplementation(libs.junit5.params)
    testRuntimeOnly(libs.junit5.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

tasks.register<JavaExec>("generatePostingRulesDoc") {
    group = "documentation"
    description = "Generates posting_rules.md directly from PostingRuleTable"
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.mpcs.audit.core.engine.PostingRulesDocGenerator")
    args(rootProject.file("posting_rules.md").absolutePath)
}

