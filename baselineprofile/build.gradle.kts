// Baseline Profile + macrobenchmarks for :androidApp's release build.
// Generate (Gradle Managed Device, what CI runs): ./gradlew :androidApp:generateBaselineProfile
// Generate on an attached emulator instead: set `useConnectedDevices = true` below and ANDROID_SERIAL.
// Measure:  ANDROID_SERIAL=<emulator> ./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
import com.android.build.api.dsl.ManagedVirtualDevice

plugins {
  alias(appkit.plugins.android.test)
  alias(appkit.plugins.baselineprofile)
}

kotlin { jvmToolchain(21) }

android {
  namespace = "${libs.versions.nameSpace.get()}.baselineprofile"
  compileSdk {
    version =
      release(libs.versions.compileSdk.get().toInt()) {
        minorApiLevel = 2
      }
  }
  buildToolsVersion = libs.versions.buildTools.get()

  defaultConfig {
    minSdk = 28
    targetSdk = libs.versions.targetSdk.get().toInt()
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  targetProjectPath = ":androidApp"

  // A rootable AOSP image: macrobenchmark needs it, Google APIs / Play images are not rootable.
  testOptions {
    managedDevices {
      allDevices {
        create<ManagedVirtualDevice>("pixel6Api34") {
          device = "Pixel 6"
          apiLevel = 34
          systemImageSource = "aosp"
        }
      }
    }
  }

  flavorDimensions += "isPlayStoreVersion"
  productFlavors {
    create("Prod") { dimension = "isPlayStoreVersion" }
    create("Dev") { dimension = "isPlayStoreVersion" }
  }
}

// Profiles are generated on the Gradle Managed Device above, so CI needs no attached phone.
baselineProfile {
  useConnectedDevices = false
  managedDevices += "pixel6Api34"
}

dependencies {
  implementation(appkit.androidx.junit)
  implementation(appkit.bundles.benchmark)
}

androidComponents {
  onVariants { v ->
    val loader = v.artifacts.getBuiltArtifactsLoader()
    v.instrumentationRunnerArguments.put("targetAppId", v.testedApks.map { loader.load(it)?.applicationId ?: "" })
  }
}
