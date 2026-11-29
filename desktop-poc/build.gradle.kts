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

sourceSets {
    named("main") {
        // Reuse exact pure-JVM report document & OOXML .xlsx writer without altering :core:export
        kotlin.srcDir(rootProject.file("core/export/src/main/kotlin"))
        kotlin.srcDir("src/main/kotlin")
        kotlin.exclude(
            "**/PdfAuditReportExporter.kt",
            "**/ReportCacheStorage.kt",
            "**/ExportModuleMarker.kt",
        )
        // Reuse bundled SIL OFL Noto Sans & Noto Sans Tamil TTF fonts from :core:ui resources (read-only)
        resources.srcDir(rootProject.file("core/ui/src/main/res/font"))
    }
}

val skikoOsArch = run {
    val os = System.getProperty("os.name").lowercase()
    val arch = System.getProperty("os.arch").lowercase()
    val osPart = when {
        os.contains("win") -> "windows"
        os.contains("mac") -> "macos"
        else -> "linux"
    }
    val archPart = if (arch.contains("aarch64") || arch.contains("arm64")) "arm64" else "x64"
    "$osPart-$archPart"
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:engine"))

    val skikoVersion = "0.9.22.2"
    implementation("org.jetbrains.skiko:skiko-awt:$skikoVersion")
    runtimeOnly("org.jetbrains.skiko:skiko-awt-runtime-$skikoOsArch:$skikoVersion")
    implementation("org.apache.xmlgraphics:fop:2.10")

    testImplementation(libs.junit5.api)
    testImplementation(libs.junit5.params)
    testRuntimeOnly(libs.junit5.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation("org.apache.pdfbox:pdfbox:2.0.31")
}

tasks.test {
    useJUnitPlatform()
}

