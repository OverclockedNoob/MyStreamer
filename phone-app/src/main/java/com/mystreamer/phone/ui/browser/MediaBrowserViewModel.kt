package com.mystreamer.phone.ui.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mystreamer.phone.data.model.VideoFile
import com.mystreamer.phone.data.repository.MediaRepository
import com.mystreamer.phone.discovery.NsdDiscoveryManager
import com.mystreamer.phone.session.SessionStore
import com.mystreamer.phone.session.StreamCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SortOrder(val label: String) { DATE("Date"), NAME("Name"), SIZE("Size"), DURATION("Duration") }

@HiltViewModel
class MediaBrowserViewModel @Inject constructor(
    private val repository: MediaRepository,
    val discovery: NsdDiscoveryManager,
    val coordinator: StreamCoordinator,
    val session: SessionStore,
) : ViewModel() {
    private val all = MutableStateFlow<List<VideoFile>>(emptyList())
    val query = MutableStateFlow("")
    val sort = MutableStateFlow(SortOrder.DATE)
    val groupFolders = MutableStateFlow(false)
    val loading = MutableStateFlow(false)
    val scanError = MutableStateFlow<String?>(null)
    val videos = combine(all, query, sort) { videos, text, order ->
        val filtered = videos.filter { it.title.contains(text.trim(), ignoreCase = true) }
        when (order) {
            SortOrder.NAME -> filtered.sortedBy { it.title.lowercase() }
            SortOrder.DATE -> filtered.sortedByDescending { it.dateModified }
            SortOrder.SIZE -> filtered.sortedByDescending { it.size }
            SortOrder.DURATION -> filtered.sortedByDescending { it.duration }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private var lastAutoAttempt: String? = null
    init {
        discovery.start()
        viewModelScope.launch {
            discovery.devices.collectLatest { devices ->
                if (devices.size == 1 && session.device.value == null && lastAutoAttempt != devices[0].key) {
                    delay(1_500) // allow a second receiver to appear before auto-selecting
                    if (discovery.devices.value.size == 1 && session.device.value == null) {
                        lastAutoAttempt = devices[0].key
                        coordinator.connect(devices[0])
                    }
                }
            }
        }
    }
    fun refresh() {
        viewModelScope.launch {
            loading.value = true; scanError.value = null
            try { all.value = repository.scan() }
            catch (e: Exception) { scanError.value = "Unable to scan media: ${e.message ?: "unknown error"}" }
            finally { loading.value = false }
        }
    }
    override fun onCleared() { discovery.stop(); super.onCleared() }
}
