package com.mystreamer.phone.settings

import android.content.Context
import com.mystreamer.phone.data.model.AppSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(AppSettings(
        port = prefs.getInt("port", 8080).coerceIn(1024, 65535),
        quality = prefs.getString("quality", "original") ?: "original",
        buffer = prefs.getString("buffer", "medium") ?: "medium",
        darkTheme = prefs.getBoolean("dark", true),
    ))
    val settings = mutable.asStateFlow()
    fun update(settings: AppSettings) {
        require(settings.port in 1024..65535)
        require(settings.quality in listOf("original", "720p", "480p"))
        require(settings.buffer in listOf("small", "medium", "large"))
        prefs.edit().putInt("port", settings.port).putString("quality", settings.quality)
            .putString("buffer", settings.buffer).putBoolean("dark", settings.darkTheme).apply()
        mutable.value = settings
    }
}
