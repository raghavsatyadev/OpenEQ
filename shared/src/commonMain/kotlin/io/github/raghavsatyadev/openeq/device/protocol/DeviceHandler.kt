package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.DeviceExtrasState
import io.github.raghavsatyadev.openeq.device.DeviceExtrasSupport
import io.github.raghavsatyadev.openeq.device.DeviceSlot
import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
import io.github.raghavsatyadev.openeq.dsp.EqBand

/** What a slot holds. */
class DeviceEq(
  val bands: List<EqBand>,
  /** Null when the device keeps its level to itself. */
  val preamp: Double?,
)

/** Which slot plays, and whether the EQ runs at all. Null where the device does not say. */
class ActiveSlot(
  val id: Int?,
  val enabled: Boolean? = null,
)

class PushResult(
  /** The device restarts its link now; that is not an error. */
  val disconnects: Boolean = false,
  val warnings: List<String> = emptyList(),
)

/** Hardware switches a protocol can drive. */
enum class Extra {
  EQ_ENABLED,
  DAC_FILTER,
  GAIN_MODE,
  BALANCE,
  MIC_GAIN,
  DENOISE,
  BATTERY,
  DAC_MODE,
  OUTPUT_GAIN,
}

/**
 * One device protocol. The controller calls it from one coroutine at a time and never pushes,
 * switches or saves anything unless the user asked: [prepare], [activeSlot], [pull] and
 * [readExtras] only read.
 */
interface DeviceHandler {
  /** Can change in [prepare], when the device tells more about itself. */
  val model: ResolvedModel

  val extrasSupport: DeviceExtrasSupport

  /** False when the protocol has no place for a preamp, so boosts can clip. */
  val sendsPreamp: Boolean
    get() = true

  /** How often [heartbeat] must run while connected, or null. */
  val heartbeatMs: Long?
    get() = null

  suspend fun prepare() = Unit

  /** Slot names the device stores itself, or null to use the catalog's. */
  suspend fun slotNames(): List<DeviceSlot>? = null

  suspend fun activeSlot(): ActiveSlot = ActiveSlot(null)

  /** The EQ in [slot], or null when this device cannot be read. */
  suspend fun pull(slot: Int?): DeviceEq?

  /** Writes [plan] into [slot] and saves it on the device. */
  suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult

  /** Makes the device play [slot], with its EQ on. */
  suspend fun selectSlot(slot: Int): Unit = throw UnsupportedByDevice("switching presets")

  suspend fun readExtras(): DeviceExtrasState = DeviceExtrasState()

  /** [activeSlot] is what an EQ on/off change returns to. */
  suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ): Unit = throw UnsupportedByDevice("this setting")

  suspend fun heartbeat() = Unit

  suspend fun close()
}

class UnsupportedByDevice(what: String) : DeviceLinkException("This device does not support $what")

/** Base of every protocol that talks over a byte link. */
abstract class LinkHandler(
  protected val link: DeviceLink,
  model: ResolvedModel,
  private val implemented: Set<Extra> = emptySet(),
) : DeviceHandler {
  final override var model: ResolvedModel = model
    protected set

  protected val bandCount: Int
    get() = model.constraints.maxFilters

  override val extrasSupport: DeviceExtrasSupport
    get() = model.extrasSupport(implemented)

  override suspend fun close() = link.close()
}

/** Only what the model promises and the protocol implements. */
internal fun ResolvedModel.extrasSupport(implemented: Set<Extra>): DeviceExtrasSupport =
  DeviceExtrasSupport(
    eqEnabled = Extra.EQ_ENABLED in implemented,
    dacFilters = if (Extra.DAC_FILTER in implemented) extras.dacFilters else emptyList(),
    gainMode = Extra.GAIN_MODE in implemented && extras.gainMode,
    balance = Extra.BALANCE in implemented && extras.dacBalance,
    micGain = Extra.MIC_GAIN in implemented && extras.micGain,
    denoise = Extra.DENOISE in implemented && extras.denoise,
    battery = Extra.BATTERY in implemented && extras.battery,
    dacModes =
      if (Extra.DAC_MODE in implemented && extras.dacWorkMode) config.dacModes.orEmpty()
      else emptyList(),
    outputGain = Extra.OUTPUT_GAIN in implemented,
  )
