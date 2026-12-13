package pl.nes0x.taskerislandintergration

import org.json.JSONArray
import org.json.JSONObject

data class SurfaceButton(
    val label: String = "",
    val identifier: String = "",
    val actions: String = "",
    val value: String = "",
) {
    companion object {
        const val LIMIT = 4

        fun parse(raw: String): List<SurfaceButton> {
            if (!raw.trimStart().startsWith("[")) {
                return pairs(raw, "label", "id").map { (label, identifier) -> legacy(label, identifier) }.take(LIMIT)
            }
            val entries = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
            return (0 until entries.length()).mapNotNull { index ->
                val entry = entries.optJSONObject(index) ?: return@mapNotNull null
                val button = legacy(entry.optString("label"), entry.optString("id"))
                button.copy(
                    identifier = if (entry.has("actions")) entry.optString("id") else button.identifier,
                    actions = if (entry.has("actions")) entry.optString("actions") else button.actions,
                    value = entry.optString("value"),
                )
            }.filter { it.label.isNotBlank() }.take(LIMIT)
        }

        private fun legacy(label: String, rawIdentifier: String): SurfaceButton {
            val identifier = rawIdentifier.substringBefore('@')
            val localActions = rawIdentifier.split('@').drop(1)
            val actions = (listOf("callback").filter { identifier.isNotEmpty() } + localActions).joinToString("+")
            return SurfaceButton(label, identifier, actions)
        }

        fun encode(buttons: List<SurfaceButton>): String {
            val entries = JSONArray()
            buttons.filter { it.label.isNotBlank() }.take(LIMIT).forEach {
                entries.put(JSONObject().put("label", it.label).put("id", it.identifier).put("actions", it.actions).put("value", it.value))
            }
            return if (entries.length() == 0) "" else entries.toString()
        }
    }
}
