package io.github.raghavsatyadev.openeq.device.catalog

import io.github.raghavsatyadev.openeq.device.DeviceConstraints
import io.github.raghavsatyadev.openeq.device.DeviceSlot
import io.github.raghavsatyadev.openeq.device.HandlerId
import io.github.raghavsatyadev.openeq.dsp.FilterType

/** How the Q a device realises differs from the Q it is sent. */
sealed interface QCompensation {
  /** Peaks widen with gain: ratio 1/A with A = 10^(|gain|/40). */
  data object RbjGain : QCompensation

  data class Constant(val ratio: Double) : QCompensation

  /** Bilinear width cramping of a design rate: constant * cos(pi * f / designFs)^exponent. */
  data class CosNyquist(
    val designFs: Double,
    val constant: Double = 1.0,
    val exponent: Double = 1.0,
  ) : QCompensation
}

/** How the frequency a device realises differs from the one it is sent. */
sealed interface FreqCompensation {
  data class Ratio(val factor: Double) : FreqCompensation

  /** Shelves whose corner sits sqrt(A) away from the RBJ midpoint. */
  data class ShelfSqrtA(val fs: Double = 48_000.0) : FreqCompensation
}

/** Register pair of one KT Micro band. */
data class BandRegisters(
  val freq: Int,
  val q: Int,
)

/** Changes to a [PeqConstraints] entry for one model. */
data class ConstraintsPatch(
  val maxFilters: Int? = null,
  val minQ: Double? = null,
  val maxQ: Double? = null,
  val deviceHandlesPregain: Boolean? = null,
  val supportsManualGlobalGain: Boolean? = null,
  val supportsRead: Boolean? = null,
  val addTypes: Set<FilterType> = emptySet(),
  val removeTypes: Set<FilterType> = emptySet(),
)

data class ExtrasPatch(
  val gainMode: Boolean? = null,
  val denoise: Boolean? = null,
  val dacBalance: Boolean? = null,
  val dacWorkMode: Boolean? = null,
)

/** One layer of device settings: vendor default, then product group, then model name. */
data class ModelConfig(
  val constraintsRef: String? = null,
  val constraintsPatch: ConstraintsPatch? = null,
  val reportId: Int? = null,
  val schemeNo: Int? = null,
  val firstWritableSlot: Int? = null,
  val maxWritableSlots: Int? = null,
  val slots: List<DeviceSlot>? = null,
  val disabledPresetId: Int? = null,
  val saveCommandId: Int? = null,
  val disconnectOnSave: Boolean? = null,
  val experimental: Boolean? = null,
  val writeOnly: Boolean? = null,
  val autoDetectFilterCount: Boolean? = null,
  val qCompensation: QCompensation? = null,
  val shelfCompensation: Boolean? = null,
  val freqCompensation: FreqCompensation? = null,
  val compensate2X: Boolean? = null,
  val baseRegister: Int? = null,
  val bandRegisters: List<BandRegisters>? = null,
  val dacModes: List<DeviceSlot>? = null,
  val extrasPatch: ExtrasPatch? = null,
  val heartbeatCommand: Int? = null,
  val profileSwitch: Boolean? = null,
  val baudRate: Int? = null,
) {
  /** [over] wins for everything it sets. */
  operator fun plus(over: ModelConfig?): ModelConfig =
    if (over == null) this
    else
      ModelConfig(
        constraintsRef = over.constraintsRef ?: constraintsRef,
        constraintsPatch = over.constraintsPatch ?: constraintsPatch,
        reportId = over.reportId ?: reportId,
        schemeNo = over.schemeNo ?: schemeNo,
        firstWritableSlot = over.firstWritableSlot ?: firstWritableSlot,
        maxWritableSlots = over.maxWritableSlots ?: maxWritableSlots,
        slots = over.slots ?: slots,
        disabledPresetId = over.disabledPresetId ?: disabledPresetId,
        saveCommandId = over.saveCommandId ?: saveCommandId,
        disconnectOnSave = over.disconnectOnSave ?: disconnectOnSave,
        experimental = over.experimental ?: experimental,
        writeOnly = over.writeOnly ?: writeOnly,
        autoDetectFilterCount = over.autoDetectFilterCount ?: autoDetectFilterCount,
        qCompensation = over.qCompensation ?: qCompensation,
        shelfCompensation = over.shelfCompensation ?: shelfCompensation,
        freqCompensation = over.freqCompensation ?: freqCompensation,
        compensate2X = over.compensate2X ?: compensate2X,
        baseRegister = over.baseRegister ?: baseRegister,
        bandRegisters = over.bandRegisters ?: bandRegisters,
        dacModes = over.dacModes ?: dacModes,
        extrasPatch = over.extrasPatch ?: extrasPatch,
        heartbeatCommand = over.heartbeatCommand ?: heartbeatCommand,
        profileSwitch = over.profileSwitch ?: profileSwitch,
        baudRate = over.baudRate ?: baudRate,
      )
}

/** Hardware switches a constraint profile promises; the handler must implement them too. */
data class ExtrasProfile(
  val dacFilters: List<String> = emptyList(),
  val dacBalance: Boolean = false,
  val dacWorkMode: Boolean = false,
  val gainMode: Boolean = false,
  val micGain: Boolean = false,
  val denoise: Boolean = false,
  val battery: Boolean = false,
  val eqEnabled: Boolean = false,
)

data class PeqConstraints(
  val limits: DeviceConstraints,
  val extras: ExtrasProfile = ExtrasProfile(),
)

/** A named model of a vendor, matched on the product name the device reports. */
data class CatalogModel(
  val name: String,
  val manufacturer: String? = null,
  val handler: HandlerId? = null,
  val config: ModelConfig = ModelConfig(),
)

/** Models of a vendor that share a protocol variant, matched on the USB product id. */
class CatalogGroup(
  val name: String,
  val productIds: IntArray,
  val manufacturer: String? = null,
  val handler: HandlerId? = null,
  val config: ModelConfig = ModelConfig(),
)

class CatalogVendor(
  val manufacturer: String,
  val vendorIds: IntArray,
  val handler: HandlerId,
  val defaults: ModelConfig,
  val models: List<CatalogModel> = emptyList(),
  val groups: List<CatalogGroup> = emptyList(),
)

internal fun slots(vararg items: Pair<Int, String>): List<DeviceSlot> =
  items.map { DeviceSlot(it.first, it.second) }

/** Everything a handler and the controller need to know about one connected device. */
data class ResolvedModel(
  val name: String,
  val manufacturer: String,
  val handler: HandlerId,
  val group: String?,
  val config: ModelConfig,
  val constraints: DeviceConstraints,
  val extras: ExtrasProfile,
) {
  val slots: List<DeviceSlot> = config.slots.orEmpty()

  /** Slots that hold user EQ. Factory presets and the bypass slot are never written. */
  val writableSlots: List<Int>
    get() {
      val listed = slots.filter { it.id != config.disabledPresetId }
      val user = listed.filter { it.name.startsWith("USER", ignoreCase = true) }
      if (user.isNotEmpty()) return user.map { it.id }
      val first = config.firstWritableSlot ?: -1
      if (first < 0) return listed.map { it.id }
      val count = maxOf(config.maxWritableSlots ?: 1, 1)
      return if (listed.isEmpty()) List(count) { first + it }
      else listed.map { it.id }.filter { it in first until first + count }.ifEmpty { listOf(first) }
    }
}
