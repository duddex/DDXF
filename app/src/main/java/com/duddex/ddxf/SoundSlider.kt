package com.duddex.ddxf

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

/** One of the synth's sliders with its name and value. */
@SuppressLint("ViewConstructor") // never inflated from XML
class SoundSlider(context: Context, private val slider: Int, private val name: String) :
    LinearLayout(context) {
    private val max = NativeSynth.sliderMax(slider)
    private val label = TextView(context).apply { gravity = Gravity.CENTER }
    private val bar = SeekBar(context).apply { max = STEPS }

    init {
        orientation = VERTICAL
        addView(label)
        addView(bar)
        bar.contentDescription = name
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                val value = progress * max / STEPS
                NativeSynth.setSlider(slider, value)
                describe(value)
            }

            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        })
    }

    /** Shows a preset's value without sending it back, even one beyond the end of the slider. */
    fun show(value: Float) {
        bar.progress = Math.round(value / max * STEPS)
        describe(value)
    }

    private fun describe(value: Float) {
        label.text = "$name ${NativeSynth.sliderText(slider, value)}"
    }

    private companion object {
        const val STEPS = 1000
    }
}
