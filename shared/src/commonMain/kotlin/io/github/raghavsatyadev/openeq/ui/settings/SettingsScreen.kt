package io.github.raghavsatyadev.openeq.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsSettingsSection
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeSwitchRow
import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.appkit.updater.ui.UpdateSettingsRow
import io.github.raghavsatyadev.openeq.ai.AiBackendMode
import io.github.raghavsatyadev.openeq.ai.AiConfig
import io.github.raghavsatyadev.openeq.ai.OnDeviceAiStatus
import io.github.raghavsatyadev.openeq.ai.RemoteAiProvider
import io.github.raghavsatyadev.openeq.ui.LocalAppUpdates
import io.github.raghavsatyadev.openeq.data.ExperienceLevel
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview

/**
 * Settings screen following the AppKit M3E Suite Contract order:
 * 1. Appearance (ExpressiveThemeSwitchRow, Light/Dark only)
 *    and experience level (which Studio tools are shown)
 * 2. AI Taste Engine (On-device AICore + optional encrypted BYOK/Ollama)
 * 3. Re-run Setup Guide
 * 4. Diagnostics & Logs (AppKit DiagnosticsSettingsSection)
 * 5. Updates (Dev/Git builds only)
 */
@OptIn(ExperimentalLayoutApi::class)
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
  level: ExperienceLevel = ExperienceLevel.DEFAULT,
  onLevelChange: (ExperienceLevel) -> Unit = {},
  updates: AppUpdates = LocalAppUpdates.current,
) {
  val scheme = MaterialTheme.colorScheme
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
      modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // 1. Appearance (AppKit ExpressiveThemeSwitchRow — Dark/Light only)
      Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          ExpressiveThemeSwitchRow(mode = theme, onModeChange = onThemeChange)
        }
      }

      Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Experience level", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ExperienceLevel.entries.forEach { option ->
              FilterChip(selected = level == option, onClick = { onLevelChange(option) }, label = { Text(option.label) })
            }
          }
          Text(level.summary, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
      }

      // 2. AI Taste Engine (On-device AICore primary + optional encrypted BYOK / Ollama)
      Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(OpenEqIcons.AutoAwesome, contentDescription = null, tint = scheme.primary)
            Text("AI Taste Tuner", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          }
          val nanoLabel =
            when (onDeviceStatus) {
              OnDeviceAiStatus.Ready -> "Android AICore Gemini Nano: Ready (free & offline)"
              OnDeviceAiStatus.Downloadable -> "Android AICore Gemini Nano: Ready to download on first use"
              is OnDeviceAiStatus.Unavailable -> "On-device Gemini Nano: ${onDeviceStatus.reason}"
            }
          Text(nanoLabel, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)

          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AiBackendMode.entries.forEach { mode ->
              FilterChip(selected = draftMode == mode, onClick = { draftMode = mode }, label = { Text(mode.label) })
            }
          }

          if (draftMode == AiBackendMode.REMOTE_BYOK || draftMode == AiBackendMode.AUTO) {
            Text(
              text = "Optional Remote / Local Ollama (only used if AICore is unavailable or BYOK is selected; key stored encrypted)",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              RemoteAiProvider.entries.forEach { p ->
                FilterChip(
                  selected = draftProvider == p,
                  onClick = {
                    if (draftProvider != p) {
                      draftProvider = p
                      draftBaseUrl = ""
                      draftModel = ""
                      draftKey = ""
                    }
                  },
                  label = { Text(p.label) },
                )
              }
            }
            OutlinedTextField(
              value = draftModel,
              onValueChange = { draftModel = it },
              modifier = Modifier.fillMaxWidth(),
              label = { Text("Model (default: ${draftProvider.defaultModel})") },
              singleLine = true,
            )
            OutlinedTextField(
              value = draftBaseUrl,
              onValueChange = { draftBaseUrl = it },
              modifier = Modifier.fillMaxWidth(),
              label = { Text("Base URL (default: ${draftProvider.defaultBaseUrl})") },
              singleLine = true,
            )
            if (draftProvider.requiresKey) {
              OutlinedTextField(
                value = draftKey,
                onValueChange = { draftKey = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("API Key (stored encrypted)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
              )
            }
          }

          Button(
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
          ) { Text("Save AI Settings") }
        }
      }

      // 3. Re-run Setup Guide
      Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(Modifier.weight(1f)) {
            Text("Setup Guide", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Replay the OpenEQ onboarding & safety walkthrough", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
          }
          FilledTonalButton(onClick = onRerunOnboarding) {
            Icon(OpenEqIcons.PlayCircle, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text("Re-run", maxLines = 1, softWrap = false)
          }
        }
      }

      // 4. Diagnostics & Logs (AppKit)
      if (showDiagnosticsSection) {
        DiagnosticsSettingsSection()
      }

      // 5. Updates (Dev/Git builds only — never Prod)
      if (updates.isEnabled) {
        Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
          UpdateSettingsRow(updates)
        }
      }
    }
  }
}

@Preview(name = "Settings Light", widthDp = 412, heightDp = 840)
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
    )
  }
