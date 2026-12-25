package dev.duddex.obxf

import org.junit.Assert.assertEquals
import org.junit.Test

class MidiParserTest {
    private val received = mutableListOf<List<Int>>()
    private val parser = MidiParser { status, data1, data2 -> received += listOf(status, data1, data2) }

    private fun send(vararg bytes: Int) {
        val padded = byteArrayOf(0x55) + bytes.map { it.toByte() } + 0x55
        parser.parse(padded, 1, bytes.size)
    }

    private fun expect(vararg messages: List<Int>) = assertEquals(messages.toList(), received)

    @Test
    fun severalMessagesInOnePacket() {
        send(0x90, 60, 100, 0x80, 60, 0)
        expect(listOf(0x90, 60, 100), listOf(0x80, 60, 0))
    }

    @Test
    fun messageSplitAcrossPackets() {
        send(0x91)
        send(60)
        send(100)
        expect(listOf(0x91, 60, 100))
    }

    @Test
    fun runningStatus() {
        send(0x90, 60, 100, 64, 90, 60, 0)
        expect(listOf(0x90, 60, 100), listOf(0x90, 64, 90), listOf(0x90, 60, 0))
    }

    @Test
    fun oneByteMessagesDontSwallowTheNext() {
        send(0xC0, 5, 0xD0, 80, 0x90, 60, 100)
        expect(listOf(0xC0, 5, 0), listOf(0xD0, 80, 0), listOf(0x90, 60, 100))
    }

    @Test
    fun clockInsideAMessage() {
        send(0x90, 0xF8, 60, 0xFE, 100)
        expect(listOf(0x90, 60, 100))
    }

    @Test
    fun sysexIsSkippedAndEndsRunningStatus() {
        send(0x90, 60, 100, 0xF0, 1, 2, 3, 4, 0xF7, 5, 6, 0xB0, 64, 127)
        expect(listOf(0x90, 60, 100), listOf(0xB0, 64, 127))
    }
}
