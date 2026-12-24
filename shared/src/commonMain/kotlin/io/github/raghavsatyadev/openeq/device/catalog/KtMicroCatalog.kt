// Generated from the devicePEQ device catalog (0BSD). See THIRD_PARTY_NOTICES.md.
package io.github.raghavsatyadev.openeq.device.catalog

import io.github.raghavsatyadev.openeq.device.HandlerId
import io.github.raghavsatyadev.openeq.dsp.FilterType

internal fun ktMicroVendor(): CatalogVendor =
  CatalogVendor(
    manufacturer = "KT Micro",
    vendorIds =
      intArrayOf(
        12722,
      ),
    handler = HandlerId.KT_MICRO_HID,
    defaults = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      firstWritableSlot = -1,
      maxWritableSlots = 0,
      compensate2X = true,
      disconnectOnSave = false,
      disabledPresetId = 2,
      experimental = false,
      slots = slots(3 to "Custom"),
    ),
    models = ktMicroModels1(),
    groups = ktMicroGroups(),
  )

private val ktMicroSlotSet1 =
  slots(
    0 to "Vocal",
    1 to "Classic",
    2 to "Bass",
    3 to "USER1",
  )

private fun ktMicroModels1(): List<CatalogModel> = listOf(
  CatalogModel(
    "Kiwi Ears-Allegro PRO",
    manufacturer = "Kiwi Ears",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      disconnectOnSave = true,
      compensate2X = false,
      baseRegister = 38,
    ),
  ),
  CatalogModel(
    "Kiwi Ears Allegro Mini",
    manufacturer = "Kiwi Ears",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      disconnectOnSave = true,
      compensate2X = false,
      baseRegister = 38,
    ),
  ),
  CatalogModel(
    "Kiwi Ears-Allegro Mini",
    manufacturer = "Kiwi Ears",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      disconnectOnSave = true,
      compensate2X = false,
      baseRegister = 38,
    ),
  ),
  CatalogModel(
    "Space Gaming IEM",
    handler = HandlerId.FIIO_HID,
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelves",
      firstWritableSlot = 3,
      maxWritableSlots = 1,
      disconnectOnSave = true,
      disabledPresetId = 4,
      reportId = 2,
      experimental = true,
      slots = ktMicroSlotSet1,
    ),
  ),
  CatalogModel(
    "KT02H20 HIFI Audio",
    manufacturer = "JCally",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      constraintsPatch = ConstraintsPatch(removeTypes = setOf(FilterType.LSQ, FilterType.HSQ)),
    ),
  ),
  CatalogModel(
    "TANCHJIM-ONE DSP",
    manufacturer = "TANCHJIM",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      compensate2X = false,
      baseRegister = 38,
    ),
  ),
  CatalogModel(
    "TANCHJIM BUNNY DSP",
    manufacturer = "TANCHJIM",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      constraintsPatch = ConstraintsPatch(deviceHandlesPregain = false),
      compensate2X = false,
    ),
  ),
  CatalogModel(
    "TANCHJIM FISSION",
    manufacturer = "TANCHJIM",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      constraintsPatch = ConstraintsPatch(deviceHandlesPregain = false),
      compensate2X = false,
      baseRegister = 38,
    ),
  ),
  CatalogModel(
    "TANCHJIM-FISSION  DSP",
    manufacturer = "TANCHJIM",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      constraintsPatch = ConstraintsPatch(deviceHandlesPregain = false),
      compensate2X = false,
      baseRegister = 38,
    ),
  ),
  CatalogModel(
    "CDSP",
    manufacturer = "Moondrop",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      compensate2X = false,
    ),
  ),
  CatalogModel(
    "Chu2 DSP",
    manufacturer = "Moondrop",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      compensate2X = false,
    ),
  ),
)

private fun ktMicroGroups(): List<CatalogGroup> = listOf(
  CatalogGroup(
    name = "Kiwi Ears KT_1132L",
    productIds =
      intArrayOf(
        4402, 12294,
      ),
    manufacturer = "Kiwi Ears",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      disconnectOnSave = true,
      compensate2X = false,
      bandRegisters = listOf(BandRegisters(53, 54), BandRegisters(55, 56), BandRegisters(57, 58), BandRegisters(59, 60), BandRegisters(61, 63)),
    ),
  ),
  CatalogGroup(
    name = "Kiwi Ears KT_0211L",
    productIds =
      intArrayOf(
        275,
      ),
    manufacturer = "Kiwi Ears",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      disconnectOnSave = true,
      compensate2X = false,
      baseRegister = 38,
    ),
  ),
  CatalogGroup(
    name = "Kiwi Ears KT_3016L",
    productIds =
      intArrayOf(
        12310,
      ),
    manufacturer = "Kiwi Ears",
    config = ModelConfig(
      constraintsRef = "peq5Band12dBFullShelvesNoPregain",
      disconnectOnSave = true,
      compensate2X = false,
      bandRegisters = listOf(BandRegisters(55, 56), BandRegisters(59, 60), BandRegisters(61, 63), BandRegisters(57, 58), BandRegisters(53, 54)),
    ),
  ),
)
