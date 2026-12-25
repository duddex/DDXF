package com.duddex.ddxf

import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.SharedPreferences
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiReceiver
import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicInteger

/**
 * Plays the synth from MIDI devices. USB hardware connects by itself; devices that other apps
 * offer only on request, since opening one starts that app. Bluetooth devices have to be
 * connected once and then connect whenever they are in range. Call it from the main thread.
 */
class MidiInput(
    context: Context,
    private val settings: SharedPreferences,
    /** On the main thread. Bank is 0 until the device sends a bank select. */
    private val onProgramChange: (bank: Int, program: Int) -> Unit,
    /** On the main thread, for showing the notes; the synth already has them. */
    private val onNote: (note: Int, on: Boolean) -> Unit,
    private val onAllNotesOff: () -> Unit,
    /** On the main thread, for showing the cutoff that CC 74 has set. */
    private val onCutoff: (value: Float) -> Unit
) {
    class Source(val info: MidiDeviceInfo, val name: String, val enabled: Boolean)

    private val manager = context.getSystemService(MidiManager::class.java)
    private val mainThread = Handler(Looper.getMainLooper())
    private val open = mutableMapOf<Int, MidiDevice>()
    private var running = false

    val bluetooth = BluetoothSearch(context)
    // addresses of Bluetooth devices on their way to being opened
    private val opening = mutableSetOf<String>()
    private var remembered: Set<String>
        get() = settings.getStringSet("bluetooth", null).orEmpty()
        set(value) = settings.edit().putStringSet("bluetooth", value).apply()

    // the latest message packed into an int, 0 for none
    @Volatile
    private var latest = 0

    /** Changes whenever something arrives; which number it is doesn't matter. */
    @Volatile
    var messageCount = 0
        private set

    /** Whether CC 74 turns the cutoff knob. */
    @Volatile
    var cc74ToCutoff = false
    private val cutoffMax = NativeSynth.sliderMax(CUTOFF)
    // the latest one not shown yet, or -1; it can change faster than the screen
    private val newCutoff = AtomicInteger(-1)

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
        awaitBluetooth()
    }

    fun stop() {
        running = false
        bluetooth.stop()
        manager?.unregisterDeviceCallback(callback)
        open.keys.toList().forEach(::disconnect)
    }

    fun setEnabled(info: MidiDeviceInfo, enabled: Boolean) {
        val address = addressOf(info)
        if (address == null) settings.edit().putBoolean(settingFor(info), enabled).apply()
        else remembered = if (enabled) remembered + address else remembered - address
        if (enabled) connect(info) else disconnect(info.id)
        awaitBluetooth()
    }

    /** Connects a device that [bluetooth] found, now and whenever it is in range again. */
    fun connectBluetooth(device: BluetoothDevice, onFailure: () -> Unit) {
        remembered += device.address
        openBluetooth(device, onFailure)
        awaitBluetooth()
    }

    /** Waits for the remembered Bluetooth devices that aren't connected. */
    fun awaitBluetooth() {
        if (!running) return
        val missing = remembered - open.values.mapNotNull { addressOf(it.info) }.toSet() - opening
        if (missing.isEmpty()) bluetooth.stop()
        else bluetooth.waitFor(missing) { device, _ ->
            openBluetooth(device) {}
            awaitBluetooth()
        }
    }

    private fun openBluetooth(device: BluetoothDevice, onFailure: () -> Unit) {
        val address = device.address
        if (manager == null || !opening.add(address)) return
        // Android doesn't always say when it fails
        val giveUp = Runnable {
            opening.remove(address)
            onFailure()
            awaitBluetooth()
        }
        mainThread.postDelayed(giveUp, BLUETOOTH_TIMEOUT)
        manager.openBluetoothDevice(device, { opened ->
            mainThread.removeCallbacks(giveUp)
            if (opened != null) use(opened)
            if (opening.remove(address) && opened == null) onFailure()
            awaitBluetooth()
        }, mainThread)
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
        addressOf(info)?.let { it in remembered }
            ?: settings.getBoolean(settingFor(info), info.type != MidiDeviceInfo.TYPE_VIRTUAL)

    @Suppress("DEPRECATION") // the replacement needs API 33
    private fun addressOf(info: MidiDeviceInfo): String? =
        info.properties.getParcelable<BluetoothDevice>(MidiDeviceInfo.PROPERTY_BLUETOOTH_DEVICE)
            ?.address

    private fun connect(info: MidiDeviceInfo) {
        if (info.outputPortCount == 0 || info.id in open || !isEnabled(info)) return
        manager?.openDevice(info, { device -> if (device != null) use(device) }, mainThread)
    }

    private fun use(device: MidiDevice) {
        val info = device.info
        if (!running || info.id in open || !isEnabled(info)) {
            device.close()
            return
        }
        open[info.id] = device
        for (port in 0 until info.outputPortCount) {
            device.openOutputPort(port)?.connect(Receiver())
        }
    }

    private fun disconnect(id: Int) {
        val device = open.remove(id) ?: return
        device.close()
        // its note-offs won't come any more
        NativeSynth.midi(0xB0, 123, 0)
        onAllNotesOff()
        awaitBluetooth()
    }

    private inner class Receiver : MidiReceiver() {
        private var bankHigh = 0
        private var bankLow = 0
        private val parser = MidiParser(::handle)

        override fun onSend(data: ByteArray, offset: Int, count: Int, timestamp: Long) =
            parser.parse(data, offset, count)

        private fun handle(status: Int, data1: Int, data2: Int) {
            messageCount++
            latest = status shl 16 or (data1 shl 8) or data2
            when {
                status and 0xF0 == 0xC0 -> {
                    // devices disagree on which half carries a small bank number
                    val bank = if (bankHigh != 0) bankHigh else bankLow
                    mainThread.post { onProgramChange(bank, data1) }
                }
                status and 0xF0 == 0xB0 && data1 == 0 -> bankHigh = data2
                status and 0xF0 == 0xB0 && data1 == 32 -> bankLow = data2
                status and 0xF0 == 0xB0 && data1 == 74 -> if (cc74ToCutoff) setCutoff(data2)
                else -> {
                    NativeSynth.midi(status, data1, data2)
                    showNote(status, data1, data2)
                }
            }
        }

        private fun setCutoff(data: Int) {
            NativeSynth.setSlider(CUTOFF, data / 127f * cutoffMax)
            if (newCutoff.getAndSet(data) < 0) {
                mainThread.post {
                    val latest = newCutoff.getAndSet(-1)
                    if (cc74ToCutoff) onCutoff(latest / 127f * cutoffMax)
                }
            }
        }

        private fun showNote(status: Int, data1: Int, data2: Int) {
            when (status and 0xF0) {
                0x80 -> mainThread.post { onNote(data1, false) }
                0x90 -> mainThread.post { onNote(data1, data2 > 0) }
                0xB0 -> if (data1 == 120 || data1 == 123) mainThread.post { onAllNotesOff() }
            }
        }
    }

    private companion object {
        const val CUTOFF = 0 // in Patch::Slider
        const val BLUETOOTH_TIMEOUT = 20_000L
    }
}
