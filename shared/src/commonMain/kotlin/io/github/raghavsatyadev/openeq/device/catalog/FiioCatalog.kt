// Generated from the devicePEQ device catalog (0BSD). See THIRD_PARTY_NOTICES.md.
package io.github.raghavsatyadev.openeq.device.catalog

import io.github.raghavsatyadev.openeq.device.HandlerId

internal fun fiioVendor(): CatalogVendor =
  CatalogVendor(
    manufacturer = "FiiO",
    vendorIds =
      intArrayOf(
        10610, 2578,
      ),
    handler = HandlerId.FIIO_HID,
    defaults = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelves",
      firstWritableSlot = -1,
      maxWritableSlots = 0,
      disconnectOnSave = false,
      disabledPresetId = -1,
      experimental = false,
      reportId = 7,
      slots = fiioSlotSet1,
    ),
    models = fiioModels1() + fiioModels2(),
    groups = fiioGroups(),
  )

private fun fiioGroups(): List<CatalogGroup> = listOf(
  CatalogGroup(
    name = "WalkPlay-SchemeNo10",
    productIds =
      intArrayOf(
        260,
      ),
    manufacturer = "WalkPlay",
    handler = HandlerId.WALKPLAY_HID,
    config = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBPkOnly",
      schemeNo = 10,
      firstWritableSlot = 101,
      maxWritableSlots = 1,
      disconnectOnSave = false,
      experimental = false,
      slots = slots(101 to "Custom"),
      dacModes = slots(0 to "Class H", 1 to "Class AB"),
    ),
  ),
)
