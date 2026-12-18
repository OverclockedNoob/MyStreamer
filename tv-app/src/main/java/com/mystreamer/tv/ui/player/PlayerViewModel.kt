package com.mystreamer.tv.ui.player

import androidx.lifecycle.ViewModel
import com.mystreamer.tv.player.ExoPlayerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(val manager: ExoPlayerManager) : ViewModel() {
    val state = manager.state
}
