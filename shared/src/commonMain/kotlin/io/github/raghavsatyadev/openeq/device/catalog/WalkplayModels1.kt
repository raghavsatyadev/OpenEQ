// Generated from the devicePEQ device catalog (0BSD). See THIRD_PARTY_NOTICES.md.
package io.github.raghavsatyadev.openeq.device.catalog

import io.github.raghavsatyadev.openeq.device.HandlerId
import io.github.raghavsatyadev.openeq.dsp.FilterType

internal fun walkplayModels1(): List<CatalogModel> = listOf(
  CatalogModel(
    "TANCHJIM-SPACE PRO",
    manufacturer = "Tanchjim",
    config = ModelConfig(
      constraintsRef = "walkplayPeq10Band10dBPkOnly",
      schemeNo = 16,
    ),
  ),
  CatalogModel(
    "TANCHJIM-OLA II DSP",
    manufacturer = "Tanchjim",
    config = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBPkOnly",
      constraintsPatch = ConstraintsPatch(maxQ = 5.0),
    ),
  ),
  CatalogModel(
    "Old Fashioned",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_OLD_HID,
    config = ModelConfig(
      constraintsRef = "peq5Band3dBCeilingPkOnly",
      firstWritableSlot = -1,
      maxWritableSlots = 0,
      disconnectOnSave = false,
      disabledPresetId = -1,
      experimental = false,
      slots = slots(0 to "Custom"),
    ),
  ),
  CatalogModel(
    "FIIO FX17",
    manufacturer = "FiiO",
    handler = HandlerId.FIIO_HID,
    config = ModelConfig(
      constraintsRef = "peq10Band12dBWideAllFilters",
      firstWritableSlot = 160,
      maxWritableSlots = 1,
      disconnectOnSave = false,
      disabledPresetId = -1,
      experimental = false,
      slots = walkplaySlotSet1,
    ),
  ),
  CatalogModel(
    "Rays",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
    config = ModelConfig(
      constraintsRef = "peq8Band12dBFullShelves",
      constraintsPatch = ConstraintsPatch(deviceHandlesPregain = true, removeTypes = setOf(FilterType.LSQ, FilterType.HSQ)),
    ),
  ),
  CatalogModel(
    "Marigold",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
    config = ModelConfig(
      constraintsRef = "peq8Band6dBPkOnly",
    ),
  ),
  CatalogModel(
    "MOONDROP Marigold",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
    config = ModelConfig(
      constraintsRef = "peq8Band6dBPkOnly",
    ),
  ),
  CatalogModel(
    "FreeDSP Pro",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
    config = ModelConfig(
      constraintsRef = "peq8Band12dBFullShelves",
      constraintsPatch = ConstraintsPatch(deviceHandlesPregain = true),
    ),
  ),
  CatalogModel(
    "MOONRIVER 3",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
    config = ModelConfig(
      constraintsRef = "peq8Band12dBFullShelves",
      constraintsPatch = ConstraintsPatch(deviceHandlesPregain = true),
    ),
  ),
  CatalogModel(
    "FreeDSP Mini",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
    config = ModelConfig(
      constraintsRef = "peq8Band12dBFullShelves",
    ),
  ),
  CatalogModel(
    "FreeDSP",
    manufacturer = "Moondrop",
    handler = HandlerId.CONEXANT_HID,
    config = ModelConfig(
      constraintsRef = "peq9Band12dBFullShelves",
    ),
  ),
  CatalogModel(
    "DAWN PRO2",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
    config = ModelConfig(
      constraintsRef = "peq8Band12dBFullShelves",
    ),
  ),
  CatalogModel(
    "Echo A",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
    config = ModelConfig(
      constraintsRef = "peq8Band12dBFullShelves",
      constraintsPatch = ConstraintsPatch(removeTypes = setOf(FilterType.LSQ, FilterType.HSQ)),
    ),
  ),
  CatalogModel(
    "ECHO-B",
    manufacturer = "Moondrop",
    handler = HandlerId.CONEXANT_HID,
    config = ModelConfig(
      constraintsRef = "peq9Band12dBFullShelves",
    ),
  ),
  CatalogModel(
    "AG Rays",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
    config = ModelConfig(
      constraintsRef = "peq8Band12dBFullShelves",
      constraintsPatch = ConstraintsPatch(removeTypes = setOf(FilterType.LSQ, FilterType.HSQ)),
    ),
  ),
  CatalogModel(
    "DHA15",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
    config = ModelConfig(
      constraintsRef = "peq8Band12dBFullShelves",
    ),
  ),
  CatalogModel(
    "Deco Audio System",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
    config = ModelConfig(
      constraintsRef = "peq8Band12dBFullShelves",
    ),
  ),
  CatalogModel(
    "INN Deco75-DH Audio",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
    config = ModelConfig(
      constraintsRef = "peq8Band12dBFullShelves",
    ),
  ),
)
