import java.io.File
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}

// Glossary & bilingual build-time guard tasks
apply(from = file("gradle/glossary-codegen.gradle.kts"))

// Apply shared Compose stability rules across all Android, feature, core:ui, and Desktop Compose modules.
val sharedComposeStabilityFile = rootProject.layout.projectDirectory.file("compose_stability.conf")
subprojects {
    plugins.withId("org.jetbrains.kotlin.plugin.compose") {
        extensions.configure<ComposeCompilerGradlePluginExtension> {
            stabilityConfigurationFiles.add(sharedComposeStabilityFile)
        }
    }
}

// Reproducible toolchain fallback: if Gradle is launched from a headless JRE without javac,
// automatically select a matching full JDK via Gradle Java Toolchains (no manual JAVA_HOME needed).
val launcherHasJavac = File(System.getProperty("java.home"), "bin/javac").exists() ||
    File(System.getProperty("java.home"), "bin/javac.exe").exists()

if (!launcherHasJavac) {
    val activeFeatureVersion = Runtime.version().feature()
    subprojects {
        plugins.withId("java-base") {
            val toolchainService = extensions.getByType<JavaToolchainService>()
            extensions.configure<JavaPluginExtension> {
                toolchain {
                    languageVersion.set(JavaLanguageVersion.of(activeFeatureVersion))
                }
            }
            tasks.withType<JavaCompile>().configureEach {
                javaCompiler.set(
                    toolchainService.compilerFor {
                        languageVersion.set(JavaLanguageVersion.of(activeFeatureVersion))
                    },
                )
            }
        }
        plugins.withId("com.android.base") {
            val toolchainService = extensions.getByType<JavaToolchainService>()
            extensions.configure<JavaPluginExtension> {
                toolchain {
                    languageVersion.set(JavaLanguageVersion.of(activeFeatureVersion))
                }
            }
            tasks.withType<JavaCompile>().configureEach {
                javaCompiler.set(
                    toolchainService.compilerFor {
                        languageVersion.set(JavaLanguageVersion.of(activeFeatureVersion))
                    },
                )
            }
        }
    }
}
