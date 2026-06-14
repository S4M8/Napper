package com.napper.util

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConnectionStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("napper_connection", Context.MODE_PRIVATE)

    var lastHost: String?
        get() = prefs.getString("last_host", null)
        set(value) = prefs.edit().putString("last_host", value).apply()

    var lastPort: Int
        get() = prefs.getInt("last_port", 5420)
        set(value) = prefs.edit().putInt("last_port", value).apply()
}
