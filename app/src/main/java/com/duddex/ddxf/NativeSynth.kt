package com.duddex.ddxf

/** The OB-Xf engine and its Oboe stream. Safe to call from any thread. */
object NativeSynth {
    init {
        System.loadLibrary("ddxf")
    }

    external fun start(): Boolean
    external fun stop()
    external fun midi(status: Int, data1: Int, data2: Int)

    /** Takes the contents of an OB-Xf .fxp file, gives its slider values or null if it's no good. */
    external fun loadPatch(file: ByteArray): FloatArray?

    /** What kind of filter the loaded patch uses, such as "Low-pass 24 dB". */
    external fun filterType(): String

    /** Sliders are numbered as in Patch::Slider; values go from 0 to [sliderMax]. */
    external fun setSlider(slider: Int, value: Float)
    external fun sliderMax(slider: Int): Float
    external fun sliderText(slider: Int, value: Float): String

    /** Whether the mod wheel opens the filter instead of adding vibrato. */
    external fun setWheelToFilter(on: Boolean)
    external fun setHighQuality(on: Boolean)
    external fun panic()
    external fun status(): String

    fun noteOn(note: Int, velocity: Int) = midi(0x90, note, velocity)
    fun noteOff(note: Int) = midi(0x80, note, 0)
}
