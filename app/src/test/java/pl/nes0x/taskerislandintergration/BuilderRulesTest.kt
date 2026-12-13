package pl.nes0x.taskerislandintergration

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BuilderRulesTest {
    @Test fun allFieldsRespectTypeAndAvailability() {
        val fields = GROUPS.flatMap { it.fields }.map { it.key }.distinct()
        for ((mode, _) in MODES) {
            val rules = BuilderRules(mode, emptyMap())
            for (key in fields) {
                val supported = GROUPS.any { mode in it.kinds && it.fields.any { f -> f.key == key } }
                assertEquals("$mode/$key", supported, key in rules.fields)
                if (!supported) assertFalse(rules.active(key))
            }
        }
    }

    @Test fun schemaPreservesFieldOrderAndSharesOnlyMetadata() {
        for ((mode, _) in MODES) {
            val expected = GROUPS.filter { mode in it.kinds }.flatMap { it.fields }
            val schema = modeSchema(mode)
            assertEquals(expected.associateBy { it.key }, schema.fields)
            assertEquals(expected.filter { it.key !in schema.advanced }, schema.basic)
        }
        val visible = BuilderRules("item", mapOf("expanded" to "true"))
        val hidden = BuilderRules("item", mapOf("expanded" to "false"))
        assertSame(visible.fields, hidden.fields)
        assertTrue(visible.active("exp_title"))
        assertFalse(hidden.active("exp_title"))
        assertTrue(modeSchema("unknown").fields.isEmpty())
    }

    @Test fun editsCreateNewDraftsWithoutChangingPreviousPayloads() {
        val state = BuilderState()
        state.set("text", "first")
        val first = state.rules()
        val payload = first.payload()
        state.set("text", "second")
        assertSame(payload, first.payload())
        assertEquals("first", payload["text"])
        assertEquals("second", state.spec()["text"])
    }

    @Test fun commandsHaveSeparateArguments() {
        val raw = mapOf("kind" to "item", "key" to "a", "peek_ms" to "1500", "entries" to "[{}]")
        val cases = mapOf("clear" to setOf("kind"), "batch" to setOf("entries"), "republish" to emptySet(),
            "remove" to setOf("kind","key"), "peek" to setOf("key","peek_ms"), "expand" to setOf("key"),
            "collapse" to setOf("kind","key"), "dismiss" to setOf("kind","key"),
            "open_app" to setOf("kind","key"), "keep_alive" to setOf("kind","key"))
        for ((command, keys) in cases) assertEquals(keys + "action",
            BuilderRules("action", raw + ("action" to command)).payload().keys)
    }

    @Test fun pillBudgetLineInheritanceAndImagePrecedence() {
        val st = BuilderState()
        st.values.putAll(mapOf("emoji" to "🙂", "icon_b64" to "image", "text" to "A", "text2" to "B"))
        assertEquals(setOf("icon_b64","text"), st.spec().keys)
        st.set("compact_cells", """[{"text":"custom"}]""")
        assertEquals(setOf("compact_cells","line_start","line_icon_b64"), st.spec().keys)
        st.set("line_visible", "false")
        assertEquals(setOf("compact_cells","line_visible"), st.spec().keys)
        st.set("compact_cells","")
        st.set("emoji","")
        st.set("icon_b64","")
        assertEquals("B", st.spec()["text2"])
    }

    @Test fun surfaceGatesAndMergeClear() {
        val st = BuilderState()
        st.importJson("""{"key":"a","exp_title":"hi","input_action":"callback","on_page":"callback","expanded_timeout_s":0,"on_timeout":"remove"}""")
        assertEquals(setOf("key","exp_title","expanded_timeout_s"), st.spec().keys)
        val old = st.spec()
        st.set("expanded","false")
        st.set("merge","true")
        assertFalse(st.spec().hasExpanded())
        val result = IslandEntries.upsert(listOf(old), "item","a",st.spec(),0).single()
        assertFalse(result.hasExpanded())
        st.set("expanded","true")
        assertEquals("hi", st.spec()["exp_title"])
        st.set("exp_input","note")
        assertTrue("input_action" in st.spec())
    }

    @Test fun roundTripAndAtomicImport() {
        val st = BuilderState()
        st.importJson("""json:{"kind":"brief","merge":true,"title":"","page":false,"tap":"callback","exp_title":"hidden","expire_s":0,"token":"secret","data":{"emoji":"🪴"}}""")
        val json = st.json()
        assertEquals(false,json.get("page"))
        assertEquals(0,json.get("expire_s"))
        assertEquals("",json.get("title"))
        assertEquals("🪴", json.getJSONObject("data").getString("emoji"))
        assertFalse(json.has("token"))
        assertFalse(json.has("brief_tap"))
        assertFalse(json.has("exp_title"))
        val before = st.spec()
        for (text in listOf("{", "{} trailing", """{"kind":"option"}""", """{"kind":"brief","unknown":true}""")) {
            assertTrue(runCatching { st.importJson(text, "brief") }.isFailure)
            assertEquals(before,st.spec())
        }
        st.importJson(json.toString())
        assertEquals(before, st.spec() + ("token" to "secret"))
    }

    @Test fun variablesConditionalAndRuntime() {
        val raw = mapOf("expanded" to "%flag", "exp_progress" to "%progress", "exp_body" to "%BATT% %TIME% %text %my_variable")
        val rules = BuilderRules("item",raw)
        assertEquals(raw, rules.payload())
        assertTrue(rules.errors().isEmpty())
        assertFalse(rules.errors(runtime = true).isEmpty())
        assertEquals(setOf("expanded"), BuilderRules("item", raw + ("expanded" to "false")).payload().keys)
        for (v in listOf("-1", "101", "NaN", "1.5")) assertTrue(BuilderRules("item",mapOf("exp_progress" to v)).errors().isNotEmpty())
    }

    @Test fun templatesSurviveRepeatedImports() {
        for ((name,json) in PRESETS) {
            val st = BuilderState()
            st.importJson(json)
            assertTrue(name + st.rules().errors(), st.rules().errors().isEmpty())
            val before = st.spec()
            repeat(3) { st.importJson(st.json().toString()) }
            assertEquals(name,before,st.spec())
        }
    }

    @Test fun pluginEventsIncludeLocalActionsAndDoNotInventIntentCallbacks() {
        val st = BuilderState()
        st.importJson("""{"kind":"brief","exp_buttons":[{"label":"Close","actions":"collapse"}]}""")
        assertTrue(st.rules().pluginEvents(false,false).any { it.startsWith("button") })
        assertFalse(st.events(false).any { it.startsWith("button") })
        st.set("page","false")
        assertTrue(st.rules().pluginEvents(false,false).isEmpty())
    }

    @Test fun nestedUnknownFieldsRequireConsentAndBatchDoesNotLeakDisabledSettings() {
        val st = BuilderState()
        val text = """{"kind":"brief","exp_buttons":[{"label":"OK","future":"a"}]}"""
        assertTrue(runCatching { st.importJson(text) }.exceptionOrNull()!!.message!!.contains("exp_buttons[0].future"))
        st.importJson("""{"action":"batch","entries":[{"expanded":false,"exp_title":"old","text":"ok"}]}""")
        assertFalse(st.spec().s("entries").contains("old"))
        st.set("entries","""[{"exp_progress":101}]""")
        assertFalse(st.errors().isEmpty())
    }

    @Test fun centralIntentValidationRejectsUnknownFieldsOversizedRowsAndDeepJson() {
        assertTrue(runCatching {
            IslandEntries.validateInput(mapOf("key" to "a", "unexpected" to "value"))
        }.isFailure)
        assertTrue("action" in IslandEntries.validateInput(mapOf("action" to "", "key" to "a")))

        val rows = (0..BuilderJson.ROWS_LIMIT).joinToString(",") { """{"label":"L$it","value":"V"}""" }
        assertTrue(runCatching {
            IslandEntries.validateInput(mapOf("key" to "rows", "exp_rows" to "[$rows]"))
        }.isFailure)

        val nested = """{"value":${"[".repeat(300)}0${"]".repeat(300)}}"""
        assertTrue(runCatching { jsonToSpec(nested) }.isFailure)
    }

    @Test fun unsupportedLegacyActionStaysEditableWithoutLeakingItsToken() {
        val state = BuilderState()
        state.openExisting("brief", mapOf("title" to "Day", "future" to "v2", "token" to "auth"))
        assertTrue(state.unsupported.isNotEmpty())
        val source = requireNotNull(state.rejectedSource)
        assertFalse(source.contains("auth"))
        assertEquals("auth", state.values["token"])
        state.importJson(source, "brief", acceptUnknown = true)
        assertEquals("Day", state.spec()["title"])
        assertNull(state.rejectedSource)
    }
}
