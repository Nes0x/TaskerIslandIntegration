package pl.nes0x.taskerislandintegration.island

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

internal data class CommandResult(
    val dispatch: Dispatch,
    val saved: Boolean = false,
    val removed: Int? = null,
    val audioSkipped: Boolean = false,
    val extensionsSkipped: Boolean = false,
    val followUp: Dispatch? = null,
) {
    constructor(delivery: Delivery) : this(Dispatch(delivery))

    fun deliveryCode(): String = when {
        dispatch.delivery != Delivery.SENT -> dispatch.delivery.name.lowercase()
        audioSkipped || extensionsSkipped -> "partial"
        else -> "sent"
    }

    fun message(context: Context): String = buildList {
        if (saved) add(context.getString(R.string.delivery_saved))
        if (removed == 0) add(context.getString(R.string.delivery_no_match))
        else if (removed != null) add(context.getString(R.string.delivery_removed, removed))
        if (audioSkipped) add(context.getString(R.string.delivery_no_audio))
        if (extensionsSkipped) add(context.getString(R.string.delivery_no_extensions))
        if (!audioSkipped || dispatch.delivery != Delivery.SENT) add(dispatch.delivery.message(context))
        if (dispatch.delivery == Delivery.OFFLINE && (saved || removed != null))
            add(context.getString(R.string.delivery_resync))
        followUp?.let { add(context.getString(R.string.delivery_follow_up) + " · " + it.delivery.message(context)) }
    }.joinToString(" ")
}
