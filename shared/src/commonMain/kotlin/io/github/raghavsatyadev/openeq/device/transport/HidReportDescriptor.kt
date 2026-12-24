package io.github.raghavsatyadev.openeq.device.transport

/** What a HID report descriptor says about its reports. Lengths leave the report id out. */
data class HidReportLayout(
  val usagePages: Set<Int>,
  val numbered: Boolean,
  val inputs: Map<Int, Int>,
  val outputs: Map<Int, Int>,
  val features: Map<Int, Int>,
) {
  val hasVendorPage: Boolean
    get() = usagePages.any { it >= VENDOR_PAGE }

  companion object {
    const val VENDOR_PAGE = 0xFF00

    fun parse(descriptor: ByteArray): HidReportLayout {
      val pages = mutableSetOf<Int>()
      val bits = List(3) { mutableMapOf<Int, Int>() }
      val stack = mutableListOf<Globals>()
      var globals = Globals()
      var numbered = false
      var depth = 0
      var i = 0
      while (i < descriptor.size) {
        val prefix = descriptor.u8(i)
        if (prefix == LONG_ITEM) {
          i += 3 + descriptor.u8(i + 1)
          continue
        }
        val length = (prefix and 3).let { if (it == 3) 4 else it }
        var value = 0
        for (k in 0 until length) value = value or (descriptor.u8(i + 1 + k) shl (8 * k))
        when (prefix and 0xFC) {
          0x04 -> globals = globals.copy(page = value and 0xFFFF)
          0x74 -> globals = globals.copy(size = value)
          0x84 -> {
            globals = globals.copy(id = value and 0xFF)
            numbered = true
          }
          0x94 -> globals = globals.copy(count = value)
          0xA4 -> stack += globals
          0xB4 -> stack.removeLastOrNull()?.let { globals = it }
          0xA0 -> {
            if (depth == 0) pages += globals.page
            depth++
          }
          0xC0 -> depth--
          0x80 -> bits[0].add(globals)
          0x90 -> bits[1].add(globals)
          0xB0 -> bits[2].add(globals)
        }
        i += 1 + length
      }
      val lengths = bits.map { m -> m.mapValues { (it.value + 7) / 8 } }
      return HidReportLayout(pages, numbered, lengths[0], lengths[1], lengths[2])
    }

    private fun MutableMap<Int, Int>.add(g: Globals) {
      this[g.id] = (this[g.id] ?: 0) + g.size * g.count
    }

    private const val LONG_ITEM = 0xFE
  }

  private data class Globals(
    val page: Int = 0,
    val size: Int = 0,
    val count: Int = 0,
    val id: Int = 0,
  )
}
