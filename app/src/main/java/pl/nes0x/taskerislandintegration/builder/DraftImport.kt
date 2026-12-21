package pl.nes0x.taskerislandintegration.builder

import android.content.Context
import org.json.JSONObject
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.ConfigurationJson
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.SurfaceButton
import pl.nes0x.taskerislandintegration.configuration.SurfaceRow
import pl.nes0x.taskerislandintegration.configuration.normalizeBriefTap
import pl.nes0x.taskerislandintegration.configuration.normalizedChoice
import pl.nes0x.taskerislandintegration.configuration.parseConfiguration
import pl.nes0x.taskerislandintegration.configuration.stringValue
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderRules
import pl.nes0x.taskerislandintegration.configuration.validation.ListValidator
import pl.nes0x.taskerislandintegration.configuration.validation.configurationMode
import pl.nes0x.taskerislandintegration.configuration.validation.modeSchema

/** Parse into private data first. Only apply a complete, accepted document to the editor. */
internal class DraftImport(
    val mode: String,
    val original: JSONObject,
    val values: IslandConfiguration,
    val buttons: List<SurfaceButton>,
    val rows: List<SurfaceRow>,
    val unknown: List<String>,
) {
    companion object {
        fun parse(context: Context, text: String, acceptUnknown: Boolean = false): DraftImport {
            val jsonObject = ConfigurationJson.parse(text)
            val importedValues = parseConfiguration(jsonObject).toMutableMap()
            val newMode = configurationMode(context, importedValues)
            if (newMode == "action") {
                importedValues["action"] = importedValues.stringValue("action").normalizedChoice()
                importedValues["kind"]?.let { importedValues["kind"] = it.normalizedChoice() }
            } else importedValues.remove("kind")
            if (newMode == "brief") importedValues.normalizeBriefTap()
            val fields = modeSchema(newMode).fields
            val unknown = (importedValues.keys - fields.keys).toMutableList()
            ListValidator.cleanLists(importedValues, unknown, "")
            require(acceptUnknown || unknown.isEmpty()) {
                context.getString(R.string.inline_unsupported_fields_8f387403) + " · " + unknown.joinToString()
            }
            val values = importedValues.filterKeys { it in fields }.toMutableMap()
            val buttons = values.takeList("exp_buttons", SurfaceButton::parse)
            val rows = values.takeList("exp_rows", SurfaceRow::parse)
            jsonObject.remove("token")
            return DraftImport(newMode, jsonObject, values, buttons, rows, unknown)
        }

        // A whole-list variable and an explicit clear must stay in the raw fields.
        private fun <T> MutableMap<String, String>.takeList(key: String, parse: (String) -> List<T>): List<T> {
            val value = get(key) ?: return emptyList()
            if (ConfigurationJson.isVariable(value)) return emptyList()
            return parse(value).also { if (it.isNotEmpty()) remove(key) }
        }
    }

    fun validate(context: Context) {
        val errors = BuilderRules(mode, draftFields(values, buttons, rows)).errors(context)
        require(errors.isEmpty()) { errors.joinToString() }
    }
}

internal fun draftFields(
    values: IslandConfiguration, buttons: List<SurfaceButton>, rows: List<SurfaceRow>,
): IslandConfiguration = buildMap {
    putAll(values)
    if (buttons.isNotEmpty()) put("exp_buttons", SurfaceButton.encode(buttons))
    if (rows.isNotEmpty()) put("exp_rows", ConfigurationJson.rows(rows))
}
