package com.amiya.localify.player

import android.annotation.SuppressLint
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Singleton holder so Activity, Service, and ViewModels share the same player instance.
 * Player is created lazily and lives beyond Activity lifecycle.
 */
object PlayerHolder {

    // Intentional singleton: the player is created with applicationContext and must
    // outlive every Activity and the service, so this cannot leak an Activity.
    @SuppressLint("StaticFieldLeak")
    @Volatile
    private var instance: Media3MusicPlayer? = null

    fun get(context: Context, scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)): Media3MusicPlayer {
        return instance ?: synchronized(this) {
            instance ?: Media3MusicPlayer(context.applicationContext, scope).also { instance = it }
        }
    }
}
