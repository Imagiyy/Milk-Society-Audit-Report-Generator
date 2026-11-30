pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "MilkSocietyAuditReportGenerator"

include(":app")
include(":core:model")
include(":core:engine")
include(":core:data")
include(":core:export")
include(":core:ui")
include(":feature:society")
include(":feature:opening")
include(":feature:milk")
include(":feature:daybook")
include(":feature:bank")
include(":feature:union")
include(":feature:schedules")
include(":feature:statements")
include(":feature:checks")
include(":feature:report")
include(":desktop-poc")
include(":core:usecases")
include(":core:data-desktop")
include(":core:export-desktop")
include(":desktopApp")
include(":desktopLite")

