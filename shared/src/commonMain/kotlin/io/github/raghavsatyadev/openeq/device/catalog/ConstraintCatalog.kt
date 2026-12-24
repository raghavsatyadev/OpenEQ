// Generated from the devicePEQ device catalog (0BSD). See THIRD_PARTY_NOTICES.md.
package io.github.raghavsatyadev.openeq.device.catalog

import io.github.raghavsatyadev.openeq.device.DeviceConstraints
import io.github.raghavsatyadev.openeq.dsp.FilterType

internal val constraintCatalog: Map<String, PeqConstraints> =
  mapOf(
    "peq5Band12dBFullShelves" to
      constraints(-12.0, 12.0, 5, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true),
    "peq9Band12dBFullShelves" to
      constraints(-12.0, 12.0, 9, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true, read = false),
    "peq10Band12dBFullShelves" to
      constraints(-12.0, 12.0, 10, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true, extras = ExtrasProfile(dacFilters = listOf("F-1: Sharp Roll-Off", "F-2: Slow Roll-Off", "F-3: SD Sharp Roll-Off", "F-4: SD Slow Roll-Off", "F-5: Super Slow Roll-Off", "F-6: LD Short Delay"), gainMode = true)),
    "peq31Band12dBFullShelves" to
      constraints(-12.0, 12.0, 31, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true),
    "peq10Band20dBFullShelves" to
      constraints(-20.0, 20.0, 10, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true),
    "peq5Band3dBCeilingPkOnly" to
      constraints(-12.0, 3.0, 5, 0.1, 10.0, setOf(FilterType.PK), pregain = true),
    "peq8Band6dBPkOnly" to
      constraints(-12.0, 6.0, 8, 0.1, 10.0, setOf(FilterType.PK), manualGain = true),
    "walkplayPeq8Band10dBPkOnly" to
      constraints(-10.0, 10.0, 8, 0.1, 10.0, setOf(FilterType.PK), manualGain = true, extras = ExtrasProfile(dacFilters = listOf("FAST-LL", "FAST-PC", "SLOW-LL", "SLOW-PC", "NON-OS"), dacBalance = true, dacWorkMode = true, micGain = true)),
    "walkplayPeq8Band10dBLsLowpass" to
      constraints(-10.0, 10.0, 8, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.LPF, FilterType.HPF), manualGain = true, extras = ExtrasProfile(micGain = true, denoise = true)),
    "walkplayPeq8Band10dBFullShelves" to
      constraints(-10.0, 10.0, 8, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true, extras = ExtrasProfile(dacFilters = listOf("FAST-LL", "FAST-PC", "SLOW-LL", "SLOW-PC", "NON-OS"), dacBalance = true, dacWorkMode = true, micGain = true)),
    "walkplayPeq10Band10dBFullShelves" to
      constraints(-10.0, 10.0, 10, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true, extras = ExtrasProfile(dacFilters = listOf("FAST-LL", "FAST-PC", "SLOW-LL", "SLOW-PC", "NON-OS"), dacBalance = true, dacWorkMode = true, micGain = true)),
    "walkplayPeq5Band10dBFullShelves" to
      constraints(-10.0, 10.0, 5, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true, extras = ExtrasProfile(dacFilters = listOf("FAST-LL", "FAST-PC", "SLOW-LL", "SLOW-PC", "NON-OS"), dacBalance = true, dacWorkMode = true, micGain = true)),
    "walkplayPeq6Band10dBFullShelves" to
      constraints(-10.0, 10.0, 6, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true, extras = ExtrasProfile(dacFilters = listOf("FAST-LL", "FAST-PC", "SLOW-LL", "SLOW-PC", "NON-OS"), dacBalance = true, dacWorkMode = true, micGain = true)),
    "walkplayPeq10Band10dBPkOnly" to
      constraints(-10.0, 10.0, 10, 0.1, 10.0, setOf(FilterType.PK), manualGain = true, extras = ExtrasProfile(dacFilters = listOf("FAST-LL", "FAST-PC", "SLOW-LL", "SLOW-PC", "NON-OS"), dacBalance = true, dacWorkMode = true, micGain = true)),
    "peq8Band6dBLSLowpass" to
      constraints(-12.0, 6.0, 8, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.LPF, FilterType.HPF), manualGain = true),
    "peq5Band6dBFullShelves" to
      constraints(-12.0, 6.0, 5, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true),
    "peq6Band6dBFullShelves" to
      constraints(-12.0, 6.0, 6, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true),
    "peq8Band12dBFullShelves" to
      constraints(-12.0, 12.0, 8, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true),
    "peq10Band6dBFullShelves" to
      constraints(-12.0, 6.0, 10, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true),
    "peq10Band10dBFullShelves" to
      constraints(-10.0, 10.0, 10, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true, extras = ExtrasProfile(dacFilters = listOf("FAST-LL", "FAST-PC", "SLOW-LL", "SLOW-PC", "NON-OS"), dacBalance = true, dacWorkMode = true, gainMode = true, micGain = true)),
    "peq10Band6dBPkOnly" to
      constraints(-12.0, 6.0, 10, 0.1, 10.0, setOf(FilterType.PK), manualGain = true),
    "peq5Band12dBFullShelvesNoPregain" to
      constraints(-10.0, 10.0, 5, 0.1, 5.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), pregain = true),
    "peq12Band15dBFullShelves" to
      constraints(-15.0, 15.0, 12, 0.1, 16.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true),
    "peq10Band12dBPkOnlyNoPregain" to
      constraints(-12.0, 12.0, 10, 0.1, 10.0, setOf(FilterType.PK), pregain = true),
    "peq4Band6dBPkOnlyNoPregain" to
      constraints(-6.0, 6.0, 4, 0.1, 5.0, setOf(FilterType.PK), pregain = true),
    "peq10Band12dBAllFilters" to
      constraints(-12.0, 12.0, 10, 0.01, 16.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ, FilterType.LPF, FilterType.HPF, FilterType.BPF, FilterType.NO, FilterType.APF), manualGain = true),
    "peq8Band12dBAllFiltersNoPregain" to
      constraints(-12.0, 12.0, 8, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ, FilterType.LPF, FilterType.HPF, FilterType.BPF, FilterType.NO, FilterType.APF), pregain = true),
    "peq8Band12dBCoreFilters" to
      constraints(-18.0, 12.0, 8, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ, FilterType.LPF, FilterType.HPF, FilterType.BPF, FilterType.APF), pregain = true),
    "peq10Band12dBWideAllFilters" to
      constraints(-24.0, 12.0, 10, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ, FilterType.LPF, FilterType.HPF, FilterType.BPF, FilterType.APF), manualGain = true),
    "peq10Band12dBAllFilters7" to
      constraints(-12.0, 12.0, 10, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ, FilterType.LPF, FilterType.HPF, FilterType.BPF, FilterType.APF), manualGain = true),
    "peq31Band12dBWideShelves" to
      constraints(-24.0, 12.0, 31, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true),
    "peq10Band12dBWideShelves" to
      constraints(-24.0, 12.0, 10, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), manualGain = true),
    "peq10Band12dBWideLSHP" to
      constraints(-24.0, 12.0, 10, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ, FilterType.LPF, FilterType.HPF, FilterType.APF), manualGain = true),
    "peq10Band12dBAllFiltersBP" to
      constraints(-12.0, 12.0, 10, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ, FilterType.LPF, FilterType.HPF, FilterType.BPF), manualGain = true),
    "peq5Band12dBAllFilters7" to
      constraints(-12.0, 12.0, 5, 0.1, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ, FilterType.LPF, FilterType.HPF, FilterType.BPF, FilterType.APF), manualGain = true),
    "bleExtras" to
      constraints(-20.0, 20.0, 10, 0.01, 10.0, setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ), extras = ExtrasProfile(battery = true, eqEnabled = true)),
  )

private fun constraints(
  minGain: Double,
  maxGain: Double,
  maxFilters: Int,
  minQ: Double,
  maxQ: Double,
  types: Set<FilterType>,
  pregain: Boolean = false,
  manualGain: Boolean = false,
  read: Boolean = true,
  extras: ExtrasProfile = ExtrasProfile(),
) =
  PeqConstraints(
    DeviceConstraints(
      minGain = minGain,
      maxGain = maxGain,
      maxFilters = maxFilters,
      minQ = minQ,
      maxQ = maxQ,
      types = types,
      deviceHandlesPregain = pregain,
      supportsManualGlobalGain = manualGain,
      supportsRead = read,
    ),
    extras,
  )
