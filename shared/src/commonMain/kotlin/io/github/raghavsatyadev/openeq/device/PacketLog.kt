package io.github.raghavsatyadev.openeq.device

import io.github.raghavsatyadev.openeq.device.transport.toHex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** The last packets both ways, added to the diagnostics log when something goes wrong. */
internal class PacketLog {
  private val lines = MutableStateFlow(emptyList<String>())

  fun add(
    outgoing: Boolean,
    reportId: Int,
    data: ByteArray,
  ) {
    val shown = data.copyOf(minOf(data.size, SHOWN_BYTES)).toHex()
    val more = if (data.size > SHOWN_BYTES) " (${data.size} bytes)" else ""
    val line = "${if (outgoing) ">" else "<"} ${reportId.toString(16)}: $shown$more"
    lines.update { (it + line).takeLast(KEPT) }
  }

  fun clear() {
    lines.value = emptyList()
  }

  override fun toString(): String = lines.value.joinToString("\n")

  private companion object {
    const val KEPT = 40
    const val SHOWN_BYTES = 80
  }
}
