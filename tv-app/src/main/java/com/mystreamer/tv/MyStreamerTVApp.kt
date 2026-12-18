package com.mystreamer.tv

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.mystreamer.tv.server.ReceiverController
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MyStreamerTVApp : Application() {
    @Inject lateinit var receiver: ReceiverController
    override fun onCreate() {
        super.onCreate()
        // Keep the receiver alive while either TV activity is visible; stop it when the app is backgrounded.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = receiver.start()
            override fun onStop(owner: LifecycleOwner) = receiver.stop()
        })
    }
}
