@file:Suppress("UnstableApiUsage")

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    // Local AppKit builds first, so a freshly published version works before JitPack has built it.
    mavenLocal { content { includeGroup("com.github.raghavsatyadev.AppKit") } }
    google()
    mavenCentral()
    maven {
      url = uri("https://jitpack.io")
      content {
        includeGroup("com.github.raghavsatyadev.AppKit")
        // usb-serial-for-android is published on JitPack only.
        includeGroup("com.github.mik3y")
      }
    }
  }
  versionCatalogs {
    create("appkit") { from("com.github.raghavsatyadev.AppKit:catalog:0.2.22") }
  }
}

rootProject.name = "OpenEQ"

include(":shared")
include(":androidApp")
include(":desktopApp")
include(":baselineprofile")
