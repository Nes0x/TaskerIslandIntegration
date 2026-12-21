package pl.nes0x.taskerislandintegration.host

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintergration.MainActivity

/**
 * Essentials closes its built-in Brief when handling OPEN_APP. It resolves this INFO
 * activity for the launch; only an explicit, permitted open forwards to the settings UI.
 */
abstract class HostLaunchActivityBase : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (consumeOpen() && IslandStore.allowOpen(this)) {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
    }

    companion object {
        private var openUntil = 0L

        fun allowNextOpen() {
            openUntil = SystemClock.elapsedRealtime() + 2_000
        }

        fun cancelOpen() { openUntil = 0 }

        private fun consumeOpen(): Boolean {
            val allowed = openUntil > SystemClock.elapsedRealtime()
            cancelOpen()
            return allowed
        }
    }
}
