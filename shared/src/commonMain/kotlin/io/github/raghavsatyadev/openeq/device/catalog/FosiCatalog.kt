// Generated from the devicePEQ device catalog (0BSD). See THIRD_PARTY_NOTICES.md.
package io.github.raghavsatyadev.openeq.device.catalog

import io.github.raghavsatyadev.openeq.device.HandlerId
import io.github.raghavsatyadev.openeq.dsp.FilterType

internal fun fosiVendor(): CatalogVendor =
  CatalogVendor(
    manufacturer = "Fosi Audio",
    vendorIds =
      intArrayOf(
        5418,
      ),
    handler = HandlerId.FOSI_HID,
    defaults = ModelConfig(
      constraintsRef = "peq8Band12dBAllFiltersNoPregain",
      firstWritableSlot = 7,
      maxWritableSlots = 5,
      disconnectOnSave = false,
      disabledPresetId = 0,
      experimental = true,
      reportId = 1,
      slots = fosiSlotSet1,
    ),
    models = fosiModels1(),
    groups = fosiGroups(),
  )

private val fosiSlotSet1 =
  slots(
    0 to "Bypass",
    7 to "Custom 1",
    8 to "Custom 2",
    9 to "Custom 3",
    10 to "Custom 4",
    11 to "Custom 5",
  )

private fun fosiModels1(): List<CatalogModel> = listOf(
  CatalogModel(
    "DX1 II",
    manufacturer = "Topping",
    handler = HandlerId.TOPPING_HID,
    config = ModelConfig(
      reportId = 0,
      constraintsRef = "peq10Band12dBAllFilters",
      constraintsPatch = ConstraintsPatch(maxFilters = 11, minQ = 0.1, maxQ = 20.0, supportsManualGlobalGain = true, removeTypes = setOf(FilterType.BPF, FilterType.NO, FilterType.APF)),
      disconnectOnSave = false,
      disabledPresetId = -1,
      experimental = false,
      firstWritableSlot = 0,
      maxWritableSlots = 3,
      slots = slots(0 to "Profile 1", 1 to "Profile 2", 2 to "Profile 3"),
    ),
  ),
  CatalogModel(
    "E50 II",
    manufacturer = "Topping",
    handler = HandlerId.TOPPING_HID,
    config = ModelConfig(
      reportId = 0,
      heartbeatCommand = 28982,
      profileSwitch = false,
      constraintsRef = "peq10Band12dBAllFilters",
      constraintsPatch = ConstraintsPatch(maxFilters = 10, minQ = 0.1, maxQ = 20.0, supportsManualGlobalGain = true, removeTypes = setOf(FilterType.BPF, FilterType.NO, FilterType.APF)),
      disconnectOnSave = false,
      disabledPresetId = -1,
      experimental = false,
      firstWritableSlot = 0,
      maxWritableSlots = 3,
      slots = slots(0 to "Profile 1", 1 to "Profile 2", 2 to "Profile 3"),
    ),
  ),
  CatalogModel(
    "DX5 II",
    manufacturer = "Topping",
    handler = HandlerId.TOPPING_HID,
    config = ModelConfig(
      reportId = 0,
      constraintsRef = "peq10Band12dBAllFilters",
      constraintsPatch = ConstraintsPatch(maxFilters = 11, minQ = 0.1, maxQ = 20.0, supportsManualGlobalGain = true, removeTypes = setOf(FilterType.BPF, FilterType.NO, FilterType.APF)),
      disconnectOnSave = false,
      disabledPresetId = -1,
      experimental = false,
      firstWritableSlot = 0,
      maxWritableSlots = 3,
      slots = slots(0 to "Profile 1", 1 to "Profile 2", 2 to "Profile 3"),
    ),
  ),
  CatalogModel(
    "Fosi Audio DS3",
    config = ModelConfig(
      constraintsRef = "peq8Band12dBAllFiltersNoPregain",
      disconnectOnSave = false,
      firstWritableSlot = 7,
      maxWritableSlots = 5,
      experimental = false,
      qCompensation = QCompensation.RbjGain,
      freqCompensation = FreqCompensation.ShelfSqrtA(48000.0),
      slots = fosiSlotSet1,
    ),
  ),
)

private fun fosiGroups(): List<CatalogGroup> = listOf(
  CatalogGroup(
    name = "Topping-DX1II",
    productIds =
      intArrayOf(
        34640,
      ),
    manufacturer = "Topping",
    handler = HandlerId.TOPPING_HID,
    config = ModelConfig(
      reportId = 0,
      constraintsRef = "peq10Band12dBAllFilters",
      constraintsPatch = ConstraintsPatch(maxFilters = 11, minQ = 0.1, maxQ = 20.0, supportsManualGlobalGain = true, removeTypes = setOf(FilterType.BPF, FilterType.NO, FilterType.APF)),
      disconnectOnSave = false,
      disabledPresetId = -1,
      experimental = false,
      firstWritableSlot = 0,
      maxWritableSlots = 3,
      slots = slots(0 to "Profile 1", 1 to "Profile 2", 2 to "Profile 3"),
    ),
  ),
)
