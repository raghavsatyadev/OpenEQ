import java.util.Properties

plugins {
  alias(appkit.plugins.android.application)
  alias(appkit.plugins.compose.multiplatform)
  alias(appkit.plugins.compose.compiler)
  alias(appkit.plugins.baselineprofile)
}

kotlin { jvmToolchain(21) }

// One APK per ABI; bundle tasks turn splits off (Play splits the .aab itself).
val enableAbiSplits =
  providers
    .gradleProperty("enableAbiSplits")
    .map { it.toBoolean() }
    .orElse(gradle.startParameter.taskNames.none { it.contains("bundle", ignoreCase = true) })
    .get()

android {
  namespace = libs.versions.nameSpace.get()
  compileSdk { version = release(libs.versions.compileSdk.get().toInt()) { minorApiLevel = 2 } }
  buildToolsVersion = libs.versions.buildTools.get()

  defaultConfig {
    minSdk = libs.versions.minSdk.get().toInt()
    targetSdk = libs.versions.targetSdk.get().toInt()
    versionCode = libs.versions.versionCode.get().toInt()
    versionName = libs.versions.versionName.get()
  }
  splits {
    abi {
      isEnable = enableAbiSplits
      reset()
      if (enableAbiSplits) {
        include("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
        isUniversalApk = false
      }
    }
  }

  flavorDimensions += "isPlayStoreVersion"
  productFlavors {
    // Prod is the clean Google Play build without the self-updater; Git ships on GitHub Releases.
    create("Prod") {
      dimension = "isPlayStoreVersion"
      applicationId = libs.versions.appId.get()
      resValue("string", "app_name", libs.versions.appName.get())
    }
    create("Git") {
      dimension = "isPlayStoreVersion"
      // :baselineprofile only has Prod and Dev; both builds share one profile.
      matchingFallbacks += "Prod"
      applicationId = libs.versions.appId.get()
      resValue("string", "app_name", libs.versions.appName.get())
    }
    create("Dev") {
      dimension = "isPlayStoreVersion"
      applicationId = "${libs.versions.appId.get()}.debug"
      resValue("string", "app_name", "${libs.versions.appName.get()} [D]")
    }
  }
  // Release key lives outside the repo: secret.properties (local) or ~/.gradle/gradle.properties (CI).
  // Without either, release APKs build unsigned.
  val secretProps = Properties().apply {
    val secretFile =
      listOf(rootProject.file("secret.properties"), rootProject.file("../secret.properties"))
        .firstOrNull { it.isFile }
    if (secretFile != null) secretFile.inputStream().use(::load)
  }
  val storeFilePath =
    secretProps.getProperty("storeFile")?.takeIf { it.isNotBlank() }
      ?: providers.gradleProperty("OPENEQ_STORE_FILE").orNull
  if (storeFilePath != null) {
    signingConfigs {
      create("release") {
        storeFile = file(storeFilePath)
        storePassword =
          secretProps.getProperty("storePassword")
            ?: providers.gradleProperty("OPENEQ_STORE_PASSWORD").get()
        keyAlias =
          secretProps.getProperty("keyAlias") ?: providers.gradleProperty("OPENEQ_KEY_ALIAS").get()
        keyPassword =
          secretProps.getProperty("keyPassword")
            ?: providers.gradleProperty("OPENEQ_KEY_PASSWORD").get()
      }
    }
    buildTypes { getByName("release") { signingConfig = signingConfigs.getByName("release") } }
  }
  buildTypes {
    getByName("release") {
      isMinifyEnabled = true
      isShrinkResources = true
      vcsInfo { include = false }
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  androidResources { localeFilters += listOf("en") }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = false
  }
  buildFeatures {
    buildConfig = true
    resValues = true
  }
  packaging {
    resources {
      excludes +=
        listOf(
          "/META-INF/{AL2.0,LGPL2.1,INDEX.LIST}",
          "DebugProbesKt.bin",
          "kotlin-tooling-metadata.json",
          "META-INF/native-image/**",
          "META-INF/third_party_licenses/**",
        )
    }
  }
}

androidComponents {
  beforeVariants { variant ->
    if (
      (variant.flavorName == "Dev" && variant.buildType != "debug") ||
        (variant.flavorName == "Prod" && variant.buildType == "debug") ||
        (variant.flavorName == "Git" && variant.buildType != "release")
    ) {
      variant.enable = false
    }
  }
}

// One profile for every flavor, committed under src/main/generated/baselineProfiles by CI.
baselineProfile {
  automaticGenerationDuringBuild = false
  saveInSrc = true
  mergeIntoMain = true
  dexLayoutOptimization = true
}

dependencies {
  implementation(projects.shared)
  implementation(appkit.androidx.activity.compose)
  implementation(appkit.androidx.core.ktx)
  implementation(appkit.androidx.splashscreen)
  implementation(appkit.androidx.profileinstaller)
  "baselineProfile"(projects.baselineprofile)
  implementation(appkit.bundles.compose.mp)
  implementation(appkit.bundles.lifecycle.mp)
  implementation(appkit.bundles.navigation.mp)
  implementation(appkit.navigationevent.compose)
  implementation(appkit.kotlinx.coroutines.android)
  debugImplementation(appkit.androidx.compose.ui.tooling)
  // Every build type, release included, keeps foundation on the same version as ui (ComposeUiFlags).
  implementation(appkit.androidx.compose.foundation)
  // GitHub self-update installer: Dev and Git flavors only, never Prod.
  "DevImplementation"(appkit.appkit.updater.android.installer)
  "GitImplementation"(appkit.appkit.updater.android.installer)
}
