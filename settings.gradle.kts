pluginManagement {
    includeBuild("build-logic")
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

rootProject.name = "iridium"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":epub-core")
include(":epub-engine")
include(":epub-native")
include(":app")
include(":core:model")
include(":core:common")
include(":core:testing")
include(":core:test-fakes")
include(":core:designsystem")
include(":core:datastore")
include(":core:database")
include(":core:data")
include(":core:tts")
include(":core:tts-engine")
include(":feature:onboarding:api")
include(":feature:onboarding:impl")
include(":feature:library:impl")
include(":feature:history:impl")
include(":feature:reader:api")
include(":feature:reader:impl")
include(":feature:settings:impl")

// Macrobenchmark harness (measurement only, never shipped).
include(":benchmark")
