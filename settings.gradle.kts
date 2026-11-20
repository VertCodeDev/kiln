pluginManagement {
    repositories {
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        mavenCentral()
        maven("https://repo.opencollab.dev/main/") {
            content {
                includeGroupByRegex("org\\.geysermc.*")
                includeGroupByRegex("org\\.cloudburstmc.*")
            }
        }
    }
}

rootProject.name = "kiln"

include("kiln-core", "kiln-cli", "kiln-geyser")
