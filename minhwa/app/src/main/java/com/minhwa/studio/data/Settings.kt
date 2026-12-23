package com.minhwa.studio.data

import android.content.Context
import androidx.core.content.edit

/** 앱 전용 저장소에만 보관되고 백업에서도 제외된다. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var apiKey: String
        get() = prefs.getString("apiKey", "").orEmpty()
        set(value) = prefs.edit { putString("apiKey", value) }
}
