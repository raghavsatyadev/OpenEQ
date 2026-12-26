package io.github.raghavsatyadev.openeq.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.appkit.onboarding.DeviceLinkGraphic
import io.github.raghavsatyadev.appkit.onboarding.OnboardingAnswers
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowScaffold
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowState
import io.github.raghavsatyadev.appkit.onboarding.OnboardingJourneyGraph
import io.github.raghavsatyadev.appkit.onboarding.OnboardingMedia
import io.github.raghavsatyadev.appkit.onboarding.OnboardingOption
import io.github.raghavsatyadev.appkit.onboarding.OnboardingStep
import io.github.raghavsatyadev.appkit.onboarding.ShieldPulseGraphic
import io.github.raghavsatyadev.appkit.onboarding.WaveMotionGraphic
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeToggleButton
import io.github.raghavsatyadev.openeq.data.ExperienceLevel
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview
import io.github.raghavsatyadev.openeq.ui.theme.openEqAmbientWash

private const val LEVEL_STEP = "experience"

/** 4-step Material 3 Expressive onboarding powered by AppKit's [OnboardingFlowScaffold]. */
@Composable
fun OpenEqOnboardingScreen(
  theme: AppThemeMode,
  onThemeChange: (AppThemeMode) -> Unit,
  onComplete: (ExperienceLevel?) -> Unit,
  modifier: Modifier = Modifier,
  initialLevel: ExperienceLevel? = null,
) {
  val latestOnComplete by rememberUpdatedState(onComplete)
  val flowState =
    remember {
      OnboardingFlowState(
        initialAnswers =
          OnboardingAnswers().let { if (initialLevel == null) it else it.withOption(LEVEL_STEP, initialLevel.name) },
        graph =
          OnboardingJourneyGraph {
            listOf(
              OnboardingStep.WalkthroughStep(
                id = "welcome",
                eyebrow = "OPENEQ STUDIO",
                title = "Shape any IEM or USB DAC, anywhere",
                subtitle = "Full logarithmic frequency response graphing, AutoEQ target fitting, and live A/B audio demo — natively on Android and Desktop.",
                highlights =
                  listOf(
                    "Drag PEQ nodes directly on the 20 Hz–20 kHz graph",
                    "Describe your sound in plain English for 3 instant AI Taste presets",
                    "Import & export EqualizerAPO, Wavelet, Poweramp, and QR links",
                  ),
                media = OnboardingMedia.Graphic { m -> WaveMotionGraphic(modifier = m) },
              ),
              OnboardingStep.ChoiceStep(
                id = LEVEL_STEP,
                eyebrow = "YOUR EXPERIENCE",
                title = "How well do you know EQ?",
                subtitle = "This decides which tools you see first. You can change it any time in Settings.",
                options =
                  listOf(
                    OnboardingOption(ExperienceLevel.BEGINNER.name, "Complete newbie", ExperienceLevel.BEGINNER.summary, OpenEqIcons.AutoAwesome),
                    OnboardingOption(ExperienceLevel.INTERMEDIATE.name, "Slightly knowledgeable", ExperienceLevel.INTERMEDIATE.summary, OpenEqIcons.Tune),
                    OnboardingOption(ExperienceLevel.ADVANCED.name, "Highly knowledgeable", ExperienceLevel.ADVANCED.summary, OpenEqIcons.GraphicEq),
                  ),
              ),
              OnboardingStep.WalkthroughStep(
                id = "linking",
                eyebrow = "DIRECT HARDWARE LINK",
                title = "Plug in and flash hardware PEQ without browser limits",
                subtitle = "Native Android USB Host and Desktop HID talk directly to CrinEar, FiiO, Moondrop, WalkPlay, KT Micro, Tanchjim, Qudelix, Bluetooth, and LAN streamers.",
                highlights =
                  listOf(
                    "Works on Android 10–17+ with no Chrome WebHID barrier",
                    "Pulls your DAC's current slot before making any edit",
                    "Control DAC filters, gain mode, balance, and slots from one desk",
                  ),
                media = OnboardingMedia.Graphic { m -> DeviceLinkGraphic(modifier = m) },
              ),
              OnboardingStep.WalkthroughStep(
                id = "safety",
                eyebrow = "HARDWARE & HEARING PROTECTION",
                title = "Built to protect your DACs, IEMs, and ears",
                subtitle = "Auto-preamp prevents digital clipping, biquad stability checks block oscillating filters, and extreme pushes always require confirmation.",
                highlights =
                  listOf(
                    "Pre-edit backup snapshot captured on connect for 1-tap restore",
                    "Soft-limited Audio Demo starts gently at -18 dBFS",
                    "Encrypted local library powered by Android Keystore / Windows DPAPI",
                  ),
                media = OnboardingMedia.Graphic { m -> ShieldPulseGraphic(modifier = m) },
                primaryActionLabel = "Open Studio",
              ),
            )
          },
        onComplete = { answers -> latestOnComplete(ExperienceLevel.fromStorage(answers.selectedOption(LEVEL_STEP))) },
      )
    }

  val scheme = MaterialTheme.colorScheme
  Box(modifier.fillMaxSize().background(scheme.surface).openEqAmbientWash(theme.isDark)) {
    // AppKit's scaffold paints an opaque background; clear that one role so the wash shows through.
    MaterialTheme(
      colorScheme = scheme.copy(background = Color.Transparent),
      shapes = MaterialTheme.shapes,
      typography = MaterialTheme.typography,
    ) {
      OnboardingFlowScaffold(
        state = flowState,
        onSkip = { latestOnComplete(ExperienceLevel.fromStorage(flowState.answers.selectedOption(LEVEL_STEP))) },
        topBarTrailing = {
          ExpressiveThemeToggleButton(mode = theme, onModeChange = onThemeChange)
        },
      )
    }
  }
}

@Preview(name = "Onboarding Phone Light", widthDp = 412, heightDp = 840)
@Composable
private fun OpenEqOnboardingLightPreview() =
  OpenEqPreview(dark = false) {
    OpenEqOnboardingScreen(theme = AppThemeMode.LIGHT, onThemeChange = {}, onComplete = {})
  }

@Preview(name = "Onboarding Dark", widthDp = 412, heightDp = 840)
@Composable
private fun OpenEqOnboardingDarkPreview() =
  OpenEqPreview(dark = true) {
    OpenEqOnboardingScreen(theme = AppThemeMode.DARK, onThemeChange = {}, onComplete = {})
  }
