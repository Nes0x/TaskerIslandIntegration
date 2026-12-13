package pl.nes0x.taskerislandintergration

import org.json.JSONArray
import org.json.JSONObject

data class SurfaceButton(
    val label: String = "",
    val id: String = "",
    val actions: String = "",
    val value: String = "",
) {
    companion object {
        const val LIMIT = 4

        fun parse(raw: String): List<SurfaceButton> {
            if (!raw.trimStart().startsWith("[")) {
                return pairs(raw, "label", "id").map { (label, id) -> legacy(label, id) }.take(LIMIT)
            }
            val entries = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
            return (0 until entries.length()).mapNotNull { index ->
                val entry = entries.optJSONObject(index) ?: return@mapNotNull null
                val button = legacy(entry.optString("label"), entry.optString("id"))
                button.copy(
                    id = if (entry.has("actions")) entry.optString("id") else button.id,
                    actions = if (entry.has("actions")) entry.optString("actions") else button.actions,
                    value = entry.optString("value"),
                )
            }.filter { it.label.isNotBlank() }.take(LIMIT)
        }

        private fun legacy(label: String, rawId: String): SurfaceButton {
            val id = rawId.substringBefore('@')
            val localActions = rawId.split('@').drop(1)
            val actions = (listOf("callback").filter { id.isNotEmpty() } + localActions).joinToString("+")
            return SurfaceButton(label, id, actions)
        }

        fun encode(buttons: List<SurfaceButton>): String {
            val entries = JSONArray()
            buttons.filter { it.label.isNotBlank() }.take(LIMIT).forEach {
                entries.put(JSONObject().put("label", it.label).put("id", it.id).put("actions", it.actions).put("value", it.value))
            }
            return if (entries.length() == 0) "" else entries.toString()
        }
    }
}
