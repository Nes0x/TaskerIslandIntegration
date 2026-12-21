package pl.nes0x.taskerislandintegration.host

import android.content.Context
import android.content.pm.PackageManager
import com.sameerasw.island.sdk.IslandIdentity
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderRules

internal const val ESSENTIALS = "com.sameerasw.essentials"
internal val extendedFields = setOf("expanded_timeout_s", "on_timeout", "on_dismiss")

internal enum class Publisher { ORIGINAL, NES0X, UNKNOWN, ABSENT }

internal data class EssentialsHost(val publisher: Publisher, val version: String, val code: Long) {
    // Both GitHub builds of 22.1-beta.3 report code 76 and the same SDK schema.
    val extended get() = publisher == Publisher.NES0X && code >= 76L

    fun compatible(item: IslandConfiguration): IslandConfiguration = if (extended) item else item - extendedFields

    fun description(context: Context): String {
        val name = when (publisher) {
            Publisher.ORIGINAL -> context.getString(R.string.essentials_original)
            Publisher.NES0X -> "Essentials · Nes0x"
            Publisher.UNKNOWN -> context.getString(R.string.essentials_unknown_publisher)
            Publisher.ABSENT -> return context.getString(R.string.essentials_not_found)
        }
        val support = context.getString(if (extended) R.string.essentials_extended_supported else R.string.essentials_extended_unsupported)
        return "$name $version\n$support"
    }

    companion object {
        fun identify(packageName: String, fingerprint: String?, version: String, code: Long): EssentialsHost {
            val publisher = when (if (packageName == ESSENTIALS) fingerprint else null) {
                "730588a4e15b3726179abf13851e1bf984d6e0d3b9641e307abd286f7487436d" -> Publisher.NES0X
                "85aa83a986206e5ba82d2f765c27cb1d14eb754b2150476fa4282aa15a0a1cea" -> Publisher.ORIGINAL
                else -> Publisher.UNKNOWN
            }
            return EssentialsHost(publisher, version, code)
        }

        fun detect(context: Context, packageName: String = ESSENTIALS): EssentialsHost = try {
            val packageInformation = context.packageManager.getPackageInfo(packageName, 0)
            identify(packageName, IslandIdentity.fingerprint(context, packageName), packageInformation.versionName.orEmpty(), packageInformation.longVersionCode)
        } catch (_: PackageManager.NameNotFoundException) {
            EssentialsHost(Publisher.ABSENT, "", 0)
        } catch (_: SecurityException) {
            EssentialsHost(Publisher.UNKNOWN, "", 0)
        }
    }
}

internal fun BuilderRules.forExport(host: EssentialsHost, portable: Boolean): BuilderRules =
    if (mode == "item" && !portable && !host.extended) excluding(extendedFields) else this
