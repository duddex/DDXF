package dev.duddex.obxf

import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiReceiver
import android.os.Handler
import android.os.Looper

/** Plays the synth from every connected MIDI device. */
class MidiInput(context: Context) {
    private val manager = context.getSystemService(MidiManager::class.java)
    private val mainThread = Handler(Looper.getMainLooper())
    private val open = mutableMapOf<Int, MidiDevice>()
    private var running = false

    private val callback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(info: MidiDeviceInfo) = connect(info)
        override fun onDeviceRemoved(info: MidiDeviceInfo) {
            open.remove(info.id)?.close()
        }
    }

    @Suppress("DEPRECATION") // the replacements need API 33
    fun start() {
        val midi = manager ?: return
        running = true
        midi.registerDeviceCallback(callback, mainThread)
        midi.devices.forEach(::connect)
    }

    fun stop() {
        running = false
        manager?.unregisterDeviceCallback(callback)
        open.values.forEach { it.close() }
        open.clear()
    }

    private fun connect(info: MidiDeviceInfo) {
        if (info.outputPortCount == 0 || info.id in open) return
        manager?.openDevice(info, { device ->
            if (device == null) return@openDevice
            if (!running || info.id in open) {
                device.close()
                return@openDevice
            }
            open[info.id] = device
            for (port in 0 until info.outputPortCount) {
                device.openOutputPort(port)?.connect(Parser())
            }
        }, mainThread)
    }

    /** Splits the byte stream into messages; they may span or share packets. */
    private class Parser : MidiReceiver() {
        private var status = 0
        private var first = -1

        override fun onSend(data: ByteArray, offset: Int, count: Int, timestamp: Long) {
            for (i in offset until offset + count) {
                val byte = data[i].toInt() and 0xFF
                when {
                    byte >= 0xF8 -> Unit // realtime, may sit inside another message
                    byte >= 0x80 -> {
                        status = if (byte < 0xF0) byte else 0
                        first = -1
                    }
                    status == 0 -> Unit // sysex or an unknown start
                    status and 0xE0 == 0xC0 -> Unit // one-byte messages, not used
                    first < 0 -> first = byte
                    else -> {
                        NativeSynth.midi(status, first, byte)
                        first = -1
                    }
                }
            }
        }
    }
}
