package com.mystreamer.tv.ui.main

import androidx.lifecycle.ViewModel
import com.mystreamer.tv.data.repository.TVRepository
import com.mystreamer.tv.discovery.NsdRegistrationManager
import com.mystreamer.tv.player.ExoPlayerManager
import com.mystreamer.tv.security.PairingManager
import com.mystreamer.tv.server.ReceiverController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class MainTVViewModel @Inject constructor(
    val pairing: PairingManager,
    val repository: TVRepository,
    val nsd: NsdRegistrationManager,
    val receiver: ReceiverController,
    val player: ExoPlayerManager,
) : ViewModel()
