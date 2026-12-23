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

rootProject.name = "LyiriChord"

include(":app")
include(":core:designsystem")
include(":core:audio")
include(":core:tuner")
include(":core:database")
include(":core:network")
include(":feature:home")
include(":feature:browse")
include(":feature:library")
include(":feature:submit")
include(":feature:player")
include(":feature:tuner")
