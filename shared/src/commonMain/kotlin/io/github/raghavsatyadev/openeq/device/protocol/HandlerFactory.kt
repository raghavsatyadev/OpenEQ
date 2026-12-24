package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.HandlerId
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.HttpLink

/** The protocol [model] speaks, on an open [link]. */
fun createHandler(
  link: DeviceLink,
  model: ResolvedModel,
): DeviceHandler =
  when (model.handler) {
    HandlerId.WALKPLAY_HID -> WalkplayHidHandler(link, model)
    HandlerId.FIIO_HID -> FiioHidHandler(link, model)
    HandlerId.KT_MICRO_HID -> KtMicroHidHandler(link, model)
    HandlerId.MOONDROP_HID -> MoondropHidHandler(link, model)
    HandlerId.MOONDROP_OLD_HID -> MoondropOldHidHandler(link, model)
    HandlerId.QUDELIX_HID -> QudelixHidHandler(link, model)
    HandlerId.FOSI_HID -> FosiHidHandler(link, model)
    HandlerId.TOPPING_HID -> ToppingHidHandler(link, model)
    HandlerId.CONEXANT_HID -> ConexantHidHandler(link, model)
    HandlerId.JDS_LABS_SERIAL -> JdsLabsSerialHandler(link, model)
    HandlerId.FIIO_SERIAL -> FiioSerialHandler(link, model)
    HandlerId.FIIO_SPP -> FiioSppHandler(link, model)
    HandlerId.NOTHING_SERIAL -> NothingSerialHandler(link, model)
    HandlerId.EARFUN_SERIAL -> EarfunSerialHandler(link, model)
    HandlerId.EDIFIER_SERIAL -> EdifierSerialHandler(link, model)
    HandlerId.AIROHA_SERIAL -> AirohaSerialHandler(link, model)
    HandlerId.MOONDROP_EDGE_SERIAL -> MoondropEdgeSerialHandler(link, model)
    HandlerId.RITA_SERIAL -> RitaSerialHandler(link, model)
    HandlerId.WALKPLAY_BLE -> WalkplayBleHandler(link, model)
    HandlerId.FIIO_BLE -> FiioBleHandler(link, model)
    HandlerId.AIROHA_BLE -> AirohaBleHandler(link, model)
    HandlerId.WIIM_NETWORK -> WiimNetworkHandler(link as HttpLink, model)
    HandlerId.LUXSIN_NETWORK -> LuxsinNetworkHandler(link as HttpLink, model)
  }
