package io.github.raghavsatyadev.openeq.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.openeq.device.HardwareLinkState
import io.github.raghavsatyadev.openeq.dsp.SafetyAssessment
import io.github.raghavsatyadev.openeq.dsp.SafetyFinding
import io.github.raghavsatyadev.openeq.dsp.SafetyLevel
import io.github.raghavsatyadev.openeq.ui.PendingPushConfirmation
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview

/** Live hardware/ear safety banner shown whenever EQ headroom or band limits enter Caution/Danger. */
@Composable
fun SafetyBanner(
  assessment: SafetyAssessment,
  darkTheme: Boolean,
  onApplySafePreamp: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!assessment.hasWarnings) return
  val isDanger = assessment.level == SafetyLevel.Danger
  val hue = if (isDanger) EnergyHue.Coral else EnergyHue.Gold
  val fg = if (darkTheme) hue.darkInk else hue.ink
  val primary =
    assessment.findings.firstOrNull { it.level == SafetyLevel.Danger } ?: assessment.findings.first()
  val extraCount = (assessment.findings.size - 1).coerceAtLeast(0)
  val canFix = assessment.findings.any { it.canAutoFixPreamp }

  GlassPanel(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    hue = hue,
    glow = { 0.85f },
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = OpenEqIcons.Warning,
        contentDescription = if (isDanger) "Hardware safety danger" else "Acoustic safety caution",
        tint = fg,
        modifier = Modifier.size(20.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (extraCount > 0) "${primary.title} (+$extraCount more)" else primary.title,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          color = fg,
        )
        Text(
          text = primary.detail,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (canFix) {
        EnergySecondaryButton(onClick = onApplySafePreamp, hue = hue) {
          Text("Auto preamp", maxLines = 1, softWrap = false)
        }
      }
    }
  }
}

/** Blocking safety dialog shown before pushing dangerous or experimental settings to a DAC/IEM. */
@Composable
fun DangerousPushDialog(
  pending: PendingPushConfirmation,
  onApplySafePreampAndCancel: () -> Unit,
  onDismiss: () -> Unit,
  onConfirmAnyway: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val dark = isDarkEnergy
  val canFixPreamp = pending.safety.findings.any { it.canAutoFixPreamp }
  EnergyDialog(
    onDismissRequest = onDismiss,
    hue = EnergyHue.Coral,
    icon = { Icon(OpenEqIcons.Shield, contentDescription = null, tint = if (dark) EnergyHue.Coral.darkInk else EnergyHue.Coral.ink) },
    title = { Text("Hardware & Hearing Safety Warning") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "These settings exceed safe limits for ${pending.deviceName}. Start playback at low volume before listening.",
          style = MaterialTheme.typography.bodyMedium,
        )
        pending.safety.findings.forEach { finding ->
          val fHue = if (finding.level == SafetyLevel.Danger) EnergyHue.Coral else EnergyHue.Gold
          GlassPanel(
            shape = RoundedCornerShape(14.dp),
            hue = fHue,
            glow = { 0.5f },
          ) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = finding.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (dark) fHue.darkInk else fHue.ink,
              )
              Text(
                text = finding.detail,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
              )
            }
          }
        }
        Text(
          text =
            if (pending.hasBackup) {
              "Tip: OpenEQ saved a pre-edit backup so you can tap Restore Backup anytime."
            } else {
              "Warning: This device cannot be read back; OpenEQ has no pre-edit backup to restore."
            },
          style = MaterialTheme.typography.bodySmall,
          color = if (pending.hasBackup) scheme.onSurfaceVariant else scheme.error,
        )
      }
    },
    confirmButton = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        EnergyGhostButton(onClick = onDismiss) { Text("Cancel", maxLines = 1, softWrap = false) }
        Spacer(Modifier.weight(1f))
        if (canFixPreamp) {
          EnergySecondaryButton(onClick = onApplySafePreampAndCancel) {
            Text("Fix preamp", maxLines = 1, softWrap = false)
          }
        }
        if (!pending.safety.hasHardBlock) {
          EnergyButton(onClick = onConfirmAnyway, hue = EnergyHue.Coral) {
            Text("Push", maxLines = 1, softWrap = false)
          }
        }
      }
    },
  )
}

/** Compact Borealis Hardware Link Pill placed in the app header. */
@Composable
fun DeviceLinkPill(
  linkState: HardwareLinkState,
  darkTheme: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val linked = linkState is HardwareLinkState.Connected || linkState is HardwareLinkState.Busy
  val connecting = linkState is HardwareLinkState.Connecting
  val failed = linkState is HardwareLinkState.Failed
  val hue =
    when {
      linked -> EnergyHue.Emerald
      failed -> EnergyHue.Coral
      connecting -> EnergyHue.Aqua
      else -> null
    }
  val label =
    when (linkState) {
      is HardwareLinkState.Connected -> linkState.session.device.name
      is HardwareLinkState.Busy -> "${linkState.action}…"
      is HardwareLinkState.Connecting -> "Linking…"
      is HardwareLinkState.Failed -> "Link failed"
      HardwareLinkState.Disconnected -> "Link DAC"
    }

  EnergyBadge(
    hue = hue,
    modifier = modifier.widthIn(max = 168.dp).minimumInteractiveComponentSize().clip(CircleShape).clickable(onClick = onClick),
  ) {
    when {
      linked -> Box(Modifier.size(8.dp).background(if (darkTheme) EnergyHue.Emerald.darkInk else EnergyHue.Emerald.ink, CircleShape))
      connecting -> EnergyOpenRing(size = 14.dp, strokeWidth = 2.dp, hue = EnergyHue.Aqua)
      else -> Icon(OpenEqIcons.Usb, contentDescription = null, modifier = Modifier.size(15.dp))
    }
    Spacer(Modifier.width(2.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Preview(name = "Safety Banner Danger", widthDp = 412)
@Composable
private fun SafetyBannerPreview() =
  OpenEqPreview(dark = false) {
    SafetyBanner(
      assessment =
        SafetyAssessment(
          level = SafetyLevel.Danger,
          peakFilterBoostDb = 9.5,
          netPeakDb = 9.5,
          recommendedPreampDb = -9.5,
          findings =
            listOf(
              SafetyFinding(
                SafetyLevel.Danger,
                "Severe clipping & ear-safety risk (+9.5 dB net)",
                "Positive boost exceeds headroom by 9.5 dB.",
                canAutoFixPreamp = true,
              )
            ),
        ),
      darkTheme = false,
      onApplySafePreamp = {},
    )
  }
