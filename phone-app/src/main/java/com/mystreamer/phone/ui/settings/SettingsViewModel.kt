package com.mystreamer.phone.ui.settings

import androidx.lifecycle.ViewModel
import com.mystreamer.phone.data.model.AppSettings
import com.mystreamer.phone.settings.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(private val store: SettingsStore) : ViewModel() {
    val settings = store.settings
    fun update(value: AppSettings) = store.update(value)
}
