// Generated from the devicePEQ device catalog (0BSD). See THIRD_PARTY_NOTICES.md.
package io.github.raghavsatyadev.openeq.device.catalog

import io.github.raghavsatyadev.openeq.device.HandlerId
import io.github.raghavsatyadev.openeq.dsp.FilterType

internal fun walkplayModels2(): List<CatalogModel> = listOf(
  CatalogModel(
    "ddHiFi DSP IEM - Memory",
    manufacturer = "Moondrop",
    handler = HandlerId.MOONDROP_HID,
  ),
  CatalogModel(
    "Protocol Max",
    manufacturer = "CrinEar",
    config = ModelConfig(
      constraintsRef = "peq10Band10dBFullShelves",
      schemeNo = 16,
    ),
  ),
  CatalogModel(
    "Octave",
    manufacturer = "NiceHCK",
    config = ModelConfig(
      constraintsRef = "walkplayPeq10Band10dBFullShelves",
      schemeNo = 18,
    ),
  ),
  CatalogModel(
    "CS43131 HiFi Audio DSP",
    config = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBLsLowpass",
      schemeNo = 11,
      extrasPatch = ExtrasPatch(denoise = false),
    ),
  ),
  CatalogModel(
    "CS43198 HiFi DSP Audio",
    manufacturer = "Walkplay",
    handler = HandlerId.WALKPLAY_HID,
    config = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBLsLowpass",
      schemeNo = 11,
    ),
  ),
  CatalogModel(
    "MD-QT-042",
    manufacturer = "Moondrop",
    config = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBFullShelves",
      schemeNo = 15,
      experimental = false,
    ),
  ),
  CatalogModel(
    "MOONDROP HiFi with PD",
    manufacturer = "Moondrop",
    config = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBFullShelves",
      schemeNo = 15,
      experimental = false,
    ),
  ),
  CatalogModel(
    "DAWN PRO 2",
    manufacturer = "Moondrop",
    config = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBFullShelves",
      schemeNo = 15,
      experimental = false,
    ),
  ),
  CatalogModel(
    "TANCHJIM-STARGATE II",
    manufacturer = "Tanchjim",
    config = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBFullShelves",
      constraintsPatch = ConstraintsPatch(removeTypes = setOf(FilterType.LSQ, FilterType.HSQ)),
      schemeNo = 15,
    ),
  ),
  CatalogModel(
    "didiHiFi DSP Cable - Memory",
    manufacturer = "ddHiFi",
    config = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBFullShelves",
      schemeNo = 15,
    ),
  ),
  CatalogModel(
    "ddHiFi DSP Cable - Memory",
    manufacturer = "ddHiFi",
    config = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBFullShelves",
      schemeNo = 15,
    ),
  ),
  CatalogModel(
    "ES9039 HiFi DSP Audio",
    config = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBFullShelves",
      schemeNo = 15,
      experimental = true,
    ),
  ),
  CatalogModel(
    "TRUTHEAR KEYX",
    manufacturer = "Truthear",
    config = ModelConfig(
      constraintsRef = "walkplayPeq8Band10dBFullShelves",
      schemeNo = 15,
    ),
  ),
)
