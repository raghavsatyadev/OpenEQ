import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
  alias(appkit.plugins.kotlin.jvm)
  alias(appkit.plugins.compose.multiplatform)
  alias(appkit.plugins.compose.compiler)
  alias(appkit.plugins.kotlin.serialization)
}

kotlin { jvmToolchain(21) }

dependencies {
  implementation(projects.shared)
  implementation(compose.desktop.currentOs)
  implementation(appkit.bundles.compose.mp)
  implementation(appkit.bundles.lifecycle.mp)
  implementation(appkit.bundles.navigation.mp)
  implementation(appkit.navigationevent.compose)
  implementation(appkit.kotlinx.coroutines.swing)
  implementation(appkit.jna.platform)
  implementation(appkit.bundles.appkit.desktop)
}

// -PappVariant=dev builds "OpenEQ [D]" side by side with the prod install.
val isDevVariant = providers.gradleProperty("appVariant").orNull.equals("dev", ignoreCase = true)

compose.desktop {
  application {
    mainClass = "io.github.raghavsatyadev.openeq.desktop.MainKt"
    // `packageReleaseMsi`: ProGuard only shrinks. No optimization (JVM 21+ VerifyError) and no
    // obfuscation (libraries load classes by name; see proguard-rules.pro).
    buildTypes.release.proguard {
      version.set("7.10.0")
      configurationFiles.from(project.file("proguard-rules.pro"))
      obfuscate.set(false)
      optimize.set(false)
    }
    jvmArgs += listOf("-Dopeneq.variant=${if (isDevVariant) "dev" else "prod"}")
    // jSerialComm replaces its extracted read-only library while it looks for the right CPU type.
    // Java 25 refuses that on Windows without this flag, and serial ports stay unavailable.
    jvmArgs += "-Djdk.io.File.allowDeleteReadOnlyFiles=true"
    nativeDistributions {
      targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Dmg, TargetFormat.Deb)
      packageName = if (isDevVariant) "OpenEQ [D]" else "OpenEQ"
      // MSI needs MAJOR > 0, so the desktop installer has its own version line.
      packageVersion = libs.versions.desktopPackageVersion.get()
      // java.management: the startup-time log (AppKit StartupLog).
      modules("java.management")
      macOS {
        bundleID =
          if (isDevVariant) "${libs.versions.appId.get()}.debug" else libs.versions.appId.get()
      }
      linux {
        packageName = if (isDevVariant) "openeq-debug" else "openeq"
        iconFile.set(project.file("icons/app.png"))
      }
      windows {
        menuGroup = if (isDevVariant) "OpenEQ [D]" else "OpenEQ"
        shortcut = true
        perUserInstall = true
        iconFile.set(project.file("icons/app.ico"))
        upgradeUuid =
          if (isDevVariant) "c73cc977-9bdf-4674-bac8-3082f72c6595"
          else "e142e07d-4f84-4239-be51-ec2e914ac93d"
      }
    }
  }
}

/**
 * ProGuard cannot read the Kotlin 2.5 stdlib's metadata yet. It only reads metadata when
 * `kotlin.Metadata` is kept, and Compose's default rules keep all of `kotlin.**`, so the release
 * build uses a copy of those rules without it.
 */
val composeRulesWithoutMetadata by tasks.registering {
  val unpacked =
    tasks.named("unpackDefaultComposeDesktopJvmApplicationResources").map {
      it.outputs.files.asFileTree.matching { include("**/default-compose-desktop-rules.pro") }
    }
  val out = layout.buildDirectory.file("compose/proguard/compose-rules.pro")
  inputs.files(unpacked)
  outputs.file(out)
  doLast {
    val original = unpacked.get().singleFile
    val text = original.readText()
    val keepKotlin = "-keep class kotlin.** { *; }"
    check(keepKotlin in text) { "Compose's ProGuard rules changed: recheck $original" }
    out.get().asFile.writeText(text.replace(keepKotlin, "-keep class !kotlin.Metadata,kotlin.** { *; }"))
  }
}

/**
 * Embeds the single app version (`versionName`) so Gradle `run` and packaged builds report the same
 * version as Android, while the MSI keeps its separate `desktopPackageVersion` (>= 1.1.1).
 */
val generateAppVersion by tasks.registering {
  val version = libs.versions.versionName
  val outDir = layout.buildDirectory.dir("generated/version/main/resources")
  inputs.property("version", version)
  outputs.dir(outDir)
  doLast {
    val dir = outDir.get().asFile
    dir.mkdirs()
    dir.resolve("openeq-version.txt").writeText(version.get())
  }
}

sourceSets.main { resources.srcDir(generateAppVersion) }

// After the Compose plugin, which sets its own rules file in afterEvaluate.
afterEvaluate {
  tasks.withType<org.jetbrains.compose.desktop.application.tasks.AbstractProguardTask>().configureEach {
    defaultComposeRulesFile.set(composeRulesWithoutMetadata.map { RegularFile { it.outputs.files.singleFile } })
  }
}

apply(from = "msi-ui.gradle.kts")
