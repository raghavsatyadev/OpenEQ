plugins {
  alias(appkit.plugins.android.application) apply false
  alias(appkit.plugins.android.test) apply false
  alias(appkit.plugins.baselineprofile) apply false
  alias(appkit.plugins.kotlin.multiplatform) apply false
  alias(appkit.plugins.kotlin.jvm) apply false
  alias(appkit.plugins.kotlin.multiplatform.library) apply false
  alias(appkit.plugins.compose.multiplatform) apply false
  alias(appkit.plugins.compose.compiler) apply false
  alias(appkit.plugins.kotlin.serialization) apply false
  alias(appkit.plugins.ksp) apply false
  alias(appkit.plugins.room3) apply false
}

// Android only: every androidx.compose artifact stays on the version of androidx.compose.ui. A newer
// foundation with an older ui crashes release builds with NoClassDefFoundError: ComposeUiFlags.
// Desktop configurations are not touched and stay on the Compose Multiplatform version.
val composeUi: String = appkit.versions.compose.ui.get()
val alignedComposeGroups =
  setOf(
    "androidx.compose.animation",
    "androidx.compose.foundation",
    "androidx.compose.runtime",
    "androidx.compose.ui",
  )

fun Configuration.alignAndroidCompose() =
  resolutionStrategy.eachDependency {
    val ripple =
      requested.group == "androidx.compose.material" && requested.name.startsWith("material-ripple")
    if (requested.group in alignedComposeGroups || ripple) {
      useVersion(composeUi)
      because("one androidx Compose version on Android")
    }
  }

subprojects {
  plugins.withId("com.android.application") {
    configurations.configureEach { alignAndroidCompose() }
  }
  plugins.withId("com.android.kotlin.multiplatform.library") {
    configurations
      .matching { it.name.startsWith("android", ignoreCase = true) }
      .configureEach { alignAndroidCompose() }
  }
}
