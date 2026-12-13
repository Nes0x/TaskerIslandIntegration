package pl.nes0x.taskerislandintergration

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

/** Cała konfiguracja elementu to mapa tekstów (extras z Taskera albo pola z JSON-a). */
typealias IslandConfiguration = Map<String, String>

fun IslandConfiguration.stringValue(fieldName: String): String = this[fieldName] ?: ""
fun IslandConfiguration.booleanValue(fieldName: String): Boolean = (this[fieldName] ?: "").trim().lowercase() in setOf("true", "1", "yes", "tak")
fun IslandConfiguration.integerOrNull(fieldName: String): Int? = this[fieldName]?.trim()?.toIntOrNull()

fun IslandConfiguration.hasExpanded(): Boolean = booleanValue("expanded") || keys.any { it.startsWith("exp_") && it != "exp_scrollable" }

internal val pageFields = setOf("exp_emoji", "exp_title", "exp_body", "exp_progress", "exp_progress_label", "exp_rows", "exp_image_b64")

/** Content overrides for tap-based pages in an expanded remote surface. */
internal fun IslandConfiguration.expandedPages(): List<IslandConfiguration>? = runCatching {
    val array = JSONArray(stringValue("exp_pages"))
    require(array.length() in 1..8)
    (0 until array.length()).map { index ->
        parseConfiguration(array.getJSONObject(index)).also { page ->
            require(page.isNotEmpty() && page.keys.all { it in pageFields })
        }
    }
}.getOrNull()

fun IslandConfiguration.compactCellConfigurations(): List<IslandConfiguration>? = runCatching {
    val array = JSONArray(stringValue("compact_cells"))
    require(array.length() in 1..2)
    val cells = (0 until array.length()).map { parseConfiguration(array.getJSONObject(it)) }
    require(cells.all { it.stringValue("text").isNotBlank() || it.stringValue("emoji").isNotBlank() || it.stringValue("icon_b64").isNotBlank() })
    val keys = cells.map { it.stringValue("key").trim().take(18) }.filter { it.isNotEmpty() }
    require(keys.distinct().size == keys.size)
    cells
}.getOrNull()

fun IslandConfiguration.hasBriefPage(): Boolean = !stringValue("page").trim().equals("false", ignoreCase = true)

fun IslandConfiguration.briefTap(): String = this["brief_tap"] ?: this["tap"] ?: "default"

fun IslandConfiguration.surfaceKey(kind: String): String = surfaceKeyFor(kind, stringValue("key"))

internal fun surfaceKeyFor(kind: String, key: String): String = when (kind) {
    "brief" -> com.sameerasw.island.sdk.IslandSurfaceKey.brief(key)
    "attach" -> com.sameerasw.island.sdk.IslandSurfaceKey.attachment(key)
    else -> key
}

fun parseColorValue(colorText: String?): Int? =
    colorText?.trim()?.takeIf { it.isNotEmpty() }?.let {
        if (it.equals("transparent", true)) 0 else runCatching { android.graphics.Color.parseColor(it) }.getOrNull()
    }

fun colorOf(colorText: String?): Color? = parseColorValue(colorText)?.let { Color(it) }

/** "Etykieta=wartość;Etykieta2=wartość2" albo JSON: [{"label":"A","id":"a"}] */
fun pairs(raw: String, firstField: String, secondField: String): List<Pair<String, String>> {
    val trimmedInput = raw.trim()
    if (trimmedInput.isEmpty()) return emptyList()
    if (trimmedInput.startsWith("[")) {
        return runCatching {
            val entries = JSONArray(trimmedInput)
            (0 until entries.length().coerceAtMost(BuilderJson.ROWS_LIMIT)).map { index ->
                val jsonObject = entries.getJSONObject(index)
                jsonObject.optString(firstField) to jsonObject.optString(secondField)
            }
        }.getOrDefault(emptyList())
    }
    return trimmedInput.split(";").asSequence().map { it.trim() }.filter { it.isNotEmpty() }
        .take(BuilderJson.ROWS_LIMIT).map {
        it.substringBefore("=") to (if (it.contains("=")) it.substringAfter("=") else it.substringBefore("="))
    }.toList()
}

fun parseConfiguration(text: String): IslandConfiguration {
    require(text.length <= IslandEntries.MAX_REQUEST_CHARS) { localizedText("Za duże dane dla IPC.", "Payload too large for IPC.") }
    return parseConfiguration(BuilderJson.parse(text))
}

internal fun parseConfiguration(jsonObject: JSONObject): IslandConfiguration {
    val configuration = LinkedHashMap<String, String>()
    jsonObject.keys().forEach { configuration[it] = if (jsonObject.isNull(it)) "" else jsonObject.get(it).toString() }
    return configuration
}
