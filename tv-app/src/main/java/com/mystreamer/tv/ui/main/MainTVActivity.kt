package com.mystreamer.tv.ui.main

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import com.mystreamer.tv.R
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainTVActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main_tv)
    }
}
