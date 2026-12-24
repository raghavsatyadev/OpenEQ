// Generated from the devicePEQ device catalog (0BSD). See THIRD_PARTY_NOTICES.md.
package io.github.raghavsatyadev.openeq.device.catalog

import io.github.raghavsatyadev.openeq.device.HandlerId

internal fun fiioModels1(): List<CatalogModel> = listOf(
  CatalogModel(
    "FIIO QX13",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideAllFilters",
      disconnectOnSave = false,
      qCompensation = QCompensation.RbjGain,
      shelfCompensation = true,
      disabledPresetId = 240,
      firstWritableSlot = 160,
      maxWritableSlots = 10,
      slots = fiioSlotSet2,
    ),
  ),
  CatalogModel(
    "SNOWSKY Melody",
    handler = HandlerId.FIIO_HID,
    config = ModelConfig(
      constraintsRef = "peq10Band12dBAllFilters7",
      firstWritableSlot = 160,
      disabledPresetId = 240,
      maxWritableSlots = 3,
      slots = fiioSlotSet3,
    ),
  ),
  CatalogModel(
    "JadeAudio JIEZI",
    handler = HandlerId.FIIO_HID,
    config = ModelConfig(
      constraintsRef = "peq5Band12dBAllFilters7",
      firstWritableSlot = 160,
      maxWritableSlots = 3,
      disabledPresetId = 240,
      reportId = 2,
      slots = fiioSlotSet3,
    ),
  ),
  CatalogModel(
    "JadeAudio JA11",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelves",
      firstWritableSlot = 3,
      maxWritableSlots = 1,
      disconnectOnSave = true,
      disabledPresetId = 4,
      reportId = 2,
      slots = fiioSlotSet4,
    ),
  ),
  CatalogModel(
    "FIIO KA17",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBAllFilters7",
      qCompensation = QCompensation.RbjGain,
      firstWritableSlot = 7,
      maxWritableSlots = 3,
      disconnectOnSave = false,
      disabledPresetId = 10,
      reportId = 1,
      slots = fiioSlotSet5,
    ),
  ),
  CatalogModel(
    "FIIO Q7",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideAllFilters",
      firstWritableSlot = 7,
      maxWritableSlots = 3,
      disconnectOnSave = false,
      disabledPresetId = 10,
      reportId = 7,
      slots = fiioSlotSet5,
    ),
  ),
  CatalogModel(
    "FIIO KA17 (MQA HID)",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBAllFilters7",
      qCompensation = QCompensation.RbjGain,
      firstWritableSlot = 7,
      maxWritableSlots = 3,
      disconnectOnSave = false,
      disabledPresetId = 10,
      reportId = 1,
      slots = fiioSlotSet5,
    ),
  ),
  CatalogModel(
    "FIIO BT11",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideAllFilters",
      firstWritableSlot = 7,
      maxWritableSlots = 3,
      disconnectOnSave = false,
      disabledPresetId = 11,
      slots = fiioSlotSet6,
    ),
  ),
  CatalogModel(
    "FIIO BT11 (UAC1.0)",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideAllFilters",
      firstWritableSlot = 7,
      maxWritableSlots = 3,
      disconnectOnSave = false,
      disabledPresetId = 11,
      slots = fiioSlotSet6,
    ),
  ),
  CatalogModel(
    "FIIO Air Link",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideAllFilters",
      firstWritableSlot = 7,
      maxWritableSlots = 3,
      disconnectOnSave = false,
      disabledPresetId = 11,
      slots = fiioSlotSet6,
    ),
  ),
  CatalogModel(
    "FIIO BTR13",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBAllFilters7",
      firstWritableSlot = 7,
      maxWritableSlots = 3,
      disconnectOnSave = false,
      disabledPresetId = 11,
      slots = fiioSlotSet7,
    ),
  ),
  CatalogModel(
    "FIIO BTR17",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideShelves",
      firstWritableSlot = 160,
      maxWritableSlots = 10,
      disconnectOnSave = false,
      disabledPresetId = 240,
      saveCommandId = 33,
      slots = fiioSlotSet8,
    ),
  ),
  CatalogModel(
    "BTR17",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideShelves",
      firstWritableSlot = 160,
      maxWritableSlots = 10,
      disconnectOnSave = false,
      disabledPresetId = 240,
      saveCommandId = 33,
      slots = fiioSlotSet8,
    ),
  ),
  CatalogModel(
    "FIIO K19",
    config = ModelConfig(
      constraintsRef = "peq31Band12dBWideShelves",
      firstWritableSlot = 7,
      maxWritableSlots = 10,
      disconnectOnSave = false,
      disabledPresetId = 17,
      saveCommandId = 33,
      slots = fiioSlotSet9,
    ),
  ),
  CatalogModel(
    "FIIO K17",
    config = ModelConfig(
      constraintsRef = "peq31Band12dBWideShelves",
      firstWritableSlot = 7,
      maxWritableSlots = 10,
      disconnectOnSave = false,
      disabledPresetId = 17,
      saveCommandId = 33,
      slots = fiioSlotSet9,
    ),
  ),
  CatalogModel(
    "FIIO K15",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideAllFilters",
      firstWritableSlot = 7,
      maxWritableSlots = 10,
      disconnectOnSave = false,
      disabledPresetId = 240,
      slots = fiioSlotSet10,
    ),
  ),
  CatalogModel(
    "FIIO KA15",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBAllFilters7",
      firstWritableSlot = 7,
      maxWritableSlots = 3,
      disconnectOnSave = false,
      disabledPresetId = 10,
      slots = fiioSlotSet11,
    ),
  ),
  CatalogModel(
    "FIIO K13 R2R",
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideAllFilters",
      firstWritableSlot = 160,
      maxWritableSlots = 10,
      disconnectOnSave = false,
      disabledPresetId = 240,
      slots = fiioSlotSet12,
    ),
  ),
)
