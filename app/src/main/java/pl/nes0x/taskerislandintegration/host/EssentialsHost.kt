package pl.nes0x.taskerislandintegration.host

import android.content.Context
import android.content.pm.PackageManager
import com.sameerasw.island.sdk.IslandIdentity
import pl.nes0x.islandkit.cards.configuration.CardKind
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.islandkit.cards.configuration.CardCommand
import pl.nes0x.islandkit.cards.configuration.LEGACY_HOST_FIELDS
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.ConfigurationJson
import pl.nes0x.islandkit.cards.configuration.validation.BuilderRules

internal const val ESSENTIALS = "com.sameerasw.essentials"
// Retired fields remain readable in existing profiles but are not part of the upstream SDK.
internal val extendedFields = LEGACY_HOST_FIELDS

internal enum class Publisher { ORIGINAL, UNKNOWN, ABSENT }

internal data class EssentialsHost(val publisher: Publisher, val version: String, val code: Long) {
    fun compatible(item: IslandConfiguration): IslandConfiguration = item - extendedFields

    fun description(context: Context): String {
        val name = when (publisher) {
            Publisher.ORIGINAL -> context.getString(R.string.essentials_original)
            Publisher.UNKNOWN -> context.getString(R.string.essentials_unknown_publisher)
            Publisher.ABSENT -> return context.getString(R.string.essentials_not_found)
        }
        return "$name $version"
    }

    companion object {
        fun identify(packageName: String, fingerprint: String?, version: String, code: Long): EssentialsHost {
            val publisher = when (if (packageName == ESSENTIALS) fingerprint else null) {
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

/** Export only upstream capabilities. A legacy draft stays intact until the user saves it. */
internal fun BuilderRules.forExport(): BuilderRules {
    if (mode == CardKind.ITEM.wire) return excluding(extendedFields)
    if (mode != CardCommand.MODE) return this
    val original = payload()
    if (original[CardCommand.FIELD] != CardCommand.BATCH.wire) return this
    val entries = original["entries"] ?: return this
    val filtered = runCatching {
        val array = ConfigurationJson.array(entries)
        var changed = false
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            extendedFields.forEach { field ->
                if (item.has(field)) {
                    item.remove(field)
                    changed = true
                }
            }
        }
        array.toString().takeIf { changed }
    }.getOrNull() ?: return this
    return BuilderRules(mode, original + ("entries" to filtered))
}
