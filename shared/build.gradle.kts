import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

plugins {
  alias(appkit.plugins.kotlin.multiplatform)
  alias(appkit.plugins.kotlin.multiplatform.library)
  alias(appkit.plugins.compose.multiplatform)
  alias(appkit.plugins.compose.compiler)
  alias(appkit.plugins.kotlin.serialization)
  alias(appkit.plugins.ksp)
  alias(appkit.plugins.room3)
}

// OpenEqDatabase schema history.
room3 { schemaDirectory("$projectDir/schemas") }

kotlin {
  android {
    namespace = libs.versions.sharedNameSpace.get()
    compileSdk {
      version = release(libs.versions.compileSdk.get().toInt()) { minorApiLevel = 2 }
    }
    minSdk = libs.versions.minSdk.get().toInt()
    androidResources.enable = true
    compilerOptions { jvmTarget.set(JvmTarget.JVM_21) }
  }

  jvm("desktop") { compilerOptions { jvmTarget.set(JvmTarget.JVM_21) } }

  // jvmCommon: code shared by Android and Desktop that needs java.* (files, TLS, streams).
  @OptIn(ExperimentalKotlinGradlePluginApi::class)
  applyDefaultHierarchyTemplate {
    common {
      group("jvmCommon") {
        withJvm()
        withCompilations { it.target.platformType == KotlinPlatformType.androidJvm }
      }
    }
  }

  sourceSets {
    commonMain.dependencies {
      implementation(appkit.bundles.compose.mp)
      implementation(appkit.bundles.lifecycle.mp)
      implementation(appkit.bundles.navigation.mp)
      implementation(appkit.navigationevent.compose)
      implementation(appkit.bundles.kotlin)
      implementation(appkit.kotlinx.collections.immutable)
      implementation(appkit.bundles.multiplatform.settings)
      implementation(appkit.room3.runtime.mp)
      implementation(appkit.appkit.encrypted.database)
      implementation(libs.qrose)
      implementation(libs.kable.core)
      api(appkit.filekit.dialogs)
      implementation(appkit.ktor.client.core)
      implementation(libs.ktor.client.cio)
      api(appkit.bundles.appkit.theme)
      api(appkit.bundles.appkit.ui)
      api(appkit.bundles.appkit.energy)
      api(appkit.bundles.appkit.diagnostics)
      // api: the Android shell binds the GitHub updater (Dev/Git) or the no-op (Prod).
      api(appkit.bundles.appkit.updater.play.clean)
      api(appkit.appkit.onboarding)
    }
    androidMain.dependencies {
      implementation(appkit.androidx.activity.compose)
      implementation(appkit.androidx.core.ktx)
      implementation(appkit.kotlinx.coroutines.android)
      // Android runs the AndroidX Navigation 3 builds; Desktop stays on the JetBrains ports.
      implementation(appkit.bundles.navigation)
      implementation(appkit.lifecycle.viewmodel.navigation3)
      implementation(appkit.androidx.compose.animation)
      implementation(libs.usb.serial.android)
      implementation(libs.mlkit.genai.prompt)
    }
    val desktopMain by getting
    desktopMain.dependencies {
      implementation(appkit.kotlinx.coroutines.swing)
      implementation(libs.hid4java)
      implementation(libs.jserialcomm)
    }
  }

  compilerOptions {
    freeCompilerArgs.add("-Xexpect-actual-classes")
    // AppKit's IconTooltip (TooltipBox) is experimental Material 3 API.
    optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
  }
}

compose.resources {
  publicResClass = false
  packageOfResClass = "io.github.raghavsatyadev.openeq.shared.resources"
}

dependencies {
  add("kspAndroid", appkit.room3.compiler.mp)
  add("kspDesktop", appkit.room3.compiler.mp)
}
