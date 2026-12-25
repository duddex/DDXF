package com.duddex.obxf

/** The OB-Xf engine and its Oboe stream. Safe to call from any thread. */
object NativeSynth {
    init {
        System.loadLibrary("obxf")
    }

    external fun start(): Boolean
    external fun stop()
    external fun midi(status: Int, data1: Int, data2: Int)

    /** Takes the contents of an OB-Xf .fxp file. */
    external fun loadPatch(file: ByteArray): Boolean
    external fun setHighQuality(on: Boolean)
    external fun panic()
    external fun status(): String

    fun noteOn(note: Int, velocity: Int) = midi(0x90, note, velocity)
    fun noteOff(note: Int) = midi(0x80, note, 0)
}
