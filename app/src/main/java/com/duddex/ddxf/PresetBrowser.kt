package com.duddex.ddxf

import android.app.AlertDialog
import android.content.Context
import android.graphics.drawable.StateListDrawable
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ListView

class Category(val name: String, val presets: List<String>)

/** Categories on the left, their presets on the right. Stays open to try one after the other. */
class PresetBrowser(
    private val context: Context,
    private val categories: List<Category>,
    private var category: Int,
    private var preset: Int,
    private val onSelect: (category: Int, preset: Int) -> Unit
) {
    fun show() {
        var shown = category
        val categoryList = list(categories.map { it.name })
        val presetList = list(emptyList())

        fun showPresets(index: Int) {
            shown = index
            presetList.adapter = adapterOf(categories[index].presets)
            if (index == category) {
                presetList.setItemChecked(preset, true)
                presetList.setSelection((preset - 2).coerceAtLeast(0))
            }
        }

        categoryList.setOnItemClickListener { _, _, index, _ -> showPresets(index) }
        presetList.setOnItemClickListener { _, _, index, _ ->
            category = shown
            preset = index
            onSelect(category, preset)
        }
        categoryList.setItemChecked(category, true)
        categoryList.setSelection((category - 2).coerceAtLeast(0))
        showPresets(category)

        val lists = LinearLayout(context).apply {
            setPadding(context.dp(8), context.dp(8), context.dp(8), 0)
            addView(categoryList, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
            addView(presetList, LinearLayout.LayoutParams(0, MATCH_PARENT, 1.6f))
        }
        val dialog = AlertDialog.Builder(context).setView(lists)
            .setPositiveButton("Done", null).showFullScreen()
        val screen = context.resources.displayMetrics
        dialog.window?.setLayout((screen.widthPixels * 0.8f).toInt(), (screen.heightPixels * 0.94f).toInt())
    }

    private fun list(items: List<String>) = ListView(context).apply {
        divider = null
        choiceMode = ListView.CHOICE_MODE_SINGLE
        adapter = adapterOf(items)
    }

    private fun adapterOf(items: List<String>) =
        object : ArrayAdapter<String>(context, android.R.layout.simple_list_item_activated_1, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup) =
                super.getView(position, convertView, parent).apply {
                    // the theme's highlight is too bright for the text on it
                    if (convertView == null) {
                        background = StateListDrawable().apply {
                            addState(intArrayOf(android.R.attr.state_activated),
                                context.card(Style.OUTLINE, Style.TEAL, 10f))
                        }
                    }
                }
        }
}
