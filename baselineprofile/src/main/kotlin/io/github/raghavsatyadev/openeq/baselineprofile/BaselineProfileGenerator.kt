package io.github.raghavsatyadev.openeq.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Writes androidApp/src/main/generated/baselineProfiles via generateBaselineProfile.
 * One startup profile (cold start, intro) plus three critical user journeys. Nothing here
 * touches a DAC: every journey only navigates and scrolls.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
  @get:Rule val rule = BaselineProfileRule()

  /** Startup profile: cold start on onboarding, then the skip into Studio. */
  @Test
  fun startup() =
    rule.collect(packageName = targetPackage, includeInStartupProfile = true, maxIterations = 1, stableIterations = 1) {
      coldStart()
      skipOnboardingIfShown()
    }

  @Test
  fun studioScroll() = journey { studioScrollJourney() }

  @Test
  fun library() = journey { libraryJourney() }

  @Test
  fun devicesAndSettings() = journey { devicesAndSettingsJourney() }

  private fun journey(block: MacrobenchmarkScope.() -> Unit) =
    rule.collect(packageName = targetPackage, includeInStartupProfile = false, maxIterations = 1, stableIterations = 1) {
      coldStart()
      skipOnboardingIfShown()
      block()
    }
}
