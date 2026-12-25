package dev.duddex.obxf

/**
 * Splits a MIDI byte stream into channel messages, which may span or share packets.
 * The unused second byte of program change and channel pressure is 0.
 */
class MidiParser(private val onMessage: (status: Int, data1: Int, data2: Int) -> Unit) {
    private var status = 0
    private var first = -1

    fun parse(data: ByteArray, offset: Int, count: Int) {
        for (i in offset until offset + count) {
            val byte = data[i].toInt() and 0xFF
            when {
                byte >= 0xF8 -> Unit // realtime, may sit inside another message
                byte >= 0x80 -> {
                    status = if (byte < 0xF0) byte else 0
                    first = -1
                }
                status == 0 -> Unit // inside sysex, or joined mid-message
                status and 0xE0 == 0xC0 -> onMessage(status, byte, 0)
                first < 0 -> first = byte
                else -> {
                    onMessage(status, first, byte)
                    first = -1
                }
            }
        }
    }
}
