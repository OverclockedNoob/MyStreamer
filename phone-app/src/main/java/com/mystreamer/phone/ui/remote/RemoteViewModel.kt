package com.mystreamer.phone.ui.remote

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mystreamer.phone.session.StreamCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RemoteViewModel @Inject constructor(val coordinator: StreamCoordinator) : ViewModel() {
    val session = coordinator.state
    fun command(action: String, value: Long? = null) { viewModelScope.launch { coordinator.command(action, value) } }
    fun stop() { viewModelScope.launch { coordinator.stop() } }
    fun disconnect() { viewModelScope.launch { coordinator.disconnect() } }
    fun next() { viewModelScope.launch { coordinator.next() } }
    fun previous() { viewModelScope.launch { coordinator.previous() } }
}
