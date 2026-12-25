package com.duddex.ddxf

import android.app.AlertDialog
import android.content.Context
import android.text.util.Linkify
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView

/** Says what the app is made of and under which licenses. */
class AboutDialog(private val context: Context) {
    private class Part(val name: String, val license: String, val file: String)

    private val parts = listOf(
        Part("DDXF", "GPL 3 or later", "GPL-3.0"),
        Part("OB-Xf sound engine", "GPL 3 or later", "GPL-3.0"),
        Part("sst-basic-blocks", "GPL 3 or later", "GPL-3.0"),
        Part("sst-cpputils", "MIT", "sst-cpputils"),
        Part("Oboe", "Apache 2.0", "Apache-2.0"),
        Part("Kotlin standard library", "Apache 2.0", "Apache-2.0"),
        Part("LLVM libc++", "Apache 2.0 with LLVM exceptions", "LLVM"),
        Part("SIMDe", "MIT", "simde"),
        Part("{fmt}", "MIT", "fmt"),
        Part("MTS-ESP client", "ODDSound's own license", "MTS-ESP"),
    )

    fun show() {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        val list = ListView(context).apply {
            addHeaderView(text(INTRODUCTION), null, false)
            adapter = ArrayAdapter(context, android.R.layout.simple_list_item_1,
                parts.map { "${it.name}: ${it.license}" })
            // the header counts as a position
            setOnItemClickListener { _, _, position, _ -> showLicense(parts[position - 1]) }
        }
        AlertDialog.Builder(context).setTitle("DDXF $version").setView(list)
            .setPositiveButton("Close", null).showFullScreen()
    }

    private fun showLicense(part: Part) {
        val license = context.assets.open("licenses/${part.file}.txt")
            .use { it.readBytes().decodeToString() }
        AlertDialog.Builder(context).setTitle(part.name)
            .setView(ScrollView(context).apply { addView(text(license)) })
            .setPositiveButton("Close", null).showFullScreen()
    }

    private fun text(content: String) = TextView(context).apply {
        val margin = (24 * resources.displayMetrics.density).toInt()
        setPadding(margin, margin / 2, margin, margin / 2)
        autoLinkMask = Linkify.WEB_URLS
        text = content
    }

    private companion object {
        const val INTRODUCTION = """Copyright © 2026 duddex

Built on the sound engine and presets of OB-Xf, © 2013–2025 by the authors of OB-Xd (originally Vadim Filatov) and OB-Xf (Surge Synth Team). DDXF is an independent project, not made or endorsed by them or by Oberheim.

DDXF is free software: you may share and change it under the terms of the GNU General Public License, version 3 or later. It comes with absolutely no warranty.

Source code: https://github.com/duddex/DDXF
OB-Xf: https://github.com/surge-synthesizer/OB-Xf

The presets are marked CC0 (public domain) by their authors.

Tap a part to read its license:"""
    }
}
