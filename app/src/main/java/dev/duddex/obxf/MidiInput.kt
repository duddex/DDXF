package dev.duddex.obxf

import android.content.Context
import android.content.SharedPreferences
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiReceiver
import android.os.Handler
import android.os.Looper

/**
 * Plays the synth from MIDI devices. Hardware connects by itself; devices that other apps
 * offer only on request, since opening one starts that app. Call it from the main thread.
 */
class MidiInput(
    context: Context,
    private val settings: SharedPreferences,
    /** On the main thread. Bank is 0 until the device sends a bank select. */
    private val onProgramChange: (bank: Int, program: Int) -> Unit
) {
    class Source(val info: MidiDeviceInfo, val name: String, val enabled: Boolean)

    private val manager = context.getSystemService(MidiManager::class.java)
    private val mainThread = Handler(Looper.getMainLooper())
    private val open = mutableMapOf<Int, MidiDevice>()
    private var running = false

    // the latest message packed into an int, 0 for none
    @Volatile
    private var latest = 0

    private val callback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(info: MidiDeviceInfo) = connect(info)
        override fun onDeviceRemoved(info: MidiDeviceInfo) = disconnect(info.id)
    }

    /** Everything that can send MIDI to this app. */
    val sources: List<Source>
        @Suppress("DEPRECATION") // the replacement needs API 33
        get() = manager?.devices.orEmpty()
            .filter { it.outputPortCount > 0 }
            .map { Source(it, nameOf(it), isEnabled(it)) }

    val connectedNames: List<String>
        get() = open.values.map { nameOf(it.info) }

    @Suppress("DEPRECATION") // the replacement needs API 33
    fun start() {
        val midi = manager ?: return
        running = true
        midi.registerDeviceCallback(callback, mainThread)
        sources.forEach { connect(it.info) }
    }

    fun stop() {
        running = false
        manager?.unregisterDeviceCallback(callback)
        open.keys.toList().forEach(::disconnect)
    }

    fun setEnabled(info: MidiDeviceInfo, enabled: Boolean) {
        settings.edit().putBoolean(settingFor(info), enabled).apply()
        if (enabled) connect(info) else disconnect(info.id)
    }

    fun latestMessage(): String? {
        val message = latest
        if (message == 0) return null
        val data1 = message shr 8 and 0x7F
        val data2 = message and 0x7F
        val channel = (message shr 16 and 0x0F) + 1
        val text = when (message shr 16 and 0xF0) {
            0x80 -> "note $data1 off"
            0x90 -> if (data2 > 0) "note $data1 velocity $data2" else "note $data1 off"
            0xA0 -> "note $data1 pressure $data2"
            0xB0 -> "CC $data1 = $data2"
            0xC0 -> "program ${data1 + 1}"
            0xD0 -> "pressure $data1"
            else -> "pitch bend ${(data2 shl 7 or data1) - 8192}"
        }
        return "$text, channel $channel"
    }

    private fun nameOf(info: MidiDeviceInfo): String {
        val properties = info.properties
        return properties.getString(MidiDeviceInfo.PROPERTY_NAME)
            ?: properties.getString(MidiDeviceInfo.PROPERTY_PRODUCT)
            ?: "MIDI device ${info.id}"
    }

    private fun settingFor(info: MidiDeviceInfo) = "midi:${nameOf(info)}"

    private fun isEnabled(info: MidiDeviceInfo) =
        settings.getBoolean(settingFor(info), info.type != MidiDeviceInfo.TYPE_VIRTUAL)

    private fun connect(info: MidiDeviceInfo) {
        if (info.outputPortCount == 0 || info.id in open || !isEnabled(info)) return
        manager?.openDevice(info, { device ->
            if (device == null) return@openDevice
            if (!running || info.id in open || !isEnabled(info)) {
                device.close()
                return@openDevice
            }
            open[info.id] = device
            for (port in 0 until info.outputPortCount) {
                device.openOutputPort(port)?.connect(Receiver())
            }
        }, mainThread)
    }

    private fun disconnect(id: Int) {
        val device = open.remove(id) ?: return
        device.close()
        // its note-offs won't come any more
        NativeSynth.midi(0xB0, 123, 0)
    }

    private inner class Receiver : MidiReceiver() {
        private var bankHigh = 0
        private var bankLow = 0
        private val parser = MidiParser(::handle)

        override fun onSend(data: ByteArray, offset: Int, count: Int, timestamp: Long) =
            parser.parse(data, offset, count)

        private fun handle(status: Int, data1: Int, data2: Int) {
            latest = status shl 16 or (data1 shl 8) or data2
            when {
                status and 0xF0 == 0xC0 -> {
                    // devices disagree on which half carries a small bank number
                    val bank = if (bankHigh != 0) bankHigh else bankLow
                    mainThread.post { onProgramChange(bank, data1) }
                }
                status and 0xF0 == 0xB0 && data1 == 0 -> bankHigh = data2
                status and 0xF0 == 0xB0 && data1 == 32 -> bankLow = data2
                else -> NativeSynth.midi(status, data1, data2)
            }
        }
    }
}
