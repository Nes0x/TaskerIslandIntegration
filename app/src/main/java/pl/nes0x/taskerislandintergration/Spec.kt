package pl.nes0x.taskerislandintergration

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

/** Cała konfiguracja elementu to mapa tekstów (extras z Taskera albo pola z JSON-a). */
typealias Spec = Map<String, String>

fun Spec.s(k: String): String = this[k] ?: ""
fun Spec.b(k: String): Boolean = (this[k] ?: "").trim().lowercase() in setOf("true", "1", "yes", "tak")
fun Spec.i(k: String): Int? = this[k]?.trim()?.toIntOrNull()

fun Spec.hasExpanded(): Boolean = b("expanded") || keys.any { it.startsWith("exp_") && it != "exp_scrollable" }

internal val pageFields = setOf("exp_emoji", "exp_title", "exp_body", "exp_progress", "exp_progress_label", "exp_rows", "exp_image_b64")

/** Content overrides for tap-based pages in an expanded remote surface. */
internal fun Spec.expandedPages(): List<Spec>? = runCatching {
    val array = JSONArray(s("exp_pages"))
    require(array.length() in 1..8)
    (0 until array.length()).map { index ->
        jsonToSpec(array.getJSONObject(index)).also { page ->
            require(page.isNotEmpty() && page.keys.all { it in pageFields })
        }
    }
}.getOrNull()

fun Spec.compactCellSpecs(): List<Spec>? = runCatching {
    val array = JSONArray(s("compact_cells"))
    require(array.length() in 1..2)
    val cells = (0 until array.length()).map { jsonToSpec(array.getJSONObject(it)) }
    require(cells.all { it.s("text").isNotBlank() || it.s("emoji").isNotBlank() || it.s("icon_b64").isNotBlank() })
    val keys = cells.map { it.s("key").trim().take(18) }.filter { it.isNotEmpty() }
    require(keys.distinct().size == keys.size)
    cells
}.getOrNull()

fun Spec.hasBriefPage(): Boolean = !s("page").trim().equals("false", ignoreCase = true)

fun Spec.briefTap(): String = this["brief_tap"] ?: this["tap"] ?: "default"

fun Spec.surfaceKey(kind: String): String = surfaceKeyFor(kind, s("key"))

internal fun surfaceKeyFor(kind: String, key: String): String = when (kind) {
    "brief" -> com.sameerasw.island.sdk.IslandSurfaceKey.brief(key)
    "attach" -> com.sameerasw.island.sdk.IslandSurfaceKey.attachment(key)
    else -> key
}

fun colorInt(s: String?): Int? =
    s?.trim()?.takeIf { it.isNotEmpty() }?.let {
        if (it.equals("transparent", true)) 0 else runCatching { android.graphics.Color.parseColor(it) }.getOrNull()
    }

fun colorOf(s: String?): Color? = colorInt(s)?.let { Color(it) }

/** "Etykieta=wartość;Etykieta2=wartość2" albo JSON: [{"label":"A","id":"a"}] */
fun pairs(raw: String, a: String, b: String): List<Pair<String, String>> {
    val t = raw.trim()
    if (t.isEmpty()) return emptyList()
    if (t.startsWith("[")) {
        return runCatching {
            val arr = JSONArray(t)
            (0 until arr.length().coerceAtMost(BuilderJson.ROWS_LIMIT)).map { i ->
                val o = arr.getJSONObject(i)
                o.optString(a) to o.optString(b)
            }
        }.getOrDefault(emptyList())
    }
    return t.split(";").asSequence().map { it.trim() }.filter { it.isNotEmpty() }
        .take(BuilderJson.ROWS_LIMIT).map {
        it.substringBefore("=") to (if (it.contains("=")) it.substringAfter("=") else it.substringBefore("="))
    }.toList()
}

fun jsonToSpec(text: String): Spec {
    require(text.length <= IslandEntries.MAX_REQUEST_CHARS) { tr("Za duże dane dla IPC.", "Payload too large for IPC.") }
    return jsonToSpec(BuilderJson.parse(text))
}

internal fun jsonToSpec(o: JSONObject): Spec {
    val m = LinkedHashMap<String, String>()
    o.keys().forEach { m[it] = if (o.isNull(it)) "" else o.get(it).toString() }
    return m
}
