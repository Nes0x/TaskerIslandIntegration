package pl.nes0x.taskerislandintegration.configuration.validation

import android.content.Context
import com.sameerasw.island.sdk.IslandSurfaceKey
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.IslandConfiguration
import pl.nes0x.taskerislandintegration.configuration.MAX_REQUEST_CHARS
import pl.nes0x.taskerislandintegration.configuration.MAX_REQUEST_FIELDS
import pl.nes0x.taskerislandintegration.configuration.entryLimits
import pl.nes0x.taskerislandintegration.configuration.normalizeBriefTap
import pl.nes0x.taskerislandintegration.configuration.normalizedKind
import pl.nes0x.taskerislandintegration.configuration.stringValue

internal fun configurationMode(context: Context, configuration: IslandConfiguration) =
    if (configuration.stringValue("action").isNotBlank()) "action" else targetKind(context, configuration)

internal fun validateInput(context: Context, raw: IslandConfiguration): IslandConfiguration {
    require(raw.size <= MAX_REQUEST_FIELDS) { context.getString(R.string.inline_too_many_input_fields_3ec04918) }
    require(raw.entries.sumOf { it.key.length.toLong() + it.value.length } <= MAX_REQUEST_CHARS) {
        context.getString(R.string.inline_payload_too_large_for_ipc_19cbeff0)
    }
    require(raw.stringValue("token").length <= 256) { context.getString(R.string.inline_invalid_token_adc51146) }

    val normalized = raw.toMutableMap()
    val action = normalized.stringValue("action").trim().lowercase()
    normalized["action"]?.let { normalized["action"] = action }
    val mode = if (action.isNotBlank()) "action" else targetKind(context, normalized)
    if (mode == "brief") normalized.normalizeBriefTap()
    if (action == "clear" && normalized.stringValue("kind").isBlank()) normalized.remove("kind")
    val rules = BuilderRules(mode, normalized)
    val allowed = rules.fields.keys + "kind" + (if (action.isBlank()) setOf("action") else emptySet())
    val unknown = normalized.keys - allowed
    require(unknown.isEmpty()) {
        context.getString(R.string.inline_unsupported_fields_1_s_83004d87, unknown.sorted().joinToString())
    }
    val errors = rules.errors(context, runtime = true)
    require(errors.isEmpty()) { errors.joinToString() }
    return normalized
}

internal fun targetKind(context: Context, raw: IslandConfiguration): String = raw.normalizedKind().also {
    require(it in entryLimits) { context.getString(R.string.inline_unknown_type_1_s_3e255b07, it) }
}

internal fun validateKey(context: Context, kind: String, key: String) {
    require(kind != "item" || (!IslandSurfaceKey.isBrief(key) && !IslandSurfaceKey.isAttachment(key))) {
        context.getString(R.string.inline_pill_keys_cannot_start_with_73925d19)
    }
    require(kind != "option" || '=' !in key) { context.getString(R.string.inline_switch_keys_cannot_contain_53832a4b) }
}
