package pl.nes0x.taskerislandintergration

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom

/** Zapis konfiguracji i wpisów Wyspy. */
object Store {
    private val cache = HashMap<String, List<Spec>>()
    private val random = SecureRandom()
    private fun p(c: Context) = c.getSharedPreferences("island", Context.MODE_PRIVATE)

    @Synchronized
    fun token(c: Context): String {
        val preferences = p(c)
        preferences.getString("token", null)?.takeIf(String::isNotBlank)?.let { return it }
        val generated = newToken()
        check(preferences.edit().putString("token", generated).commit()) { "Could not persist API token" }
        return generated
    }

    fun setToken(c: Context, t: String) {
        require(t.isNotBlank() && t.length <= 256) { "API token must contain 1 to 256 characters" }
        p(c).edit().putString("token", t).apply()
    }

    fun rotateToken(c: Context): String = newToken().also { setToken(c, it) }

    private fun newToken(): String = Base64.encodeToString(
        ByteArray(32).also(random::nextBytes),
        Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
    )

    fun isAuthorized(c: Context, presented: String?): Boolean {
        if (presented != null && presented.length > 256) return false
        val expected = token(c).toByteArray(StandardCharsets.UTF_8)
        val actual = presented.orEmpty().toByteArray(StandardCharsets.UTF_8)
        val matches = MessageDigest.isEqual(expected, actual)
        return matches || (allowUnauthenticatedAccess(c) && presented.isNullOrEmpty())
    }

    fun allowUnauthenticatedAccess(c: Context): Boolean = p(c).getBoolean("allow_unauthenticated", false)
    fun setAllowUnauthenticatedAccess(c: Context, enabled: Boolean) =
        p(c).edit().putBoolean("allow_unauthenticated", enabled).apply()

    fun theme(c: Context): AppTheme {
        val saved = p(c).getString("theme", null)
        return AppTheme.entries.firstOrNull { it.name == saved } ?: AppTheme.SYSTEM
    }

    fun setTheme(c: Context, theme: AppTheme) = p(c).edit().putString("theme", theme.name).apply()

    /** Bezpiecznik: dopóki false, NIC w tym kodzie nie otwiera aplikacji (open_app zamienia się w callback). */
    fun allowOpen(c: Context): Boolean = p(c).getBoolean("allow_open", false)
    fun setAllowOpen(c: Context, v: Boolean) = p(c).edit().putBoolean("allow_open", v).apply()

    @Synchronized
    fun load(c: Context, kind: String): List<Spec> = cache.getOrPut(kind) {
        try {
            val a = JSONArray(p(c).getString("list_$kind", "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                val m = LinkedHashMap<String, String>()
                o.keys().forEach { k -> m[k] = o.optString(k) }
                m as Spec
            }
        } catch (e: Exception) { emptyList() }
    }

    fun save(c: Context, kind: String, list: List<Spec>) = save(c, mapOf(kind to list))

    @Synchronized
    fun save(c: Context, lists: Map<String, List<Spec>>) {
        val edit = p(c).edit()
        lists.forEach { (kind, list) ->
            val array = JSONArray()
            list.forEach { spec -> array.put(JSONObject(spec)) }
            edit.putString("list_$kind", array.toString())
        }
        edit.apply()
        cache.putAll(lists)
    }
}
