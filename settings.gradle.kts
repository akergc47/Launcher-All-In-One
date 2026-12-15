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

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "Nuvio"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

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
        // AIO › Música: NewPipeExtractor (YouTube Music) solo se publica en JitPack
        maven("https://jitpack.io") {
            mavenContent { includeGroup("com.github.TeamNewPipe") }
        }
    }
}

include(":composeApp")
include(":aio")
include(":androidApp")
include(":desktopSentry")
// AIO: «-Paio.fuentesWindows=true» compila en Linux el código de Windows (solo para revisar que compile).
val aioFuentesWindows = providers.gradleProperty("aio.fuentesWindows").orNull == "true"
if (!System.getProperty("os.name").contains("win", ignoreCase = true) && !aioFuentesWindows) {
    include(":composeMediaPlayer")
    project(":composeMediaPlayer").projectDir = file("vendor/compose-media-player/mediaplayer")
}
include(":baselineprofile")
