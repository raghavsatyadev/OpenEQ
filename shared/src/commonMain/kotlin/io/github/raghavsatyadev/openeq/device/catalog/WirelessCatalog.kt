package io.github.raghavsatyadev.openeq.device.catalog

import io.github.raghavsatyadev.openeq.device.HandlerId
import io.github.raghavsatyadev.openeq.dsp.FilterType

const val SPP_SERVICE = "00001101-0000-1000-8000-00805f9b34fb"
const val NOTHING_SERVICE = "aeac4a03-dff5-498f-843a-34487cf133eb"

/** A device on a serial link: a USB serial bridge (ids set) or a Bluetooth serial port. */
data class SerialModel(
  val name: String,
  val manufacturer: String,
  val handler: HandlerId,
  val config: ModelConfig,
  val vendorId: Int? = null,
  val productId: Int? = null,
  val serviceUuid: String? = null,
  /** Part of the Bluetooth name this model shows, in lower case. */
  val bluetoothName: String? = null,
) {
  val isBluetooth: Boolean
    get() = serviceUuid != null
}

/** GATT layout of a Bluetooth LE family. */
data class BleGatt(
  val services: List<String>,
  /** Characteristic OpenEQ writes to; null lets the handler search [services]. */
  val writeUuid: String? = null,
  val notifyUuid: String? = null,
)

data class BleFamily(
  val manufacturer: String,
  val handler: HandlerId,
  val config: ModelConfig,
  val gatt: BleGatt,
  val namePrefix: String? = null,
  val advertisedServices: List<String> = emptyList(),
  val models: List<String> = emptyList(),
)

data class NetworkModel(
  val name: String,
  val manufacturer: String,
  val handler: HandlerId,
  val config: ModelConfig,
)

private val customEq = slots(0 to "Custom EQ")

private fun bluetoothSerial(
  ref: String,
  baudRate: Int,
  writeOnly: Boolean? = null,
  peakingOnly: Boolean = false,
) =
  ModelConfig(
    constraintsRef = ref,
    constraintsPatch =
      ConstraintsPatch(removeTypes = setOf(FilterType.LSQ, FilterType.HSQ)).takeIf { peakingOnly },
    baudRate = baudRate,
    firstWritableSlot = 0,
    maxWritableSlots = 1,
    slots = customEq,
    writeOnly = writeOnly,
  )

val serialCatalog: List<SerialModel> =
  listOf(
    SerialModel(
      name = "Element IV",
      manufacturer = "JDS Labs",
      handler = HandlerId.JDS_LABS_SERIAL,
      vendorId = 0x152A,
      productId = 35066,
      config =
        ModelConfig(
          constraintsRef = "peq10Band12dBFullShelves",
          // 2 low shelves, 8 peaks and 2 high shelves.
          constraintsPatch = ConstraintsPatch(maxFilters = 12),
          baudRate = 115_200,
          firstWritableSlot = 0,
          maxWritableSlots = 1,
          slots = slots(0 to "Headphones", 1 to "RCA"),
        ),
    ),
    SerialModel(
      name = "FiiO Audio DSP",
      manufacturer = "FiiO",
      handler = HandlerId.FIIO_SERIAL,
      vendorId = 6790,
      productId = 21971,
      config =
        ModelConfig(
          constraintsRef = "peq10Band12dBFullShelves",
          baudRate = 57_600,
          firstWritableSlot = 160,
          maxWritableSlots = 10,
          disabledPresetId = 240,
          slots = fiioSerialSlots,
        ),
    ),
    SerialModel(
      name = "Nothing Headphones",
      manufacturer = "Nothing",
      handler = HandlerId.NOTHING_SERIAL,
      serviceUuid = NOTHING_SERVICE,
      bluetoothName = "nothing headphone",
      config =
        ModelConfig(
          constraintsRef = "peq8Band12dBFullShelves",
          baudRate = 9_600,
          firstWritableSlot = 5,
          maxWritableSlots = 1,
          slots =
            slots(
              0 to "Balanced",
              1 to "Voice",
              2 to "More Treble",
              3 to "More Bass",
              5 to "Custom",
            ),
        ),
    ),
    SerialModel(
      name = "FiiO EH11",
      manufacturer = "FiiO",
      handler = HandlerId.FIIO_SPP,
      serviceUuid = SPP_SERVICE,
      bluetoothName = "eh11",
      config = bluetoothSerial("peq10Band20dBFullShelves", 115_200),
    ),
    SerialModel(
      name = "FiiO EH13",
      manufacturer = "FiiO",
      handler = HandlerId.FIIO_SPP,
      serviceUuid = SPP_SERVICE,
      bluetoothName = "eh13",
      config = bluetoothSerial("peq10Band20dBFullShelves", 115_200),
    ),
    SerialModel(
      name = "Tanchjim Rita",
      manufacturer = "Tanchjim",
      handler = HandlerId.RITA_SERIAL,
      serviceUuid = SPP_SERVICE,
      bluetoothName = "tanchjim",
      config = bluetoothSerial("peq12Band15dBFullShelves", 9_600, peakingOnly = true),
    ),
    SerialModel(
      name = "Moondrop Edge",
      manufacturer = "Moondrop",
      handler = HandlerId.MOONDROP_EDGE_SERIAL,
      serviceUuid = SPP_SERVICE,
      bluetoothName = "moondrop edge",
      config = bluetoothSerial("peq5Band12dBFullShelves", 115_200, peakingOnly = true),
    ),
    SerialModel(
      name = "EarFun Tune Pro",
      manufacturer = "EarFun",
      handler = HandlerId.EARFUN_SERIAL,
      serviceUuid = SPP_SERVICE,
      bluetoothName = "earfun tune",
      config = bluetoothSerial("peq10Band12dBPkOnlyNoPregain", 115_200, writeOnly = true),
    ),
    SerialModel(
      name = "Edifier W830NB",
      manufacturer = "Edifier",
      handler = HandlerId.EDIFIER_SERIAL,
      serviceUuid = SPP_SERVICE,
      bluetoothName = "w830nb",
      config = bluetoothSerial("peq4Band6dBPkOnlyNoPregain", 115_200, writeOnly = true),
    ),
    // devicePEQ ships this handler without a catalog entry, so it stays marked experimental.
    SerialModel(
      name = "Airoha headphones (Audeze Maxwell)",
      manufacturer = "Airoha",
      handler = HandlerId.AIROHA_SERIAL,
      serviceUuid = SPP_SERVICE,
      bluetoothName = "audeze maxwell",
      config =
        ModelConfig(
          constraintsRef = "peq10Band12dBPkOnlyNoPregain",
          baudRate = 115_200,
          firstWritableSlot = 0,
          maxWritableSlots = 4,
          slots = airohaPresets,
          experimental = true,
        ),
    ),
  )

private val fiioSerialSlots
  get() =
    slots(
      240 to "BYPASS",
      0 to "Jazz",
      1 to "Pop",
      2 to "Rock",
      3 to "Dance",
      4 to "R&B",
      5 to "Classic",
      6 to "Hip Hop",
      8 to "Retro",
      9 to "De-essing-1",
      10 to "De-essing-2",
      160 to "USER1",
      161 to "USER2",
      162 to "USER3",
      163 to "USER4",
      164 to "USER5",
      165 to "USER6",
      166 to "USER7",
      167 to "USER8",
      168 to "USER9",
      169 to "USER10",
    )

private val airohaPresets
  get() = slots(0 to "Preset 1", 1 to "Preset 2", 2 to "Preset 3", 3 to "Preset 4")

val bleCatalog: List<BleFamily> =
  listOf(
    BleFamily(
      manufacturer = "Walkplay",
      handler = HandlerId.WALKPLAY_BLE,
      advertisedServices =
        listOf(
          "0000ff16-0000-1000-8000-00805f9b34fb",
          "0000ff17-0000-1000-8000-00805f9b34fb",
        ),
      gatt =
        BleGatt(
          services =
            listOf(
              "0000ff12-0000-1000-8000-00805f9b34fb",
              "0000ab00-0000-1000-8000-00805f9b34fb",
            )
        ),
      config =
        ModelConfig(
          constraintsRef = "walkplayPeq8Band10dBFullShelves",
          constraintsPatch = ConstraintsPatch(supportsRead = false),
          writeOnly = true,
          firstWritableSlot = 101,
          maxWritableSlots = 1,
          experimental = true,
          slots = slots(101 to "Custom"),
          extrasPatch =
            ExtrasPatch(
              gainMode = true,
              denoise = true,
              dacBalance = false,
              dacWorkMode = false,
            ),
        ),
    ),
    BleFamily(
      manufacturer = "FiiO",
      handler = HandlerId.FIIO_BLE,
      namePrefix = "FIIO",
      models = listOf("FIIO EH11", "FIIO EH13"),
      gatt =
        BleGatt(
          services = listOf("00001100-04a5-1000-1000-40ed981a04a5"),
          writeUuid = "00001101-04a5-1000-1000-40ed981a04a5",
          notifyUuid = "00001102-04a5-1000-1000-40ed981a04a5",
        ),
      config =
        ModelConfig(
          constraintsRef = "bleExtras",
          firstWritableSlot = 0,
          maxWritableSlots = 1,
          slots = customEq,
        ),
    ),
    BleFamily(
      manufacturer = "Audeze",
      handler = HandlerId.AIROHA_BLE,
      namePrefix = "Audeze Maxwell",
      models = listOf("Audeze Maxwell"),
      advertisedServices = listOf("5052494d-2dab-0341-6972-6f6861424c45"),
      gatt =
        BleGatt(
          services = listOf("5052494d-2dab-0341-6972-6f6861424c45"),
          writeUuid = "43484152-2dab-3241-6972-6f6861424c45",
          notifyUuid = "43484152-2dab-3141-6972-6f6861424c45",
        ),
      config =
        ModelConfig(
          constraintsRef = "peq10Band12dBPkOnlyNoPregain",
          firstWritableSlot = 0,
          maxWritableSlots = 4,
          slots = airohaPresets,
        ),
    ),
  )

val networkCatalog: List<NetworkModel> =
  listOf(
    NetworkModel(
      name = "WiiM",
      manufacturer = "WiiM",
      handler = HandlerId.WIIM_NETWORK,
      config =
        ModelConfig(
          constraintsRef = "peq10Band12dBFullShelves",
          firstWritableSlot = 0,
          maxWritableSlots = 1,
          slots = customEq,
        ),
    ),
    NetworkModel(
      name = "Luxsin X9",
      manufacturer = "Luxsin",
      handler = HandlerId.LUXSIN_NETWORK,
      config =
        ModelConfig(
          constraintsRef = "peq10Band12dBAllFilters",
          firstWritableSlot = 0,
          maxWritableSlots = 1,
        ),
    ),
  )
