package com.duddex.ddxf

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View

/** Two octaves of piano keys. Lower on a key is louder, sliding plays the next key. */
class KeyboardView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var whiteShade: Shader? = null
    private var blackShade: Shader? = null
    private val heldByPointer = mutableMapOf<Int, Int>()
    private val heldByMidi = mutableSetOf<Int>()

    var octave = 3
        set(value) {
            releaseAll()
            field = value.coerceIn(0, 7)
            invalidate()
        }

    private val lowest get() = (octave + 1) * 12
    private val whiteWidth get() = width / WHITE_KEYS.toFloat()
    private val blackHeight get() = height * 0.6f

    private fun whiteNote(index: Int) = lowest + index / 7 * 12 + WHITE_STEPS[index % 7]
    private fun hasBlackAfter(index: Int) =
        index % 7 != 2 && index % 7 != 6 && index < WHITE_KEYS - 1

    private fun noteAt(x: Float, y: Float): Int {
        if (y < blackHeight) {
            val edge = Math.round(x / whiteWidth) - 1
            if (edge in 0 until WHITE_KEYS && hasBlackAfter(edge) &&
                Math.abs(x - (edge + 1) * whiteWidth) < whiteWidth * BLACK_HALF_WIDTH
            ) {
                return whiteNote(edge) + 1
            }
        }
        return whiteNote((x / whiteWidth).toInt().coerceIn(0, WHITE_KEYS - 1))
    }

    private fun velocityAt(note: Int, y: Float): Int {
        val isBlack = (note % 12) in BLACK_STEPS
        val depth = y / if (isBlack) blackHeight else height.toFloat()
        return (40 + depth * 87).toInt().coerceIn(1, 127)
    }

    private fun press(pointer: Int, x: Float, y: Float) {
        val note = noteAt(x, y)
        val previous = heldByPointer[pointer]
        if (note == previous) return
        val alreadyHeld = heldByPointer.values.contains(note)
        heldByPointer[pointer] = note
        if (!alreadyHeld) NativeSynth.noteOn(note, velocityAt(note, y))
        if (previous != null) releaseIfUnheld(previous)
        invalidate()
    }

    private fun release(pointer: Int) {
        heldByPointer.remove(pointer)?.let(::releaseIfUnheld)
        invalidate()
    }

    private fun releaseIfUnheld(note: Int) {
        if (note !in heldByPointer.values) NativeSynth.noteOff(note)
    }

    fun releaseAll() {
        heldByPointer.keys.toList().forEach(::release)
    }

    /** Lights up a key without playing it. */
    fun showMidiNote(note: Int, on: Boolean) {
        if (if (on) heldByMidi.add(note) else heldByMidi.remove(note)) invalidate()
    }

    fun clearMidiNotes() {
        heldByMidi.clear()
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                press(event.getPointerId(index), event.getX(index), event.getY(index))
            MotionEvent.ACTION_MOVE ->
                for (i in 0 until event.pointerCount) {
                    if (event.getPointerId(i) in heldByPointer) {
                        press(event.getPointerId(i), event.getX(i), event.getY(i))
                    }
                }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                release(event.getPointerId(index))
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        return true
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        whiteShade = LinearGradient(0f, 0f, 0f, height.toFloat(), WHITE_TOP, WHITE_BOTTOM, Shader.TileMode.CLAMP)
        blackShade = LinearGradient(0f, 0f, 0f, blackHeight, BLACK_TOP, BLACK_BOTTOM, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val held = heldByMidi + heldByPointer.values
        val gap = context.dp(1f)
        val round = context.dp(5f)
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = context.dp(11f)

        // the rounded tops are above the edge of the view
        for (i in 0 until WHITE_KEYS) {
            val note = whiteNote(i)
            fill(if (note in held) PRESSED else null, whiteShade)
            canvas.drawRoundRect(i * whiteWidth + gap, -round, (i + 1) * whiteWidth - gap, height - gap,
                round, round, paint)
            if (note % 12 == 0) {
                fill(LETTER, null)
                canvas.drawText("C${note / 12 - 1}", (i + 0.5f) * whiteWidth, height - context.dp(9f), paint)
            }
        }

        for (i in 0 until WHITE_KEYS) {
            if (!hasBlackAfter(i)) continue
            val centre = (i + 1) * whiteWidth
            val half = whiteWidth * BLACK_HALF_WIDTH
            fill(Style.BACKGROUND, null)
            canvas.drawRoundRect(centre - half - gap, -round, centre + half + gap, blackHeight + gap,
                round, round, paint)
            fill(if (whiteNote(i) + 1 in held) PRESSED else null, blackShade)
            canvas.drawRoundRect(centre - half, -round, centre + half, blackHeight - gap, round, round, paint)
        }
    }

    private fun fill(color: Int?, shade: Shader?) {
        paint.shader = if (color == null) shade else null
        paint.color = color ?: Color.BLACK
    }

    private companion object {
        const val WHITE_KEYS = 15
        const val BLACK_HALF_WIDTH = 0.3f
        val WHITE_STEPS = intArrayOf(0, 2, 4, 5, 7, 9, 11)
        val BLACK_STEPS = intArrayOf(1, 3, 6, 8, 10)
        val PRESSED = Style.AMBER
        val WHITE_TOP = Color.rgb(0xCF, 0xD6, 0xD8)
        val WHITE_BOTTOM = Color.rgb(0xF6, 0xF8, 0xF8)
        val BLACK_TOP = Color.rgb(0x0E, 0x13, 0x15)
        val BLACK_BOTTOM = Color.rgb(0x33, 0x40, 0x45)
        val LETTER = Color.rgb(0x6B, 0x7B, 0x81)
    }
}
