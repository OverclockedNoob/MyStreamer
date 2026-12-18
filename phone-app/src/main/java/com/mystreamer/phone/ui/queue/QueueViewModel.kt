package com.mystreamer.phone.ui.queue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mystreamer.phone.session.StreamCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class QueueViewModel @Inject constructor(val coordinator: StreamCoordinator) : ViewModel() {
    val queue = coordinator.state.queue
    fun remove(id: Long) = coordinator.removeQueue(id)
    fun move(id: Long, delta: Int) = coordinator.moveQueue(id, delta)
    fun playNext() { viewModelScope.launch { coordinator.next() } }
}
