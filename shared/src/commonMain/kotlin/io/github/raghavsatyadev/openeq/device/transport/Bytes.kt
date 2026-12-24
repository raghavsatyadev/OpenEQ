package io.github.raghavsatyadev.openeq.device.transport

/** Packet building and reading. Values wrap to their width like the protocols expect. */
fun bytes(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }

fun List<Int>.toBytes(): ByteArray = ByteArray(size) { this[it].toByte() }

/** Unsigned byte at [i], or 0 past the end: short replies are common. */
fun ByteArray.u8(i: Int): Int = if (i in indices) this[i].toInt() and 0xFF else 0

fun ByteArray.i8(i: Int): Int = if (i in indices) this[i].toInt() else 0

fun ByteArray.u16le(i: Int): Int = u8(i) or (u8(i + 1) shl 8)

fun ByteArray.u16be(i: Int): Int = (u8(i) shl 8) or u8(i + 1)

fun ByteArray.i16le(i: Int): Int = u16le(i).toShort().toInt()

fun ByteArray.i16be(i: Int): Int = u16be(i).toShort().toInt()

fun ByteArray.i32le(i: Int): Int = u16le(i) or (u16le(i + 2) shl 16)

fun ByteArray.i32be(i: Int): Int = (u16be(i) shl 16) or u16be(i + 2)

fun ByteArray.f32le(i: Int): Float = Float.fromBits(i32le(i))

/** Growable little packet writer. */
class PacketBuilder {
  private val out = ArrayList<Byte>(64)

  val size: Int
    get() = out.size

  fun u8(vararg values: Int) = apply { values.forEach { out.add(it.toByte()) } }

  fun raw(data: ByteArray) = apply { data.forEach { out.add(it) } }

  fun u16le(v: Int) = u8(v, v shr 8)

  fun u16be(v: Int) = u8(v shr 8, v)

  fun i32le(v: Int) = u8(v, v shr 8, v shr 16, v shr 24)

  fun i32be(v: Int) = u8(v shr 24, v shr 16, v shr 8, v)

  fun f32le(v: Float) = i32le(v.toRawBits())

  fun build(): ByteArray = out.toByteArray()

  /** The packet filled with zeros up to [length]. */
  fun build(length: Int): ByteArray = build().copyOf(maxOf(length, size))
}

inline fun packet(block: PacketBuilder.() -> Unit): ByteArray = PacketBuilder().apply(block).build()

/** Saturating JavaScript-style Math.round into Int (never wraps >= 2^31 into negative). */
fun Double.round(): Int {
  if (!isFinite()) return 0
  return kotlin.math.floor(this + 0.5).coerceIn(Int.MIN_VALUE.toDouble(), Int.MAX_VALUE.toDouble()).toInt()
}

fun ByteArray.startsWith(vararg prefix: Int): Boolean =
  size >= prefix.size && prefix.indices.all { u8(it) == prefix[it] }

fun ByteArray.toHex(limit: Int = 64): String =
  take(limit).joinToString(" ") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') } +
    if (size > limit) " (+${size - limit})" else ""
