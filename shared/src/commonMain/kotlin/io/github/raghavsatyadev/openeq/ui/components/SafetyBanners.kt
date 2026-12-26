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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.openeq.device.HardwareLinkState
import io.github.raghavsatyadev.openeq.dsp.SafetyAssessment
import io.github.raghavsatyadev.openeq.dsp.SafetyFinding
import io.github.raghavsatyadev.openeq.dsp.SafetyLevel
import io.github.raghavsatyadev.openeq.ui.PendingPushConfirmation
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqAccents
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
  val scheme = MaterialTheme.colorScheme
  val isDanger = assessment.level == SafetyLevel.Danger
  val bg = if (isDanger) scheme.errorContainer else OpenEqAccents.cautionContainer(darkTheme)
  val fg = if (isDanger) scheme.onErrorContainer else OpenEqAccents.cautionColor(darkTheme)
  val primary =
    assessment.findings.firstOrNull { it.level == SafetyLevel.Danger } ?: assessment.findings.first()
  val extraCount = (assessment.findings.size - 1).coerceAtLeast(0)
  val canFix = assessment.findings.any { it.canAutoFixPreamp }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = bg,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = OpenEqIcons.Warning,
        contentDescription = if (isDanger) "Hardware safety danger" else "Acoustic safety caution",
        tint = fg,
        modifier = Modifier.size(20.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (extraCount > 0) "${primary.title} (+$extraCount more)" else primary.title,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          color = fg,
        )
        Text(
          text = primary.detail,
          style = MaterialTheme.typography.bodySmall,
          color = fg,
        )
      }
      if (canFix) {
        FilledTonalButton(onClick = onApplySafePreamp) {
          Text("Auto preamp", maxLines = 1, softWrap = false)
        }
      }
    }
  }
}

/** Blocking error-role dialog shown before pushing dangerous or experimental settings to a DAC/IEM. */
@Composable
fun DangerousPushDialog(
  pending: PendingPushConfirmation,
  onApplySafePreampAndCancel: () -> Unit,
  onDismiss: () -> Unit,
  onConfirmAnyway: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val canFixPreamp = pending.safety.findings.any { it.canAutoFixPreamp }
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(OpenEqIcons.Shield, contentDescription = null, tint = scheme.error) },
    title = { Text("Hardware & Hearing Safety Warning") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "These settings exceed safe limits for ${pending.deviceName}. Start playback at low volume before listening.",
          style = MaterialTheme.typography.bodyMedium,
        )
        pending.safety.findings.forEach { finding ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (finding.level == SafetyLevel.Danger) scheme.errorContainer else scheme.surfaceContainerHigh,
          ) {
            Column(Modifier.fillMaxWidth().padding(10.dp)) {
              Text(
                text = finding.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (finding.level == SafetyLevel.Danger) scheme.onErrorContainer else scheme.onSurface,
              )
              Text(
                text = finding.detail,
                style = MaterialTheme.typography.bodySmall,
                color = if (finding.level == SafetyLevel.Danger) scheme.onErrorContainer else scheme.onSurfaceVariant,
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
      val btnPad = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = onDismiss,
          contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
          Text("Cancel", maxLines = 1, softWrap = false)
        }
        Spacer(Modifier.weight(1f))
        if (canFixPreamp) {
          FilledTonalButton(onClick = onApplySafePreampAndCancel, contentPadding = btnPad) {
            Text("Fix preamp", maxLines = 1, softWrap = false)
          }
        }
        if (!pending.safety.hasHardBlock) {
          Button(
            onClick = onConfirmAnyway,
            colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
            contentPadding = btnPad,
          ) {
            Text("Push", maxLines = 1, softWrap = false)
          }
        }
      }
    },
  )
}

/** Compact Hardware Link Pill placed in the app header. */
@Composable
fun DeviceLinkPill(
  linkState: HardwareLinkState,
  darkTheme: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val linked = linkState is HardwareLinkState.Connected || linkState is HardwareLinkState.Busy
  val connecting = linkState is HardwareLinkState.Connecting
  val bg = if (linked) OpenEqAccents.linkedContainer(darkTheme) else scheme.surfaceContainerHigh
  val fg = if (linked) OpenEqAccents.linkedColor(darkTheme) else scheme.onSurface
  val label =
    when (linkState) {
      is HardwareLinkState.Connected -> linkState.session.device.name
      is HardwareLinkState.Busy -> "${linkState.action}…"
      is HardwareLinkState.Connecting -> "Linking…"
      is HardwareLinkState.Failed -> "Link failed"
      HardwareLinkState.Disconnected -> "Link DAC"
    }

  Surface(
    modifier = modifier.widthIn(max = 168.dp).minimumInteractiveComponentSize().clip(RoundedCornerShape(999.dp)).clickable(onClick = onClick),
    shape = RoundedCornerShape(999.dp),
    color = bg,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      when {
        linked -> Box(Modifier.size(8.dp).background(fg, CircleShape))
        connecting -> CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = fg)
        else -> Icon(OpenEqIcons.Usb, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
      }
      Spacer(Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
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
