package io.github.raghavsatyadev.openeq.device.transport

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withTimeoutOrNull

/** USB host basics shared by the HID and serial transports. */
internal class AndroidUsb(private val context: Context) {
  val manager: UsbManager? = context.getSystemService(UsbManager::class.java)

  val status: TransportStatus
    get() =
      if (
        manager != null && context.packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
      ) {
        TransportStatus.Ready
      } else {
        TransportStatus.Unavailable("This phone cannot host USB devices")
      }

  val devices: List<UsbDevice>
    get() = manager?.deviceList?.values?.toList().orEmpty()

  /** Every device plugged in or out; the value is the one that left, or null. */
  val attachments: Flow<UsbDevice?> = callbackFlow {
    val receiver = receiver { intent ->
      trySend(intent.usbDevice.takeIf { intent.action == UsbManager.ACTION_USB_DEVICE_DETACHED })
    }
    val filter =
      IntentFilter(UsbManager.ACTION_USB_DEVICE_ATTACHED).apply {
        addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
      }
    // System broadcasts reach a receiver that is not exported.
    ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    awaitClose { context.unregisterReceiver(receiver) }
  }

  /** Shows Android's USB permission dialog when needed. */
  suspend fun requirePermission(device: UsbDevice) {
    val usb = manager ?: throw DeviceLinkException("This phone cannot host USB devices")
    if (usb.hasPermission(device)) return
    val granted = withTimeoutOrNull(PERMISSION_MS) { ask(usb, device) }
    if (granted != true && !usb.hasPermission(device)) {
      throw DeviceLinkException("Allow USB access to use this device")
    }
  }

  private suspend fun ask(
    usb: UsbManager,
    device: UsbDevice,
  ): Boolean {
    val answer = CompletableDeferred<Boolean>()
    val action = "${context.packageName}.USB_PERMISSION"
    val receiver = receiver { intent ->
      if (intent.usbDevice?.deviceName == device.deviceName) {
        answer.complete(intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false))
      }
    }
    ContextCompat.registerReceiver(
      context,
      receiver,
      IntentFilter(action),
      ContextCompat.RECEIVER_NOT_EXPORTED,
    )
    val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
    // Mutable: the system adds the answer to this intent. Bound to our own package.
    val reply =
      PendingIntent.getBroadcast(
        context,
        device.deviceId,
        Intent(action).setPackage(context.packageName),
        mutable or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    return try {
      usb.requestPermission(device, reply)
      answer.await()
    } finally {
      context.unregisterReceiver(receiver)
    }
  }

  private fun receiver(onReceive: (Intent) -> Unit) =
    object : BroadcastReceiver() {
      override fun onReceive(
        context: Context,
        intent: Intent,
      ) = onReceive(intent)
    }

  private val Intent.usbDevice: UsbDevice?
    get() = IntentCompat.getParcelableExtra(this, UsbManager.EXTRA_DEVICE, UsbDevice::class.java)

  private companion object {
    const val PERMISSION_MS = 60_000L
  }
}
