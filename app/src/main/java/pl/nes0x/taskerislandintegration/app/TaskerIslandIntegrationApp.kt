package pl.nes0x.taskerislandintegration.app

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.tasker.TaskerIslandEvents

class TaskerIslandIntegrationApp : Application() {
    override fun onCreate() {
        super.onCreate()
        IslandBridge.events = TaskerIslandEvents
        // A Handler counts uptime, while saved deadlines keep advancing during sleep.
        // Both broadcasts are protected system events. The receiver lives with this process.
        registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                IslandBridge.refreshExpiry(context)
            }
        }, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_TIME_CHANGED)
        })
        IslandBridge.refreshExpiry(this)
    }
}
