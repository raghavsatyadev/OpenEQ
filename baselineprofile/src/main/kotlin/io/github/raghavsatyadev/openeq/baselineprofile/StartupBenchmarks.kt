package io.github.raghavsatyadev.openeq.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start (StartupTimingMetric) with and without the profile, and frame time (FrameTimingMetric)
 * for the three profiled journeys.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmarks {
  @get:Rule val rule = MacrobenchmarkRule()

  @Test fun startupNoCompilation() = startup(CompilationMode.None())

  @Test fun startupBaselineProfile() = startup(CompilationMode.Partial(BaselineProfileMode.Require))

  @Test fun studioFrames() = frames { studioScrollJourney() }

  @Test fun libraryFrames() = frames { libraryJourney() }

  @Test fun devicesAndSettingsFrames() = frames { devicesAndSettingsJourney() }

  private fun frames(journey: MacrobenchmarkScope.() -> Unit) =
    rule.measureRepeated(
      packageName = targetPackage,
      metrics = listOf(StartupTimingMetric(), FrameTimingMetric()),
      compilationMode = CompilationMode.Partial(BaselineProfileMode.UseIfAvailable),
      iterations = 5,
      startupMode = StartupMode.COLD,
      setupBlock = { pressHome() },
    ) {
      coldStart()
      skipOnboardingIfShown()
      journey()
    }

  private fun startup(mode: CompilationMode) =
    rule.measureRepeated(
      packageName = targetPackage,
      metrics = listOf(StartupTimingMetric()),
      compilationMode = mode,
      iterations = 8,
      startupMode = StartupMode.COLD,
      setupBlock = { pressHome() },
    ) {
      coldStart()
    }
}
