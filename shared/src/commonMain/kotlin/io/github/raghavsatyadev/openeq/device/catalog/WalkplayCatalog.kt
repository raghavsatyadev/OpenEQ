// Generated from the devicePEQ device catalog (0BSD). See THIRD_PARTY_NOTICES.md.
package io.github.raghavsatyadev.openeq.device.catalog

import io.github.raghavsatyadev.openeq.device.HandlerId

internal fun walkplayVendor(): CatalogVendor =
  CatalogVendor(
    manufacturer = "WalkPlay",
    vendorIds =
      intArrayOf(
        260, 283, 285, 1633, 1635, 1638, 1890, 2313, 3468, 12230, 13058, 13502, 13784, 13991,
        14139, 24769, 24801, 46149, 46157,
      ),
    handler = HandlerId.WALKPLAY_HID,
    defaults = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBPkOnly",
      schemeNo = 10,
      firstWritableSlot = 101,
      maxWritableSlots = 1,
      disconnectOnSave = false,
      experimental = false,
      slots = slots(101 to "Custom"),
      dacModes = slots(0 to "Class H", 1 to "Class AB"),
      autoDetectFilterCount = true,
    ),
    models = walkplayModels1() + walkplayModels2(),
    groups = walkplayGroups(),
  )
