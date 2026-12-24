package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.DeviceExtrasState
import io.github.raghavsatyadev.openeq.device.DeviceExtrasSupport
import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.DeviceCatalog
import io.github.raghavsatyadev.openeq.device.catalog.ExtrasPatch
import io.github.raghavsatyadev.openeq.device.catalog.ModelConfig
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink

/**
 * WalkPlay dongles and earphones over Bluetooth LE. Same chip and commands as on USB, but over
 * the air it cannot tell what EQ it holds, nor switch the EQ off.
 */
class WalkplayBleHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : DeviceHandler {
  private val ble = WalkplayBleLink(link)
  private var usb = WalkplayHidHandler(ble, model)

  override val model: ResolvedModel
    get() = usb.model

  override val extrasSupport: DeviceExtrasSupport
    get() = usb.extrasSupport.copy(eqEnabled = false)

  /** The chip's USB ids say which bands, Q and filters it has. */
  override suspend fun prepare() {
    val chip = ble.chipId() ?: return
    val known = DeviceCatalog.walkplayGroup(chip.vendorId, chip.productId) ?: return
    val base = usb.model
    // supportsRead stays false: that comes from the Bluetooth entry, not from the chip.
    val limits = base.config.constraintsPatch
    val overAir =
      ModelConfig(
        constraintsPatch =
          (known.constraintsPatch ?: limits)?.copy(supportsRead = limits?.supportsRead ?: false),
        writeOnly = true,
        extrasPatch =
          (known.extrasPatch ?: ExtrasPatch()).copy(dacBalance = false, dacWorkMode = false),
      )
    val config = base.config + known + overAir
    val resolved =
      DeviceCatalog.resolve(base.name, base.manufacturer, base.handler, base.group, config)
    usb = WalkplayHidHandler(ble, resolved)
  }

  override suspend fun activeSlot(): ActiveSlot = ActiveSlot(model.writableSlots.firstOrNull())

  override suspend fun pull(slot: Int?): DeviceEq? = null

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult = usb.push(slot, plan)

  // WalkPlay BLE firmware caches stale mic/denoise readbacks (matching walkplayBleHandler.js).
  override suspend fun readExtras(): DeviceExtrasState = DeviceExtrasState()

  override suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ) {
    if (change is ExtraChange.EqEnabled) throw UnsupportedByDevice("switching the EQ off")
    usb.apply(change, activeSlot)
  }

  override suspend fun close() = ble.close()
}
