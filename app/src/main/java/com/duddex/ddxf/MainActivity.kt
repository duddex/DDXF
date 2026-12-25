package com.duddex.ddxf

import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothDevice
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

/** Pick a preset, play it by touch or MIDI, watch the load and latency. */
class MainActivity : Activity() {
    private class Category(val name: String, val presets: List<String>)

    private lateinit var settings: SharedPreferences
    private lateinit var categories: List<Category>
    private lateinit var categoryPicker: Spinner
    private lateinit var presetPicker: Spinner
    private lateinit var sliders: List<SoundSlider>
    private lateinit var keyboard: KeyboardView
    private lateinit var status: TextView
    private lateinit var midi: MidiInput

    private var category = -1
    private var preset = -1

    private val refreshStatus = object : Runnable {
        override fun run() {
            val text = NativeSynth.status() + "\n" + midiStatus()
            status.text = text
            // adb shell setprop log.tag.DDXF DEBUG
            if (Log.isLoggable("DDXF", Log.DEBUG)) Log.d("DDXF", text.replace('\n', ' '))
            status.postDelayed(this, 250)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        settings = getPreferences(MODE_PRIVATE)
        midi = MidiInput(this, settings, ::onProgramChange)
        keyboard = KeyboardView(this)
        status = TextView(this)
        categoryPicker = Spinner(this)
        presetPicker = Spinner(this)
        sliders = listOf("Cutoff", "Resonance", "Attack", "Release")
            .mapIndexed { index, name -> SoundSlider(this, index, name) }
        NativeSynth.setHighQuality(settings.getBoolean("highQuality", false))

        categories = assets.list(PATCHES).orEmpty().sorted().map { name ->
            Category(name, assets.list("$PATCHES/$name").orEmpty()
                .filter { it.endsWith(EXTENSION) }.map { it.removeSuffix(EXTENSION) }.sorted())
        }.filter { it.presets.isNotEmpty() }

        categoryPicker.adapter = adapterOf(categories.map { it.name })
        restorePreset()

        // these also report selections made in code, by which time nothing is left to change
        categoryPicker.onSelect { if (it != category) select(it, 0) }
        presetPicker.onSelect { if (it != preset) select(category, it) }

        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(categoryPicker, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(presetPicker, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.4f))
            addView(CheckBox(context).apply {
                text = "HQ"
                isChecked = settings.getBoolean("highQuality", false)
                setOnCheckedChangeListener { _, on ->
                    settings.edit().putBoolean("highQuality", on).apply()
                    NativeSynth.setHighQuality(on)
                }
            })
            addView(button("MIDI") { chooseMidiDevices() })
            addView(button("Oct −") { keyboard.octave-- })
            addView(button("Oct +") { keyboard.octave++ })
            addView(button("Panic") {
                keyboard.releaseAll()
                NativeSynth.panic()
            })
            addView(button("Info") { AboutDialog(context).show() })
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(controls)
            addView(soundRow())
            addView(status)
            addView(keyboard, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            fitsSystemWindows = true
        }
        setContentView(root)
    }

    override fun onStart() {
        super.onStart()
        if (!NativeSynth.start()) toast("Can't open the audio output")
        midi.start()
        status.post(refreshStatus)
    }

    override fun onStop() {
        status.removeCallbacks(refreshStatus)
        keyboard.releaseAll()
        midi.stop()
        NativeSynth.panic()
        NativeSynth.stop()
        super.onStop()
    }

    private fun soundRow() = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        sliders.forEach { addView(it, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)) }

        var toFilter = settings.getBoolean("wheelToFilter", false)
        val wheel = Button(context)
        fun update() {
            wheel.text = if (toFilter) "Mod: Filter" else "Mod: Vibrato"
            NativeSynth.setWheelToFilter(toFilter)
        }
        wheel.setOnClickListener {
            toFilter = !toFilter
            settings.edit().putBoolean("wheelToFilter", toFilter).apply()
            update()
        }
        update()
        addView(wheel)
    }

    private fun select(newCategory: Int, newPreset: Int) {
        if (newCategory != category) {
            category = newCategory
            categoryPicker.setSelection(newCategory)
            presetPicker.adapter = adapterOf(categories[newCategory].presets)
        }
        preset = newPreset
        presetPicker.setSelection(newPreset)

        val categoryName = categories[newCategory].name
        val presetName = categories[newCategory].presets[newPreset]
        val file = assets.open("$PATCHES/$categoryName/$presetName$EXTENSION").use { it.readBytes() }
        val values = NativeSynth.loadPatch(file)
        if (values == null) toast("Can't load $presetName")
        else sliders.forEachIndexed { index, slider -> slider.show(values[index]) }
        if (Log.isLoggable("DDXF", Log.DEBUG)) Log.d("DDXF", "Preset $categoryName/$presetName")
        settings.edit().putString("category", categoryName).putString("preset", presetName).apply()
    }

    private fun restorePreset() {
        val savedCategory = categories.indexOfFirst { it.name == settings.getString("category", null) }
            .coerceAtLeast(0)
        val savedPreset = categories[savedCategory].presets
            .indexOf(settings.getString("preset", null)).coerceAtLeast(0)
        select(savedCategory, savedPreset)
    }

    /** Bank 0 is the category on screen, the banks from 1 are the categories in order. */
    private fun onProgramChange(bank: Int, program: Int) {
        val target = if (bank == 0) category else bank - 1
        val presets = categories.getOrNull(target)?.presets ?: return
        if (program in presets.indices) select(target, program)
    }

    private fun midiStatus(): String {
        val names = midi.connectedNames
        if (names.isEmpty()) return "MIDI: no device connected"
        val message = midi.latestMessage()?.let { "   $it" }.orEmpty()
        return "MIDI: ${names.joinToString()}$message"
    }

    private fun chooseMidiDevices() {
        val sources = midi.sources
        val dialog = AlertDialog.Builder(this).setTitle("Play from").setPositiveButton("Done", null)
        if (midi.bluetooth.isSupported) dialog.setNeutralButton("Bluetooth") { _, _ -> findBluetoothDevices() }
        if (sources.isEmpty()) {
            dialog.setMessage("No MIDI devices found. Connect one by USB and it will play right away, or search for a Bluetooth device.")
        } else {
            dialog.setMultiChoiceItems(
                sources.map { it.name }.toTypedArray(),
                sources.map { it.enabled }.toBooleanArray()
            ) { _, index, on -> midi.setEnabled(sources[index].info, on) }
        }
        dialog.show()
    }

    private fun findBluetoothDevices() {
        val bluetooth = midi.bluetooth
        if (!bluetooth.isAllowed) {
            requestPermissions(BluetoothSearch.PERMISSIONS, BLUETOOTH_REQUEST)
            return
        }
        if (!bluetooth.isReady) {
            toast("Turn on Bluetooth first")
            return
        }

        val found = mutableListOf<BluetoothDevice>()
        val names = ArrayAdapter<String>(this, android.R.layout.simple_list_item_1)
        AlertDialog.Builder(this).setTitle("Searching for Bluetooth MIDI…")
            .setAdapter(names) { _, index ->
                val name = names.getItem(index)
                toast("Connecting to $name")
                midi.connectBluetooth(found[index]) { toast("Can't connect to $name") }
            }
            .setNegativeButton("Cancel", null)
            .setOnDismissListener { midi.awaitBluetooth() }
            .show()
        bluetooth.findAll { device, name ->
            if (device !in found) {
                found += device
                names.add(name)
            }
        }
    }

    override fun onRequestPermissionsResult(request: Int, permissions: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(request, permissions, results)
        if (request != BLUETOOTH_REQUEST) return
        if (midi.bluetooth.isAllowed) findBluetoothDevices()
        else toast("DDXF can't search for Bluetooth devices without this permission")
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        // leaves more room for the preset names
        minWidth = 0
        minimumWidth = 0
        setOnClickListener { action() }
    }

    private fun adapterOf(items: List<String>) =
        ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)

    private fun Spinner.onSelect(action: (Int) -> Unit) {
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) =
                action(position)

            override fun onNothingSelected(parent: AdapterView<*>) = Unit
        }
    }

    private companion object {
        const val BLUETOOTH_REQUEST = 1
        const val PATCHES = "Patches"
        const val EXTENSION = ".fxp"
    }
}
