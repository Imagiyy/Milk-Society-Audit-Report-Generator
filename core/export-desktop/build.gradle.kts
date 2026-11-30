import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("java-library")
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
        // Reuse pure-JVM AuditReportDocument, ReportExportModels, and XlsxAuditReportWriter directly
        kotlin.srcDir(rootProject.file("core/export/src/main/kotlin"))
        kotlin.srcDir("src/main/kotlin")
        kotlin.exclude(
            "**/PdfAuditReportExporter.kt",
            "**/ReportCacheStorage.kt",
            "**/ExportModuleMarker.kt",
        )
        // Reuse bundled SIL OFL Noto Sans & Noto Sans Tamil TTF fonts from :core:ui
        resources.srcDir(rootProject.file("core/ui/src/main/res/font"))
    }
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:engine"))
    implementation(libs.fop.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.serialization.json)
    testImplementation("org.apache.pdfbox:pdfbox:2.0.31")
}
