package pl.nes0x.taskerislandintegration.host

import android.os.SystemClock

internal object OpenActivityRequest {
    private var openUntil = 0L

    fun allowNext() {
        openUntil = SystemClock.elapsedRealtime() + 2_000
    }

    fun cancel() {
        openUntil = 0
    }

    fun consume(): Boolean {
        val allowed = openUntil > SystemClock.elapsedRealtime()
        cancel()
        return allowed
    }
}