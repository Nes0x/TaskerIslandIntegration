package pl.nes0x.taskerislandintegration.host

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import pl.nes0x.taskerislandintegration.R

/** A successful Binder call has no acknowledgement of execution or visibility. */
internal enum class Delivery {
    SENT, OFFLINE, PENDING, CANCELLED, FAILED, BLOCKED, WRONG_TYPE, BRIEF_INACTIVE, MISSING, NO_LINE, NO_VIEW;

    fun message(context: Context) = when (this) {
        SENT -> context.getString(R.string.delivery_sent)
        OFFLINE -> context.getString(R.string.delivery_offline)
        PENDING -> context.getString(R.string.delivery_pending)
        CANCELLED -> context.getString(R.string.delivery_cancelled)
        FAILED -> context.getString(R.string.delivery_failed)
        BLOCKED -> context.getString(R.string.delivery_blocked)
        WRONG_TYPE -> context.getString(R.string.delivery_wrong_type)
        BRIEF_INACTIVE -> context.getString(R.string.delivery_brief_inactive)
        MISSING -> context.getString(R.string.delivery_missing)
        NO_LINE -> context.getString(R.string.delivery_no_line)
        NO_VIEW -> context.getString(R.string.delivery_no_view)
    }
}

internal class Dispatch(initial: Delivery) {
    var delivery by mutableStateOf(initial)
}
