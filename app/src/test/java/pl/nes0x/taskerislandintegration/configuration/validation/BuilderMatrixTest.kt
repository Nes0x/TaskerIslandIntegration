package pl.nes0x.taskerislandintegration.configuration.validation

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import pl.nes0x.taskerislandintegration.configuration.surfaceField
import pl.nes0x.taskerislandintegration.host.EssentialsHost
import pl.nes0x.taskerislandintegration.host.Publisher
import pl.nes0x.taskerislandintegration.host.extendedFields

@RunWith(Parameterized::class)
class BuilderMatrixTest(private val mode: String, private val key: String) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} · {1}")
        fun cases() = MODES.flatMap { (mode, _) ->
            BuilderRules(mode, emptyMap()).fields.keys.map { arrayOf(mode, it) }
        }
    }

    @Test fun activeFieldSurvivesOnlyOnCompatibleTargets() {
        val raw = mutableMapOf<String,String>()
        if (mode == "action") raw["action"] = when (key) {
            "entries" -> "batch"
            "peek_ms" -> "peek"
            else -> "remove"
        }
        when (key) {
            "on_expire" -> raw["expire_s"] = "10"
            "on_page" -> raw["exp_pages"] = """[{"exp_title":"a"},{"exp_title":"b"}]"""
            "on_dismiss" -> raw["dismissible"] = "true"
            "input_action", "input_clear", "exp_input_button" -> raw["exp_input"] = "x"
            "exp_button_columns" -> raw["exp_buttons"] = "OK=ok"
            "exp_progress_label" -> raw["exp_progress"] = "0"
            "icon_tone","icon_solo_only" -> raw["emoji"] = "☀"
            "text_tone","solo_only" -> raw["text"] = "x"
            "text2_tone","text2_solo_only" -> raw["text2"] = "x"
            "trailing_tone" -> raw["trailing_text"] = "x"
            "tone" -> if (mode == "brief") raw["emoji"] = "☀"
            "beat_offset_ms" -> raw["beat_ms"] = "500"
            "peek_ms" -> if (mode == "item") raw["peek"] = "true"
        }
        if (mode == "item") raw["expanded"] = "true"
        if (key != "action") raw[key] = "%my_variable"
        val rules = BuilderRules(mode, raw)
        assertTrue(rules.active(key))
        assertEquals(raw[key], rules.payload()[key])
        for (publisher in Publisher.entries) {
            val host = EssentialsHost(publisher,"test",76)
            assertEquals(key !in extendedFields || publisher == Publisher.NES0X, key in host.compatible(rules.payload()))
        }
        if (surfaceField(key) && mode in setOf("item","brief")) {
            raw[if (mode == "item") "expanded" else "page"] = "false"
            assertFalse(key in BuilderRules(mode, raw).payload())
        }
    }
}
