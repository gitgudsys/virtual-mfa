package com.tools.virtualmfa.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var secureScreen: Boolean
        get() = sp.getBoolean("secure_screen", true)
        set(v) = sp.edit().putBoolean("secure_screen", v).apply()

    var clipboardClear: Boolean
        get() = sp.getBoolean("clipboard_clear", true)
        set(v) = sp.edit().putBoolean("clipboard_clear", v).apply()

    var theme: Int
        get() = sp.getInt("theme", 0)
        set(v) = sp.edit().putInt("theme", v).apply()

    var sortMode: Int
        get() = sp.getInt("sort_mode", 0)
        set(v) = sp.edit().putInt("sort_mode", v).apply()
}