package pl.nes0x.taskerislandintegration.tasker

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.UUID
import pl.nes0x.taskerislandintegration.builder.events
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration

/** Main-thread event correlation. Multiple profiles may read the same event for one minute. */
internal class PendingEvents {
    private class Event(val expiresAt: Long, val fields: IslandConfiguration)

    private val events = linkedMapOf<String, Event>()
    private val main = Handler(Looper.getMainLooper())
    private val cleanup = Runnable { prune(SystemClock.elapsedRealtime()) }

    val size get() = events.size

    fun add(fields: IslandConfiguration): String {
        val nonce = UUID.randomUUID().toString()
        val now = SystemClock.elapsedRealtime()
        if (events.size >= 128) events.remove(events.keys.first())
        events[nonce] = Event(now + 60_000, fields)
        if (events.size == 1) prune(now)
        return nonce
    }

    operator fun get(nonce: String): IslandConfiguration? {
        val event = events[nonce] ?: return null
        // Handler delays use uptime, while the validity window includes deep sleep.
        return event.fields.takeIf { SystemClock.elapsedRealtime() <= event.expiresAt }
    }

    private fun prune(now: Long) {
        val iterator = events.values.iterator()
        while (iterator.hasNext()) {
            val remaining = iterator.next().expiresAt - now
            if (remaining >= 0) {
                main.postDelayed(cleanup, remaining + 1)
                return
            }
            iterator.remove()
        }
    }
}
