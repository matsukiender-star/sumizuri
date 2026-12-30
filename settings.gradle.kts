rootProject.name = "Sumizuri"

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        // The embedded browser's native bindings are published here, and only these.
        maven("https://jogamp.org/deployment/maven") {
            content { includeGroupAndSubgroups("org.jogamp") }
        }
        // Suki: the JPEG XL decoder, built by JitPack from one fixed commit, and only it.
        maven("https://jitpack.io") {
            content { includeGroup("com.github.Traneptora") }
        }
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

include(":app:android", ":app:desktop", ":app:shared", ":app:tv")
// Sync: the part shared by the app and the server, and the server itself.
// Suki: the server stays here with the pairing at home, while Sumizuri keeps its own in the sync repo.
include(":sync:core", ":sync:server")

// The engine that runs the sources, shared with Tsukuri. It is the submodule of the engine repo, or a folder of your own named with -Phashiri or beside this project.
val engine = listOfNotNull(providers.gradleProperty("hashiri").orNull, "engine", "../hashiri")
    .map(::file)
    .firstOrNull { it.resolve("settings.gradle.kts").isFile }
    ?: error(
        "The engine is missing. Run git submodule update --init, or clone https://github.com/Sumizuri/Hashiri beside this folder.",
    )
// The name stays the same whatever the folder is called, as the iPhone build asks for it by name.
includeBuild(engine) { name = "hashiri" }
