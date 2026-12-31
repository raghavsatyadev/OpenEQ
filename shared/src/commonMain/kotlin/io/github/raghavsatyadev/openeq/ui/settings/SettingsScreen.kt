package io.github.raghavsatyadev.openeq.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.components.EcosystemApps
import io.github.raghavsatyadev.appkit.components.RelatedAppItem
import io.github.raghavsatyadev.appkit.components.RelatedAppsSection
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsSettingsSection
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySectionHeader
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.EnergyThemeSwitchRow
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue
import io.github.raghavsatyadev.appkit.energy.OnEnergy
import io.github.raghavsatyadev.appkit.energy.fill
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.appkit.updater.ui.UpdateSettingsRow
import io.github.raghavsatyadev.openeq.ai.AiBackendMode
import io.github.raghavsatyadev.openeq.ai.AiConfig
import io.github.raghavsatyadev.openeq.ai.OnDeviceAiStatus
import io.github.raghavsatyadev.openeq.ai.RemoteAiProvider
import io.github.raghavsatyadev.openeq.data.ExperienceLevel
import io.github.raghavsatyadev.openeq.ui.LocalAppUpdates
import io.github.raghavsatyadev.openeq.ui.components.ChoicePillGrid
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview
import io.github.raghavsatyadev.openeq.ui.theme.segmentedItemShape

/** Borealis AI-Era Settings screen (shared AppKit sections inherit LocalAppEnergyHue automatically). */
@Composable
fun SettingsScreen(
  theme: AppThemeMode,
  aiConfig: AiConfig,
  onDeviceStatus: OnDeviceAiStatus,
  showDiagnosticsSection: Boolean = true,
  onThemeChange: (AppThemeMode) -> Unit,
  onSaveAiConfig: (AiConfig) -> Unit,
  onRerunOnboarding: () -> Unit,
  modifier: Modifier = Modifier,
  aiConfigSaving: Boolean = false,
  aiConfigError: String? = null,
  level: ExperienceLevel = ExperienceLevel.DEFAULT,
  onLevelChange: (ExperienceLevel) -> Unit = {},
  updates: AppUpdates = LocalAppUpdates.current,
  onOpenRelatedApp: ((RelatedAppItem) -> Unit)? = null,
) {
  val scheme = MaterialTheme.colorScheme
  val appHue = LocalAppEnergyHue.current
  var draftMode by remember(aiConfig) { mutableStateOf(aiConfig.backendMode) }
  var draftProvider by remember(aiConfig) { mutableStateOf(aiConfig.remoteProvider) }
  var draftBaseUrl by remember(aiConfig) { mutableStateOf(aiConfig.baseUrl) }
  var draftModel by remember(aiConfig) { mutableStateOf(aiConfig.modelName) }
  var draftKey by remember(aiConfig) { mutableStateOf(aiConfig.apiKey) }

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 712.dp).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // 1. Appearance
      GlassPanel(shape = RoundedCornerShape(24.dp)) {
        EnergyThemeSwitchRow(
          mode = theme,
          onModeChange = onThemeChange,
          title = "Appearance",
          lightLabel = "Light",
          darkLabel = "Dark",
        )
      }

      ExperienceLevelSection(
        level = level,
        onLevelChange = onLevelChange,
      )

      // 2. AI Taste Engine (On-device AICore primary + optional encrypted BYOK / Ollama)
      EnergySectionHeader(title = "AI Taste Tuner", hue = EnergyHue.Cobalt)
      GlassPanel(shape = RoundedCornerShape(24.dp), hue = EnergyHue.Cobalt, glow = { 0.45f }) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          val nanoLabel =
            when (onDeviceStatus) {
              OnDeviceAiStatus.Ready -> "Android AICore Gemini Nano: Ready (free & offline)"
              OnDeviceAiStatus.Downloadable -> "Android AICore Gemini Nano: Ready to download on first use"
              is OnDeviceAiStatus.Unavailable -> "On-device Gemini Nano: ${onDeviceStatus.reason}"
            }
          Text(nanoLabel, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)

          ChoicePillGrid(
            items = AiBackendMode.entries,
            columns = 2,
            selected = { draftMode == it },
            label = { it.shortLabel },
            onSelect = { draftMode = it },
          )
          Text(draftMode.subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)

          if (draftMode == AiBackendMode.REMOTE_BYOK || draftMode == AiBackendMode.AUTO) {
            Text(
              text = "Optional Remote / Local Ollama (only used if AICore is unavailable or BYOK is selected; key stored encrypted)",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
            ChoicePillGrid(
              items = RemoteAiProvider.entries,
              columns = 4,
              selected = { draftProvider == it },
              label = { it.shortLabel },
              onSelect = { p ->
                if (draftProvider != p) {
                  draftProvider = p
                  draftBaseUrl = ""
                  draftModel = ""
                  draftKey = ""
                }
              },
            )
            EnergyTextField(
              value = draftModel,
              onValueChange = { draftModel = it },
              modifier = Modifier.fillMaxWidth(),
              label = "Model (default: ${draftProvider.defaultModel})",
              singleLine = true,
            )
            EnergyTextField(
              value = draftBaseUrl,
              onValueChange = { draftBaseUrl = it },
              modifier = Modifier.fillMaxWidth(),
              label = "Base URL (default: ${draftProvider.defaultBaseUrl})",
              singleLine = true,
            )
            if (draftProvider.requiresKey) {
              EnergyTextField(
                value = draftKey,
                onValueChange = { draftKey = it },
                modifier = Modifier.fillMaxWidth(),
                label = "API Key (stored encrypted)",
                enabled = !aiConfigSaving,
                isError = aiConfigError != null,
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
              )
            }
          }

          if (aiConfigError != null) {
            Text(aiConfigError, style = MaterialTheme.typography.bodySmall, color = scheme.error)
          }

          EnergyButton(
            onClick = {
              onSaveAiConfig(
                AiConfig(
                  backendMode = draftMode,
                  remoteProvider = draftProvider,
                  baseUrl = draftBaseUrl,
                  modelName = draftModel,
                  apiKey = draftKey,
                )
              )
            },
            enabled = !aiConfigSaving,
            hue = EnergyHue.Cobalt,
            modifier = Modifier.fillMaxWidth(),
          ) { Text(if (aiConfigSaving) "Verifying…" else "Save AI Settings", maxLines = 1, softWrap = false) }
        }
      }

      // 3. Re-run Setup Guide
      GlassPanel(shape = RoundedCornerShape(24.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(Modifier.weight(1f)) {
            Text("Setup Guide", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Replay the OpenEQ onboarding & safety walkthrough", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
          }
          EnergySecondaryButton(onClick = onRerunOnboarding) {
            Icon(OpenEqIcons.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Re-run", maxLines = 1, softWrap = false)
          }
        }
      }

      // 4. Diagnostics & Logs (AppKit Borealis)
      if (showDiagnosticsSection) {
        DiagnosticsSettingsSection()
      }

      // 5. Updates (Dev/Git builds only — never Prod)
      if (updates.isEnabled) {
        GlassPanel(shape = RoundedCornerShape(24.dp)) {
          UpdateSettingsRow(updates)
        }
      }

      // 6. Related apps (AppKit Borealis)
      GlassPanel(shape = RoundedCornerShape(24.dp)) {
        RelatedAppsSection(
          apps = listOfNotNull(EcosystemApps.OpenPlayer, EcosystemApps.ReleaseDeck.takeIf { updates.isEnabled }),
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
          onOpenApp = onOpenRelatedApp,
        )
      }
    }
  }
}

@Composable
private fun ExperienceLevelSection(
  level: ExperienceLevel,
  onLevelChange: (ExperienceLevel) -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val appHue = LocalAppEnergyHue.current
  val haptics = LocalHapticFeedback.current
  val entries = ExperienceLevel.entries

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    EnergySectionHeader(title = "Experience level", hue = appHue)
    Text(
      text = "Controls which tuning tools appear in Studio",
      style = MaterialTheme.typography.bodySmall,
      color = scheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 4.dp),
    )

    Column(
      modifier = Modifier.fillMaxWidth().selectableGroup(),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      entries.forEachIndexed { idx, option ->
        val selected = level == option
        val shape = segmentedItemShape(idx, entries.size)
        GlassPanel(
          modifier = Modifier.fillMaxWidth(),
          shape = shape,
          color = if (selected) scheme.surfaceContainer else scheme.surfaceContainerLow,
          hue = if (selected) appHue else null,
          glow = { if (selected) 0.72f else 0f },
          onClick = {
            if (!selected) {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onLevelChange(option)
            }
          },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.size(38.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .then(
                    if (selected) Modifier.background(Brush.linearGradient(appHue.fill()))
                    else Modifier.background(scheme.surfaceContainerHigh)
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = option.icon(),
                contentDescription = null,
                tint = if (selected) OnEnergy else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
            }
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = option.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
              )
              Text(
                text = option.summary,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
              )
            }
            if (selected) {
              Icon(
                imageVector = OpenEqIcons.CheckCircle,
                contentDescription = "Selected",
                tint = scheme.primary,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
  }
}

private fun ExperienceLevel.icon(): ImageVector =
  when (this) {
    ExperienceLevel.BEGINNER -> OpenEqIcons.AutoAwesome
    ExperienceLevel.INTERMEDIATE -> OpenEqIcons.Tune
    ExperienceLevel.ADVANCED -> OpenEqIcons.GraphicEq
  }

@Preview(name = "Settings Light", widthDp = 412, heightDp = 880)
@Composable
private fun SettingsPreview() =
  OpenEqPreview(dark = false) {
    SettingsScreen(
      theme = AppThemeMode.LIGHT,
      aiConfig = AiConfig(),
      onDeviceStatus = OnDeviceAiStatus.Ready,
      showDiagnosticsSection = false,
      onThemeChange = {},
      onSaveAiConfig = {},
      onRerunOnboarding = {},
      level = ExperienceLevel.BEGINNER,
    )
  }

@Preview(name = "Settings Dark", widthDp = 412, heightDp = 880)
@Composable
private fun SettingsDarkPreview() =
  OpenEqPreview(dark = true) {
    SettingsScreen(
      theme = AppThemeMode.DARK,
      aiConfig = AiConfig(),
      onDeviceStatus = OnDeviceAiStatus.Ready,
      showDiagnosticsSection = false,
      onThemeChange = {},
      onSaveAiConfig = {},
      onRerunOnboarding = {},
      level = ExperienceLevel.BEGINNER,
    )
  }
