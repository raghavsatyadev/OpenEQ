// Generated from the devicePEQ device catalog (0BSD). See THIRD_PARTY_NOTICES.md.
package io.github.raghavsatyadev.openeq.device.catalog

import io.github.raghavsatyadev.openeq.device.HandlerId

internal fun fiioModels2(): List<CatalogModel> = listOf(
  CatalogModel(
    "FIIO BR15 R2R",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideLSHP",
      firstWritableSlot = 160,
      maxWritableSlots = 10,
      disconnectOnSave = false,
      disabledPresetId = 240,
      slots = fiioSlotSet12,
    ),
  ),
  CatalogModel(
    "FIIO FP3",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideShelves",
      firstWritableSlot = 160,
      maxWritableSlots = 1,
      disconnectOnSave = false,
      slots = fiioSlotSet13,
    ),
  ),
  CatalogModel(
    "SNOWSKY TINY A",
    handler = HandlerId.FIIO_HID,
    config = ModelConfig(
      constraintsRef = "peq5Band12dBAllFilters7",
      firstWritableSlot = 160,
      maxWritableSlots = 3,
      disabledPresetId = 240,
      slots = fiioSlotSet3,
    ),
  ),
  CatalogModel(
    "SNOWSKY TINY B",
    handler = HandlerId.FIIO_HID,
    config = ModelConfig(
      constraintsRef = "peq5Band12dBAllFilters7",
      firstWritableSlot = 160,
      maxWritableSlots = 3,
      disabledPresetId = 240,
      slots = fiioSlotSet3,
    ),
  ),
  CatalogModel(
    "FIIO FG3",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBAllFiltersBP",
      firstWritableSlot = 160,
      maxWritableSlots = 10,
      disconnectOnSave = false,
      slots = fiioSlotSet14,
    ),
  ),
  CatalogModel(
    "FIIO LS-TC2",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelves",
      firstWritableSlot = 160,
      maxWritableSlots = 1,
      experimental = true,
      slots = fiioSlotSet13,
    ),
  ),
  CatalogModel(
    "FIIO OAK NANO",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideShelves",
      firstWritableSlot = 160,
      maxWritableSlots = 1,
      disconnectOnSave = false,
      reportId = 7,
      slots = fiioSlotSet13,
    ),
  ),
  CatalogModel(
    "Oak Nano",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideShelves",
      firstWritableSlot = 160,
      maxWritableSlots = 1,
      disconnectOnSave = false,
      reportId = 7,
      slots = fiioSlotSet13,
    ),
  ),
  CatalogModel(
    "RETRO NANO",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBAllFilters7",
      firstWritableSlot = 160,
      maxWritableSlots = 3,
      disconnectOnSave = false,
      disabledPresetId = 11,
      reportId = 7,
      slots = fiioSlotSet15,
    ),
  ),
  CatalogModel(
    "FIIO QX11",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBAllFilters7",
      firstWritableSlot = 160,
      maxWritableSlots = 10,
      disconnectOnSave = false,
      slots = fiioSlotSet16,
    ),
  ),
  CatalogModel(
    "FIIO AIR AMP",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideAllFilters",
      firstWritableSlot = 160,
      maxWritableSlots = 10,
      disconnectOnSave = false,
      disabledPresetId = 240,
      slots = fiioSlotSet17,
    ),
  ),
  CatalogModel(
    "FIIO DM15 R2R",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideAllFilters",
      firstWritableSlot = 160,
      maxWritableSlots = 10,
      disconnectOnSave = false,
      disabledPresetId = 240,
      experimental = true,
      slots = fiioSlotSet18,
    ),
  ),
)
