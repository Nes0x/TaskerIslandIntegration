package pl.nes0x.taskerislandintegration.builder

import android.content.Context
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.Gestures
import pl.nes0x.taskerislandintegration.configuration.booleanValue
import pl.nes0x.taskerislandintegration.configuration.briefTap
import pl.nes0x.taskerislandintegration.configuration.hasBriefPage
import pl.nes0x.taskerislandintegration.configuration.hasExpanded
import pl.nes0x.taskerislandintegration.configuration.integerOrNull
import pl.nes0x.taskerislandintegration.configuration.isDisabled
import pl.nes0x.taskerislandintegration.configuration.stringValue
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderRules

internal fun BuilderState.events(context: Context, allowOpen: Boolean, rules: BuilderRules = rules()): List<String> {
    if (mode == "action") return emptyList()
    if (mode == "option") return buildList {
        add(context.getString(R.string.inline_option_id_option_key_value_t_2d0d3de5))
        if ("callback" in Gestures.tokens(rules.payload().stringValue("on_expire"), allowOpen)) add("expire")
    }
    val payload = rules.payload()
    val expandable = payload.hasExpanded()
    fun callback(actions: String) = "callback" in Gestures.tokens(actions, allowOpen)
    fun fires(field: String, default: String = "") = callback(payload[field] ?: default)
    val callbackEvents = mutableListOf<String>()
    if (mode == "item") {
        if (!payload.isDisabled("compact_visible") && fires("tap", if (expandable) "default" else "callback")) callbackEvents += "tap"
        if (fires("long_press", "callback")) callbackEvents += context.getString(R.string.inline_long_unavailable_if_essentia_003c8b1c)
        if (fires("on_open", "callback")) callbackEvents += "open"
    }
    if (mode == "brief" && payload.hasBriefPage() && callback(payload.briefTap())) callbackEvents += context.getString(R.string.inline_tap_when_the_card_page_opens_cb44317a)
    if (mode == "brief" && callback(payload.stringValue("card_tap"))) callbackEvents += context.getString(R.string.event_card_tap)
    val hasSurface = when (mode) {
        "brief" -> payload.hasBriefPage()
        "item" -> expandable
        else -> true
    }
    if (hasSurface) {
        if (fires("expanded_tap", "callback")) callbackEvents += "expanded_tap"
        if (payload.containsKey("exp_input") && fires("input_action", "callback")) callbackEvents += context.getString(R.string.inline_input_value_entered_text_653cec3f)
        buttons.filter { it.label.isNotBlank() && callback(it.actions) }.forEach {
            callbackEvents += "button · ${it.label} · %id = ${it.identifier.ifBlank { context.getString(R.string.inline_empty_cbd61297) }}" +
                if (it.value.isNotBlank()) " · %value = ${it.value}" else ""
        }
        if (rules.pages.orEmpty().size > 1 && fires("on_page")) callbackEvents += context.getString(R.string.inline_page_value_page_number_5ecf6eb0)
        if (fires("on_shown")) callbackEvents += "shown"
        if (fires("on_hidden")) callbackEvents += "hidden"
    }
    val expandedTimeout = payload.integerOrNull("expanded_timeout_s")
    if (expandable && (expandedTimeout == null || expandedTimeout > 0) && fires("on_timeout")) callbackEvents += "timeout"
    if (mode == "item" && payload.booleanValue("dismissible") && fires("on_dismiss")) callbackEvents += "dismiss"
    if (fires("on_expire")) callbackEvents += "expire"
    return callbackEvents
}
