import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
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

sourceSets {
    named("main") {
        resources.srcDir(rootProject.file("core/ui/src/main/res/font"))
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:engine"))
    implementation(project(":core:usecases"))
    implementation(project(":core:data-desktop"))
    implementation(project(":core:export-desktop"))

    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
}

compose.desktop {
    application {
        mainClass = "com.mpcs.audit.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb)
            packageName = "MilkSocietyAuditGenerator"
            packageVersion = "1.0.0"
            description = "Tamil Nadu Milk Producers Co-operative Societies Audit Report Generator"
            vendor = "MPCS Audit"
            modules("java.sql", "java.desktop", "java.logging", "java.naming", "java.xml", "jdk.unsupported", "jdk.crypto.ec")
            windows {
                menuGroup = "MPCS Audit"
                upgradeUuid = "b7a1e8f2-3c4d-4e5f-8a9b-1c2d3e4f5a6b"
            }
        }
    }
}

tasks.register<Jar>("fatJar") {
    group = "distribution"
    description = "Assembles a runnable fat JAR for Desktop (Windows/Linux/macOS with Java 17+)"
    archiveBaseName.set("milk-audit-desktop")
    archiveVersion.set("1.0.0")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes["Main-Class"] = "com.mpcs.audit.desktop.MainKt"
    }
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.endsWith("jar") }
            .map { zipTree(it) }
    }) {
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/INDEX.LIST")
    }
}
