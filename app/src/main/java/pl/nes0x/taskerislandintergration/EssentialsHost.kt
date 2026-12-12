package pl.nes0x.taskerislandintergration

import android.content.Context
import android.content.pm.PackageManager
import com.sameerasw.island.sdk.IslandIdentity

internal const val ESSENTIALS = "com.sameerasw.essentials"
internal val extendedFields = setOf("expanded_timeout_s", "on_timeout", "on_dismiss")

internal enum class Publisher { ORIGINAL, NES0X, UNKNOWN, ABSENT }

internal data class EssentialsHost(val publisher: Publisher, val version: String, val code: Long) {
    // Both GitHub builds of 22.1-beta.3 report code 76 and the same SDK schema.
    val extended get() = publisher == Publisher.NES0X && code >= 76L

    fun compatible(item: Spec): Spec = if (extended) item else item - extendedFields

    fun description(): String {
        val name = when (publisher) {
            Publisher.ORIGINAL -> tr("Oryginalny Essentials", "Original Essentials")
            Publisher.NES0X -> "Essentials · Nes0x"
            Publisher.UNKNOWN -> tr("Nierozpoznany podpis hosta", "Unrecognized host signature")
            Publisher.ABSENT -> return tr("Nie znaleziono Essentials.", "Essentials not found.")
        }
        val support = if (extended) tr("Czas rozwinięcia i akcje po zamknięciu gestem są dostępne.",
            "Expansion timer and swipe dismissal actions are available.")
        else tr("Czas rozwinięcia i akcje po zamknięciu gestem wymagają forka Nes0x od wersji 22.1-beta.3.",
            "Expansion timer and swipe dismissal actions require the Nes0x fork starting with 22.1-beta.3.")
        return "$name $version\n$support"
    }

    companion object {
        fun identify(pkg: String, fingerprint: String?, version: String, code: Long): EssentialsHost {
            val publisher = when (if (pkg == ESSENTIALS) fingerprint else null) {
                "730588a4e15b3726179abf13851e1bf984d6e0d3b9641e307abd286f7487436d" -> Publisher.NES0X
                "85aa83a986206e5ba82d2f765c27cb1d14eb754b2150476fa4282aa15a0a1cea" -> Publisher.ORIGINAL
                else -> Publisher.UNKNOWN
            }
            return EssentialsHost(publisher, version, code)
        }

        fun detect(ctx: Context, pkg: String = ESSENTIALS): EssentialsHost = try {
            val info = ctx.packageManager.getPackageInfo(pkg, 0)
            identify(pkg, IslandIdentity.fingerprint(ctx, pkg), info.versionName.orEmpty(), info.longVersionCode)
        } catch (_: PackageManager.NameNotFoundException) {
            EssentialsHost(Publisher.ABSENT, "", 0)
        } catch (_: SecurityException) {
            EssentialsHost(Publisher.UNKNOWN, "", 0)
        }
    }
}
