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
