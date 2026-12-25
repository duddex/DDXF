package com.duddex.ddxf

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.TextView

/** The colours and small parts the screens are made of. */
object Style {
    val BACKGROUND = Color.rgb(0x12, 0x19, 0x1C)
    val CARD = Color.rgb(0x1B, 0x25, 0x29)
    val OUTLINE = Color.rgb(0x2E, 0x3D, 0x43)
    val TEXT = Color.rgb(0xE8, 0xEE, 0xF0)
    val DIM = Color.rgb(0x8F, 0xA3, 0xAA)
    val TEAL = Color.rgb(0x80, 0xCB, 0xC4)
    val AMBER = Color.rgb(0xFF, 0xB7, 0x4D)
}

fun Context.dp(value: Float) = value * resources.displayMetrics.density
fun Context.dp(value: Int) = dp(value.toFloat()).toInt()

fun Context.card(fill: Int = Style.CARD, outline: Int = Style.OUTLINE, radius: Float = 14f) =
    GradientDrawable().apply {
        setColor(fill)
        setStroke(dp(1), outline)
        cornerRadius = dp(radius)
    }

fun Context.label(content: String, size: Float = 12f, color: Int = Style.DIM) = TextView(this).apply {
    text = content
    textSize = size
    setTextColor(color)
    gravity = Gravity.CENTER
}

/** A rounded button that can be lit. */
class Chip(context: Context, content: String, action: () -> Unit) : TextView(context) {
    var isLit = false
        set(value) {
            field = value
            isSelected = value
            show()
        }

    init {
        text = content
        textSize = 13f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        gravity = Gravity.CENTER
        minWidth = context.dp(40)
        setPadding(context.dp(12), 0, context.dp(12), 0)
        setOnClickListener { action() }
        show()
    }

    private fun show() {
        setTextColor(if (isLit) Style.BACKGROUND else Style.TEXT)
        val shape = if (isLit) context.card(Style.TEAL, Style.TEAL, 10f) else context.card(radius = 10f)
        background = RippleDrawable(ColorStateList.valueOf(Color.argb(60, 255, 255, 255)), shape, null)
    }
}

/** Hides the status and navigation bars; a swipe from the edge shows them for a moment. */
fun Window.hideSystemBars() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        @Suppress("DEPRECATION") // the only way from Android 15 on, but not before
        setDecorFitsSystemWindows(false)
        insetsController?.apply {
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsets.Type.systemBars())
        }
    } else {
        @Suppress("DEPRECATION") // the replacement needs API 30
        decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }
}

/** Shows a dialog without bringing the system bars back. */
fun AlertDialog.Builder.showFullScreen(): AlertDialog = show().also { it.window?.hideSystemBars() }
