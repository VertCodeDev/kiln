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
        maven("https://repo.papermc.io/repository/maven-public/") {
            content {
                includeGroup("io.papermc.paper")
                includeGroup("com.velocitypowered")
                includeGroup("net.md-5")
            }
        }
        maven("https://libraries.minecraft.net/") {
            content {
                includeGroup("com.mojang")
            }
        }
        maven("https://repo.codemc.io/repository/maven-releases/") {
            content {
                includeGroup("com.github.retrooper")
            }
        }
        maven("https://repo.extendedclip.com/content/repositories/placeholderapi/") {
            content {
                includeGroup("me.clip")
            }
        }
        maven("https://repo.opencollab.dev/main/") {
            content {
                includeGroupByRegex("org\\.geysermc.*")
                includeGroupByRegex("org\\.cloudburstmc.*")
            }
        }
    }
}

rootProject.name = "kiln"

// Every module lives in modules/<name> and is the project :<name>.
listOf("core", "cli", "common", "geyser", "paper", "velocity").forEach { name ->
    include(name)
    project(":$name").projectDir = file("modules/$name")
}
