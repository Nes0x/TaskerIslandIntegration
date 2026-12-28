package pl.nes0x.taskerislandintegration.host

import android.content.Context
import pl.nes0x.taskerislandintegration.R

internal enum class Connection { MISSING, APPROVAL, VERIFY_ACCESS, DISCONNECTED, CONNECTED }

internal fun connectionState(host: EssentialsHost, connected: Boolean, granted: Boolean, authorized: Boolean) = when {
    connected -> Connection.CONNECTED
    host.publisher == Publisher.ABSENT -> Connection.MISSING
    !granted -> Connection.APPROVAL
    !authorized -> Connection.VERIFY_ACCESS
    else -> Connection.DISCONNECTED
}

internal fun Connection.instructions(context: Context) = when (this) {
    Connection.MISSING -> context.getString(R.string.essentials_not_found)
    Connection.APPROVAL -> context.getString(R.string.connection_approval)
    Connection.VERIFY_ACCESS -> context.getString(R.string.connection_verify)
    Connection.DISCONNECTED -> context.getString(R.string.connection_disconnected)
    Connection.CONNECTED -> ""
}