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

rootProject.name = "thirty-day-reset"

// Module map and reasons for each split: docs/adr/0010-module-split.md
include(":app")
include(":core:designsystem")
include(":core:data")
include(":core:remote")
include(":blocking:api")
include(":blocking:accessibility")
include(":blocking:usagestats")
include(":unlock")
