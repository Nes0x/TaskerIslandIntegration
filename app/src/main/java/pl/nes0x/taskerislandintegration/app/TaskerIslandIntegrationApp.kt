package pl.nes0x.taskerislandintegration.app

import android.app.Application
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.tasker.TaskerIslandEvents

class TaskerIslandIntegrationApp : Application() {
    override fun onCreate() {
        super.onCreate()
        IslandBridge.events = TaskerIslandEvents
    }
}