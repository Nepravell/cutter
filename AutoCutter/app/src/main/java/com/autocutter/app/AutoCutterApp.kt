package com.autocutter.app

import android.app.Application
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AutoCutterApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                YoutubeDL.getInstance().init(this@AutoCutterApp)
                FFmpeg.getInstance().init(this@AutoCutterApp)
                Log.d("AutoCutter", "YoutubeDL & FFmpeg initialized")
            } catch (e: Exception) {
                Log.e("AutoCutter", "Init error", e)
            }
        }
    }
}
