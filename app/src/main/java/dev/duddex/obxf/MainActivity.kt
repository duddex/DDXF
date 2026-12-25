package dev.duddex.obxf

import android.app.Activity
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

/** A test bench for the engine: pick a patch, play it, watch the load and latency. */
class MainActivity : Activity() {
    private lateinit var keyboard: KeyboardView
    private lateinit var status: TextView
    private lateinit var midi: MidiInput

    private val refreshStatus = object : Runnable {
        override fun run() {
            val text = NativeSynth.status()
            status.text = text
            // adb shell setprop log.tag.OB-Xf DEBUG
            if (Log.isLoggable("OB-Xf", Log.DEBUG)) Log.d("OB-Xf", text.replace('\n', ' '))
            status.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        midi = MidiInput(this)
        keyboard = KeyboardView(this)
        status = TextView(this)

        val patches = Spinner(this)
        val categories = Spinner(this)
        val names = assets.list(PATCHES).orEmpty().sorted()

        categories.adapter = adapterOf(names)
        categories.onSelect { category ->
            val files = assets.list("$PATCHES/${names[category]}").orEmpty()
                .filter { it.endsWith(".fxp") }.sorted()
            patches.adapter = adapterOf(files.map { it.removeSuffix(".fxp") })
            patches.onSelect { load("$PATCHES/${names[category]}/${files[it]}") }
        }

        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(categories, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(patches, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.4f))
            addView(CheckBox(context).apply {
                text = "HQ"
                setOnCheckedChangeListener { _, on -> NativeSynth.setHighQuality(on) }
            })
            addView(button("Oct −") { keyboard.octave-- })
            addView(button("Oct +") { keyboard.octave++ })
            addView(button("Panic") {
                keyboard.releaseAll()
                NativeSynth.panic()
            })
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(controls)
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

    private fun load(path: String) {
        val file = assets.open(path).use { it.readBytes() }
        if (!NativeSynth.loadPatch(file)) toast("Can't load $path")
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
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
        const val PATCHES = "Patches"
    }
}
