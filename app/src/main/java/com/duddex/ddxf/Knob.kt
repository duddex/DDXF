package com.duddex.ddxf

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Turns one of the synth's sliders: drag up or right for more, tap twice for the preset's value. */
@SuppressLint("ViewConstructor") // never inflated from XML
class Knob(context: Context, private val slider: Int, private val name: String, private val color: Int) :
    View(context) {
    private val max = NativeSynth.sliderMax(slider)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var value = 0f
    private var presetValue = 0f
    private var ownValue = 0f // without what a controller did
    private var valueText = ""
    private var lastX = 0f
    private var lastY = 0f

    private val taps = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(event: MotionEvent): Boolean {
            turnTo(presetValue)
            return true
        }
    })

    init {
        contentDescription = name
    }

    /** Shows a preset's value without sending it back, even one beyond the end of the scale. */
    fun show(newValue: Float) {
        presetValue = newValue
        ownValue = newValue
        display(newValue)
    }

    /** Shows what a controller has set. */
    fun follow(newValue: Float) = display(newValue)

    /** Goes back to where it was before a controller moved it. */
    fun stopFollowing() = turnTo(ownValue)

    private fun turnTo(newValue: Float) {
        ownValue = newValue
        NativeSynth.setSlider(slider, newValue)
        display(newValue)
    }

    private fun display(newValue: Float) {
        value = newValue
        valueText = NativeSynth.sliderText(slider, newValue)
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        taps.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val travel = (event.x - lastX) + (lastY - event.y)
                if (travel != 0f) {
                    turnTo((value + travel / context.dp(FULL_TURN) * max).coerceIn(0f, max))
                }
            }
        }
        lastX = event.x
        lastY = event.y
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val nameSize = sp(13f)
        val valueSize = sp(15f)
        val textRoom = nameSize + valueSize + context.dp(14f)
        val radius = min(min(width / 2f, (height - textRoom) / 2f), context.dp(92f)) - context.dp(2f)
        if (radius <= 0) return
        val x = width / 2f
        val top = (height - textRoom - 2 * radius) / 2f
        val y = top + nameSize + context.dp(8f) + radius

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT
        paint.textSize = nameSize
        paint.color = Style.DIM
        canvas.drawText(name, x, top + nameSize * 0.8f, paint)
        paint.typeface = MEDIUM
        paint.textSize = valueSize
        paint.color = Style.TEXT
        canvas.drawText(valueText, x, y + radius + valueSize * 0.85f, paint)

        // the scale
        val line = radius * 0.11f
        val scale = radius - line / 2
        val turn = (value / max).coerceIn(0f, 1f) * SWEEP
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = line
        paint.color = Style.OUTLINE
        canvas.drawArc(x - scale, y - scale, x + scale, y + scale, START, SWEEP, false, paint)
        paint.color = color
        if (turn > 0) canvas.drawArc(x - scale, y - scale, x + scale, y + scale, START, turn, false, paint)

        // the cap, lit from above
        val cap = radius * 0.72f
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.shader = RadialGradient(x, y - cap * 0.6f, cap * 1.7f, CAP_LIGHT, CAP_DARK, Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y, cap, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = context.dp(1f)
        paint.color = CAP_EDGE
        canvas.drawCircle(x, y, cap, paint)

        val angle = Math.toRadians((START + turn).toDouble())
        val dx = cos(angle).toFloat()
        val dy = sin(angle).toFloat()
        paint.strokeWidth = line * 0.8f
        paint.color = color
        canvas.drawLine(x + dx * cap * 0.45f, y + dy * cap * 0.45f, x + dx * cap * 0.82f, y + dy * cap * 0.82f, paint)
    }

    private fun sp(size: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, resources.displayMetrics)

    // screen readers treat it like a slider
    override fun getAccessibilityClassName(): CharSequence = "android.widget.SeekBar"

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.text = valueText
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val step = when (action) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> 0.05f
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> -0.05f
            else -> return super.performAccessibilityAction(action, arguments)
        }
        turnTo((value + step * max).coerceIn(0f, max))
        return true
    }

    private companion object {
        const val START = 135f
        const val SWEEP = 270f
        const val FULL_TURN = 220f // dp to drag from one end to the other
        val CAP_LIGHT = Color.rgb(0x4A, 0x5B, 0x62)
        val CAP_DARK = Color.rgb(0x1E, 0x29, 0x2D)
        val CAP_EDGE = Color.rgb(0x0C, 0x11, 0x13)
        val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
}
