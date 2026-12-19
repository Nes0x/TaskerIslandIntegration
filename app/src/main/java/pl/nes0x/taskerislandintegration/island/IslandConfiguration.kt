package pl.nes0x.taskerislandintegration

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.toColorInt
import com.sameerasw.island.sdk.IslandCardShape
import org.json.JSONArray
import org.json.JSONObject

/** Cała konfiguracja elementu to mapa tekstów (extras z Taskera albo pola z JSON-a). */
typealias IslandConfiguration = Map<String, String>

fun IslandConfiguration.stringValue(fieldName: String): String = this[fieldName] ?: ""
private val enabledValues = setOf("true", "1", "yes", "tak")
fun IslandConfiguration.booleanValue(fieldName: String): Boolean = this[fieldName]?.trim()?.lowercase() in enabledValues
internal fun IslandConfiguration.isDisabled(fieldName: String) = stringValue(fieldName).trim().equals("false", true)
fun IslandConfiguration.integerOrNull(fieldName: String): Int? = this[fieldName]?.trim()?.toIntOrNull()

fun IslandConfiguration.hasExpanded(): Boolean = booleanValue("expanded") || keys.any { it.startsWith("exp_") && it != "exp_scrollable" }

internal val pageFields = setOf("exp_emoji", "exp_icon_b64", "exp_title", "exp_body", "exp_progress", "exp_progress_label", "exp_rows", "exp_image_b64")

internal fun IslandConfiguration.withPageDetails(page: IslandConfiguration): IslandConfiguration {
    val inherited = if ("exp_emoji" in page || "exp_icon_b64" in page) this - setOf("exp_emoji", "exp_icon_b64") else this
    return inherited + page
}

/** Content overrides for tap-based pages in an expanded remote surface. */
internal fun IslandConfiguration.expandedPages(): List<IslandConfiguration>? = parseArray("exp_pages") { array ->
    require(array.length() in 1..8)
    (0 until array.length()).map { index ->
        parseConfiguration(array.getJSONObject(index)).also { page ->
            require(page.isNotEmpty() && page.keys.all { it in pageFields })
        }
    }
}

private inline fun IslandConfiguration.parseArray(
    key: String, parse: (JSONArray) -> List<IslandConfiguration>,
): List<IslandConfiguration>? {
    val value = this[key]?.takeIf { it.isNotBlank() } ?: return null
    return try {
        parse(JSONArray(value))
    } catch (_: org.json.JSONException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

fun IslandConfiguration.compactCellConfigurations(): List<IslandConfiguration>? = parseArray("compact_cells") { array ->
    require(array.length() in 1..2)
    val cells = (0 until array.length()).map { parseConfiguration(array.getJSONObject(it)) }
    require(cells.all { it.stringValue("text").isNotBlank() || it.stringValue("emoji").isNotBlank() || it.stringValue("icon_b64").isNotBlank() })
    val keys = cells.map { it.stringValue("key").trim().take(18) }.filter { it.isNotEmpty() }
    require(keys.distinct().size == keys.size)
    cells
}

fun IslandConfiguration.hasBriefPage(): Boolean = !isDisabled("page")

internal fun MutableMap<String, String>.normalizeBriefTap() {
    remove("tap")?.let { putIfAbsent("brief_tap", it) }
}

fun IslandConfiguration.briefTap(): String = this["brief_tap"] ?: this["tap"] ?: "default"

fun IslandConfiguration.surfaceKey(kind: String): String =
    surfaceKeyFor(kind, stringValue("key"), stringValue("shape"))

internal fun briefCardShape(value: String): String =
    if (value.trim().equals(IslandCardShape.SQUARE, ignoreCase = true)) IslandCardShape.SQUARE else IslandCardShape.WIDE

internal fun surfaceKeyFor(kind: String, key: String, shape: String = ""): String = when (kind) {
    "brief" -> com.sameerasw.island.sdk.IslandSurfaceKey.brief(key)
    "card" -> com.sameerasw.island.sdk.IslandSurfaceKey.card(
        key,
        briefCardShape(shape),
    )
    "attach" -> com.sameerasw.island.sdk.IslandSurfaceKey.attachment(key)
    else -> key
}

fun parseColorValue(colorText: String?): Int? =
    colorText?.trim()?.takeIf { it.isNotEmpty() }?.let {
        if (it.equals("transparent", true)) 0 else runCatching { it.toColorInt() }.getOrNull()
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
    return shorthandEntries(trimmedInput)
        .take(BuilderJson.ROWS_LIMIT).map {
        it.substringBefore("=") to it.substringAfter("=")
    }.toList()
}

internal fun shorthandEntries(text: String) = text.splitToSequence(';').map { it.trim() }.filter { it.isNotEmpty() }

fun parseConfiguration(context: Context, text: String): IslandConfiguration {
    require(text.length <= IslandEntries.MAX_REQUEST_CHARS) { context.getString(R.string.inline_payload_too_large_for_ipc_19cbeff0) }
    return parseConfiguration(BuilderJson.parse(text))
}

internal fun parseConfiguration(jsonObject: JSONObject): IslandConfiguration {
    val configuration = LinkedHashMap<String, String>()
    jsonObject.keys().forEach { configuration[it] = if (jsonObject.isNull(it)) "" else jsonObject.get(it).toString() }
    return configuration
}
