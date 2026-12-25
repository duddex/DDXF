package com.duddex.ddxf

import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothDevice
import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.RelativeSizeSpan
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Pick a preset, shape it with the knobs, play it by touch or MIDI. */
class MainActivity : Activity() {
    private lateinit var settings: SharedPreferences
    private lateinit var categories: List<Category>
    private lateinit var categoryName: TextView
    private lateinit var presetName: TextView
    private lateinit var knobs: List<Knob>
    private lateinit var filterTitle: TextView
    private lateinit var keyboard: KeyboardView
    private lateinit var midiButton: Chip
    private lateinit var status: TextView
    private lateinit var midi: MidiInput

    private var category = -1
    private var preset = -1
    private var seenMessages = 0

    private val refresh = object : Runnable {
        override fun run() {
            showMidiActivity()
            val debug = Log.isLoggable("DDXF", Log.DEBUG) // adb shell setprop log.tag.DDXF DEBUG
            if (debug || status.visibility == View.VISIBLE) {
                val text = NativeSynth.status().replace("\n", "   ") + "\n" + midiStatus()
                status.text = text
                if (debug) Log.d("DDXF", text.replace('\n', ' '))
            }
            status.postDelayed(this, 200)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        settings = getPreferences(MODE_PRIVATE)
        NativeSynth.setHighQuality(settings.getBoolean("highQuality", false))

        categories = assets.list(PATCHES).orEmpty().sorted().map { name ->
            Category(name, assets.list("$PATCHES/$name").orEmpty()
                .filter { it.endsWith(EXTENSION) }.map { it.removeSuffix(EXTENSION) }.sorted())
        }.filter { it.presets.isNotEmpty() }

        keyboard = KeyboardView(this)
        midi = MidiInput(this, settings, ::onProgramChange, keyboard::showMidiNote, keyboard::clearMidiNotes) {
            knobs[0].follow(it)
        }
        status = label("", 11f).apply {
            gravity = Gravity.START
            visibility = if (settings.getBoolean("performance", false)) View.VISIBLE else View.GONE
        }
        // in the order of Patch::Slider
        knobs = listOf(
            "Cutoff", "Resonance", "Env amount",
            "Filter attack", "Filter decay", "Filter sustain", "Filter release",
            "Amp attack", "Amp decay", "Amp sustain", "Amp release"
        ).mapIndexed { index, name -> Knob(this, index, name, if (index < 7) Style.AMBER else Style.TEAL) }

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(header(), LinearLayout.LayoutParams(MATCH_PARENT, dp(44)))
            addView(status, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4) })
            addView(knobArea(), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(6) })
            addView(strip(), LinearLayout.LayoutParams(MATCH_PARENT, dp(36)).apply { topMargin = dp(6) })
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Style.BACKGROUND)
            addView(controls, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1.7f))
            addView(keyboard, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        }
        // the controls keep clear of the camera, the keyboard uses the full width
        root.setOnApplyWindowInsetsListener { _, insets ->
            val cutout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) insets.displayCutout else null
            val side = maxOf(dp(12), cutout?.safeInsetLeft ?: 0, cutout?.safeInsetRight ?: 0)
            controls.setPadding(side, dp(8), side, dp(8))
            insets
        }
        setContentView(root)
        restorePreset()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.hideSystemBars()
    }

    override fun onStart() {
        super.onStart()
        if (!NativeSynth.start()) toast("Can't open the audio output")
        midi.start()
        status.post(refresh)
    }

    override fun onStop() {
        status.removeCallbacks(refresh)
        keyboard.releaseAll()
        midi.stop()
        NativeSynth.panic()
        NativeSynth.stop()
        super.onStop()
    }

    private fun header() = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        categoryName = label("", 14f)
        presetName = label("", 18f, Style.TEXT).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        val name = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), 0, dp(12), 0)
            background = card(radius = 10f)
            contentDescription = "Choose a preset"
            addView(categoryName)
            addView(presetName, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(12) })
            setOnClickListener { PresetBrowser(context, categories, category, preset, ::select).show() }
        }
        midiButton = Chip(context, "MIDI") { chooseMidiDevices() }

        val title = label("DDXF", 18f, Style.TEAL).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = 0.2f
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
        }
        addView(title, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
        addChip(Chip(context, "◀") { step(-1) }.apply { contentDescription = "Previous preset"; textSize = 17f })
        addView(name, LinearLayout.LayoutParams(0, MATCH_PARENT, 2.4f).apply { marginStart = dp(8) })
        addChip(Chip(context, "▶") { step(1) }.apply { contentDescription = "Next preset"; textSize = 17f })
        val right = LinearLayout(context).apply {
            gravity = Gravity.END
            addChip(midiButton)
            addChip(Chip(context, "⋮") { showMenu() }.apply { contentDescription = "More"; textSize = 20f })
        }
        addView(right, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
    }

    /** All knobs at once where there is room, otherwise one page for the filter and one for the amp. */
    private fun knobArea(): View {
        val filter = knobCard(knobs.subList(0, 3))
        val filterEnvelope = knobCard(knobs.subList(3, 7))
        val ampEnvelope = knobCard(knobs.subList(7, 11))

        // not the height, which is wrong when the app starts while the phone is held upright
        if (resources.configuration.smallestScreenWidthDp >= 600) {
            val envelopes = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(filterEnvelope, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
                addView(ampEnvelope, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(8) })
            }
            filterTitle = label("", 16f, Style.TEXT)
            val titledFilter = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = filter.background
                filter.background = null
                addView(filterTitle, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })
                addView(filter, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            }
            return LinearLayout(this).apply {
                addView(titledFilter, LinearLayout.LayoutParams(0, MATCH_PARENT, 3f))
                addView(envelopes, LinearLayout.LayoutParams(0, MATCH_PARENT, 4f).apply { marginStart = dp(8) })
            }
        }

        val filterPage = listOf(filter, filterEnvelope)
        val pages = mutableListOf<Chip>()
        fun choose(amp: Boolean) {
            filterPage.forEach { it.visibility = if (amp) View.GONE else View.VISIBLE }
            ampEnvelope.visibility = if (amp) View.VISIBLE else View.GONE
            pages.forEachIndexed { index, chip -> chip.isLit = (index == 1) == amp }
        }
        pages += Chip(this, "Filter") { choose(false) }
        pages += Chip(this, "Amp") { choose(true) }
        pages.forEach { it.setPadding(dp(4), 0, dp(4), 0) }
        filterTitle = pages[0]
        choose(false)

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(pages[0], LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(pages[1], LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(8) })
        }
        return LinearLayout(this).apply {
            addView(tabs, LinearLayout.LayoutParams(dp(96), MATCH_PARENT))
            addView(filter, LinearLayout.LayoutParams(0, MATCH_PARENT, 3f).apply { marginStart = dp(8) })
            addView(filterEnvelope, LinearLayout.LayoutParams(0, MATCH_PARENT, 4f).apply { marginStart = dp(8) })
            addView(ampEnvelope, LinearLayout.LayoutParams(0, MATCH_PARENT, 7f).apply { marginStart = dp(8) })
        }
    }

    private fun knobCard(contents: List<Knob>) = LinearLayout(this).apply {
        background = card()
        setPadding(dp(12), dp(6), dp(12), dp(6))
        contents.forEach { addView(it, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f)) }
    }

    /** What is about playing, right above the keys. */
    private fun strip() = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(label("Octave"))
        addChip(Chip(context, "−") { keyboard.octave-- }.apply { contentDescription = "Octave down"; textSize = 18f })
        addChip(Chip(context, "+") { keyboard.octave++ }.apply { contentDescription = "Octave up"; textSize = 18f })
        addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))

        addView(label("Mod wheel"))
        val choices = mutableListOf<Chip>()
        fun choose(toFilter: Boolean) {
            settings.edit().putBoolean("wheelToFilter", toFilter).apply()
            NativeSynth.setWheelToFilter(toFilter)
            choices.forEachIndexed { index, chip -> chip.isLit = (index == 1) == toFilter }
        }
        choices += Chip(context, "Vibrato") { choose(false) }
        choices += Chip(context, "Filter") { choose(true) }
        choices.forEach { addChip(it) }
        choose(settings.getBoolean("wheelToFilter", false))
        addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))

        addView(label("CC 74"))
        midi.cc74ToCutoff = settings.getBoolean("cc74ToCutoff", false)
        addChip(switch("Cutoff", "CC 74 to cutoff", "cc74ToCutoff") { on ->
            midi.cc74ToCutoff = on
            if (!on) knobs[0].stopFollowing()
        })
        addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))

        addChip(switch("HQ", "High quality", "highQuality", NativeSynth::setHighQuality))
        addChip(Chip(context, "Panic") {
            keyboard.releaseAll()
            keyboard.clearMidiNotes()
            NativeSynth.panic()
        })
    }

    /** A chip that is lit while its setting is on. */
    private fun switch(name: String, description: String, setting: String, onChange: (Boolean) -> Unit): Chip {
        lateinit var chip: Chip
        chip = Chip(this, name) {
            chip.isLit = !chip.isLit
            settings.edit().putBoolean(setting, chip.isLit).apply()
            onChange(chip.isLit)
        }
        chip.contentDescription = description
        chip.isLit = settings.getBoolean(setting, false)
        return chip
    }

    private fun LinearLayout.addChip(chip: Chip) =
        addView(chip, LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT).apply { marginStart = dp(8) })

    private fun showMenu() {
        val shown = status.visibility == View.VISIBLE
        val items = arrayOf(
            if (shown) "Hide performance info" else "Show performance info", "About and licenses"
        )
        AlertDialog.Builder(this).setItems(items) { _, index ->
            if (index == 0) {
                status.visibility = if (shown) View.GONE else View.VISIBLE
                settings.edit().putBoolean("performance", !shown).apply()
            } else {
                AboutDialog(this).show()
            }
        }.showFullScreen()
    }

    /** The next or previous preset, carrying on in the neighbouring category. */
    private fun step(by: Int) {
        val target = preset + by
        if (target in categories[category].presets.indices) return select(category, target)
        val neighbour = Math.floorMod(category + by, categories.size)
        select(neighbour, if (by > 0) 0 else categories[neighbour].presets.lastIndex)
    }

    private fun select(newCategory: Int, newPreset: Int) {
        category = newCategory
        preset = newPreset
        val group = categories[newCategory].name
        val name = categories[newCategory].presets[newPreset]
        categoryName.text = group
        presetName.text = name

        val file = assets.open("$PATCHES/$group/$name$EXTENSION").use { it.readBytes() }
        val values = NativeSynth.loadPatch(file)
        if (values == null) toast("Can't load $name")
        else {
            knobs.forEachIndexed { index, knob -> knob.show(values[index]) }
            showFilterType()
        }
        if (Log.isLoggable("DDXF", Log.DEBUG)) Log.d("DDXF", "Preset $group/$name")
        settings.edit().putString("category", group).putString("preset", name).apply()
    }

    private fun showFilterType() {
        val title = "Filter\n"
        filterTitle.text = SpannableString(title + NativeSynth.filterType()).apply {
            setSpan(RelativeSizeSpan(0.85f), title.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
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

    /** The MIDI button is coloured while a device is connected and lights up when it sends. */
    private fun showMidiActivity() {
        val messages = midi.messageCount
        midiButton.isLit = messages != seenMessages
        seenMessages = messages
        if (!midiButton.isLit && midi.connectedNames.isNotEmpty()) midiButton.setTextColor(Style.TEAL)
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
        dialog.showFullScreen()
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
            .showFullScreen()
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

    private companion object {
        const val BLUETOOTH_REQUEST = 1
        const val PATCHES = "Patches"
        const val EXTENSION = ".fxp"
    }
}
