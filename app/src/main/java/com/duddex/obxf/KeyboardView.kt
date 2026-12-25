package com.duddex.obxf

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View

/** Two octaves of piano keys. Lower on a key is louder, sliding plays the next key. */
class KeyboardView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val heldByPointer = mutableMapOf<Int, Int>()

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

    override fun onDraw(canvas: Canvas) {
        val held = heldByPointer.values
        val gap = resources.displayMetrics.density
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, 14f, resources.displayMetrics
        )

        for (i in 0 until WHITE_KEYS) {
            val note = whiteNote(i)
            paint.color = if (note in held) PRESSED else Color.WHITE
            canvas.drawRect(i * whiteWidth + gap, 0f, (i + 1) * whiteWidth - gap, height.toFloat(), paint)
            if (note % 12 == 0) {
                paint.color = Color.DKGRAY
                canvas.drawText("C${note / 12 - 1}", (i + 0.5f) * whiteWidth, height - 12 * gap, paint)
            }
        }

        for (i in 0 until WHITE_KEYS) {
            if (!hasBlackAfter(i)) continue
            val centre = (i + 1) * whiteWidth
            val half = whiteWidth * BLACK_HALF_WIDTH
            paint.color = if (whiteNote(i) + 1 in held) PRESSED else Color.BLACK
            canvas.drawRect(centre - half, 0f, centre + half, blackHeight, paint)
        }
    }

    private companion object {
        const val WHITE_KEYS = 15
        const val BLACK_HALF_WIDTH = 0.3f
        val WHITE_STEPS = intArrayOf(0, 2, 4, 5, 7, 9, 11)
        val BLACK_STEPS = intArrayOf(1, 3, 6, 8, 10)
        val PRESSED = Color.rgb(255, 150, 40)
    }
}
