package pl.nes0x.taskerislandintegration.storage

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.ui.AppPalette
import pl.nes0x.taskerislandintegration.ui.AppTheme
import pl.nes0x.taskerislandintegration.ui.colorHex
import pl.nes0x.taskerislandintegration.ui.pickerHexColor

/** Zapis konfiguracji i wpisów Wyspy. */
object IslandStore {
    private val cache = HashMap<String, List<IslandConfiguration>>()
    // A failed read must not turn a later explicit clear into a no-op.
    private val validKinds = HashSet<String>()
    private val random = SecureRandom()
    private fun preferencesFor(context: Context) = context.getSharedPreferences("island", Context.MODE_PRIVATE)

    @Synchronized
    fun token(context: Context): String {
        val preferences = preferencesFor(context)
        preferences.getString("token", null)?.takeIf(String::isNotBlank)?.let { return it }
        val generated = newToken()
        check(preferences.edit().putString("token", generated).commit()) { "Could not persist API token" }
        return generated
    }

    @Synchronized
    fun setToken(context: Context, token: String) {
        require(token.isNotBlank() && token.length <= 256) { "API token must contain 1 to 256 characters" }
        preferencesFor(context).edit { putString("token", token) }
    }

    fun rotateToken(context: Context): String = newToken().also { setToken(context, it) }

    private fun newToken(): String = Base64.encodeToString(
        ByteArray(32).also(random::nextBytes),
        Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
    )

    fun isAuthorized(context: Context, presented: String?): Boolean {
        if (presented != null && presented.length > 256) return false
        val expected = token(context).toByteArray(StandardCharsets.UTF_8)
        val actual = presented.orEmpty().toByteArray(StandardCharsets.UTF_8)
        val matches = MessageDigest.isEqual(expected, actual)
        return matches || (allowUnauthenticatedAccess(context) && presented.isNullOrEmpty())
    }

    fun allowUnauthenticatedAccess(context: Context): Boolean = preferencesFor(context).getBoolean("allow_unauthenticated", false)
    fun setAllowUnauthenticatedAccess(context: Context, enabled: Boolean) =
        preferencesFor(context).edit { putBoolean("allow_unauthenticated", enabled) }

    internal fun previewCapsules(context: Context) = preferencesFor(context).getBoolean("preview_capsules", false)

    internal fun setPreviewCapsules(context: Context, enabled: Boolean) =
        preferencesFor(context).edit { putBoolean("preview_capsules", enabled) }

    internal fun reduceMotion(context: Context): Boolean = preferencesFor(context).getBoolean("reduce_motion", false)

    internal fun setReduceMotion(context: Context, enabled: Boolean) =
        preferencesFor(context).edit { putBoolean("reduce_motion", enabled) }

    fun theme(context: Context): AppTheme {
        val saved = preferencesFor(context).getString("theme", null)
        return AppTheme.entries.firstOrNull { it.name == saved } ?: AppTheme.DARK
    }

    fun setTheme(context: Context, theme: AppTheme) = preferencesFor(context).edit { putString("theme", theme.name) }

    internal fun palette(context: Context): AppPalette {
        val saved = preferencesFor(context).getString("palette", null)
        return AppPalette.entries.firstOrNull { it.name == saved && it.isAvailable } ?: AppPalette.FOREST
    }

    internal fun setPalette(context: Context, palette: AppPalette) = preferencesFor(context).edit { putString("palette", palette.name) }

    internal fun customPaletteColor(context: Context): String =
        preferencesFor(context).getString("custom_palette_color", null) ?: "#54876A"

    internal fun setCustomPaletteColor(context: Context, color: String) {
        val safe = pickerHexColor(color, allowAlpha = false) ?: return
        preferencesFor(context).edit {
            putString("custom_palette_color", colorHex(safe))
            putString("palette", AppPalette.CUSTOM.name)
        }
    }

    /** Bezpiecznik: dopóki false, NIC w tym kodzie nie otwiera aplikacji (open_app zamienia się w callback). */
    fun allowOpen(context: Context): Boolean = preferencesFor(context).getBoolean("allow_open", false)
    fun setAllowOpen(context: Context, enabled: Boolean) = preferencesFor(context).edit { putBoolean("allow_open", enabled) }

    @Synchronized
    fun load(context: Context, kind: String): List<IslandConfiguration> = cache.getOrPut(kind) {
        try {
            val stored = preferencesFor(context).getString("list_$kind", null) ?: "[]"
            ConfigurationJson.restore(stored).also { validKinds.add(kind) }
        } catch (exception: Exception) {
            validKinds.remove(kind)
            emptyList()
        }
    }

    fun save(context: Context, kind: String, list: List<IslandConfiguration>) = save(context, mapOf(kind to list))

    @Synchronized
    fun save(context: Context, lists: Map<String, List<IslandConfiguration>>) {
        val changed = lists.filter { (kind, list) -> kind !in validKinds || cache[kind] != list }
        if (changed.isNotEmpty()) {
            preferencesFor(context).edit {
                changed.forEach { (kind, list) ->
                    putString("list_$kind", ConfigurationJson.stored(list))
                }
            }
            validKinds.addAll(changed.keys)
        }
        // Keep the new entry identities even when persistence is unchanged: pending
        // peek/expand requests are invalidated by replacement, not value equality.
        cache.putAll(lists)
    }
}
