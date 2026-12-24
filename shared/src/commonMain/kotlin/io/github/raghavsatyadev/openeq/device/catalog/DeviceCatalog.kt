package io.github.raghavsatyadev.openeq.device.catalog

import io.github.raghavsatyadev.openeq.device.DeviceConstraints
import io.github.raghavsatyadev.openeq.device.HandlerId
import io.github.raghavsatyadev.openeq.dsp.FilterType

/** Finds the protocol and limits of a device from its USB ids and product name. */
object DeviceCatalog {
  /** devicePEQ has a Qudelix handler but no catalog entry for it, so it stays experimental. */
  private val qudelix =
    CatalogVendor(
      manufacturer = "Qudelix",
      vendorIds = intArrayOf(QUDELIX_VENDOR),
      handler = HandlerId.QUDELIX_HID,
      defaults =
        ModelConfig(
          constraintsRef = "peq10Band12dBAllFilters",
          constraintsPatch =
            ConstraintsPatch(
              minQ = 0.1,
              maxQ = 7.0,
              removeTypes = setOf(FilterType.BPF, FilterType.NO, FilterType.APF),
            ),
          firstWritableSlot = 1,
          maxWritableSlots = 20,
          experimental = true,
        ),
    )

  private val vendors: List<CatalogVendor> by lazy {
    listOf(fiioVendor(), walkplayVendor(), ktMicroVendor(), fosiVendor())
  }

  /** Every USB HID vendor the catalog knows. */
  val hidVendorIds: Set<Int> by lazy {
    vendors.flatMap { it.vendorIds.asList() }.toSet()
  }

  val hidModelCount: Int
    get() = vendors.sumOf { it.models.size }

  val hidGroupCount: Int
    get() = vendors.sumOf { it.groups.size }

  fun resolveHid(
    vendorId: Int,
    productId: Int,
    productName: String,
  ): ResolvedModel? {
    val name = productName.trim()
    // Qudelix shares its vendor id with FiiO and others, so only the name tells it apart.
    val vendor =
      if (name.contains("qudelix", ignoreCase = true)) qudelix
      else vendors.firstOrNull { vendorId in it.vendorIds } ?: return null
    val model =
      vendor.models.firstOrNull { it.name == name }
        ?: vendor.models.firstOrNull { it.name.equals(name, ignoreCase = true) }
    val group = vendor.groups.firstOrNull { productId in it.productIds }
    return resolve(
      name = name.ifEmpty { "${vendor.manufacturer} device" },
      manufacturer = model?.manufacturer ?: group?.manufacturer ?: vendor.manufacturer,
      handler = model?.handler ?: group?.handler ?: vendor.handler,
      group = group?.name,
      config = vendor.defaults + group?.config + model?.config,
    )
  }

  /** The Walkplay settings for a chip id read over Bluetooth, or null if it is not listed. */
  fun walkplayGroup(
    vendorId: Int,
    productId: Int,
  ): ModelConfig? {
    val vendor = vendors.first { it.handler == HandlerId.WALKPLAY_HID }
    if (vendorId !in vendor.vendorIds) return null
    val group = vendor.groups.firstOrNull { productId in it.productIds } ?: return null
    return vendor.defaults + group.config
  }

  fun resolveSerial(name: String): ResolvedModel? =
    serialCatalog
      .firstOrNull { it.name == name }
      ?.let { resolve(it.name, it.manufacturer, it.handler, null, it.config) }

  fun resolveBle(
    family: BleFamily,
    name: String,
  ): ResolvedModel = resolve(name, family.manufacturer, family.handler, null, family.config)

  fun resolveNetwork(name: String): ResolvedModel? =
    networkCatalog
      .firstOrNull { it.name == name }
      ?.let { resolve(it.name, it.manufacturer, it.handler, null, it.config) }

  fun resolve(
    name: String,
    manufacturer: String,
    handler: HandlerId,
    group: String?,
    config: ModelConfig,
  ): ResolvedModel {
    val entry = config.constraintsRef?.let { constraintCatalog[it] }
    val base = entry?.limits ?: DeviceConstraints(minGain = -10.0, maxGain = 10.0, maxFilters = 5)
    return ResolvedModel(
      name = name,
      manufacturer = manufacturer,
      handler = handler,
      group = group,
      config = config,
      constraints = base.patched(config),
      extras = (entry?.extras ?: ExtrasProfile()).patched(config),
    )
  }

  private fun DeviceConstraints.patched(config: ModelConfig): DeviceConstraints {
    val patch = config.constraintsPatch ?: ConstraintsPatch()
    val only = config.writeOnly ?: writeOnly
    return copy(
      maxFilters = patch.maxFilters ?: maxFilters,
      minQ = patch.minQ ?: minQ,
      maxQ = patch.maxQ ?: maxQ,
      types = types + patch.addTypes - patch.removeTypes,
      deviceHandlesPregain = patch.deviceHandlesPregain ?: deviceHandlesPregain,
      supportsManualGlobalGain = patch.supportsManualGlobalGain ?: supportsManualGlobalGain,
      supportsRead = !only && (patch.supportsRead ?: supportsRead),
      writeOnly = only,
    )
  }

  private fun ExtrasProfile.patched(config: ModelConfig): ExtrasProfile {
    val patch = config.extrasPatch ?: return this
    return copy(
      gainMode = patch.gainMode ?: gainMode,
      denoise = patch.denoise ?: denoise,
      dacBalance = patch.dacBalance ?: dacBalance,
      dacWorkMode = patch.dacWorkMode ?: dacWorkMode,
    )
  }

  private const val QUDELIX_VENDOR = 0x0A12
}
