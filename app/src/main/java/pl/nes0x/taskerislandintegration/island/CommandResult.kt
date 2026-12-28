package pl.nes0x.taskerislandintegration.island

import android.content.Context
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.host.Delivery
import pl.nes0x.taskerislandintegration.host.Dispatch

/** A successful Binder call has no acknowledgement of execution or visibility. */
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
