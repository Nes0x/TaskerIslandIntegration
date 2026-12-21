package pl.nes0x.taskerislandintegration.ui

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat

internal data class WhatsNewVersion(val name: String, val code: Long)

internal object WhatsNewState {
    private const val PREFS = "whats_new"
    private const val NAME = "last_version_name"
    private const val CODE = "last_version_code"
    private const val FIRST_NOTES_NAME = "1.6.0"
    private const val FIRST_NOTES_CODE = 10L

    data class Install(val version: WhatsNewVersion, val updatedInPlace: Boolean)

    fun install(context: Context): Install {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return Install(
            WhatsNewVersion(info.versionName.orEmpty(), PackageInfoCompat.getLongVersionCode(info)),
            info.firstInstallTime > 0L && info.lastUpdateTime > info.firstInstallTime,
        )
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun observed(context: Context): WhatsNewVersion? {
        val prefs = prefs(context)
        val name = prefs.getString(NAME, null) ?: return null
        return WhatsNewVersion(name, prefs.getLong(CODE, 0L))
    }

    fun record(context: Context, version: WhatsNewVersion) {
        if (version.code >= (observed(context)?.code ?: 0L)) {
            prefs(context).edit().putString(NAME, version.name).putLong(CODE, version.code).apply()
        }
    }

    // CI can override the numerical version without changing the release name.
    fun hasHighlights(version: WhatsNewVersion) =
        version.name == FIRST_NOTES_NAME && version.code >= FIRST_NOTES_CODE

    fun shouldOpen(install: Install, observed: WhatsNewVersion?): Boolean {
        if (!hasHighlights(install.version)) return false
        if (observed == null) return install.updatedInPlace
        return observed.name != install.version.name && observed.code < install.version.code
    }
}
