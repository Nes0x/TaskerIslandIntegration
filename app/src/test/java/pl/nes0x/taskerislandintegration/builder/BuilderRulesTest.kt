package pl.nes0x.taskerislandintegration

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BuilderRulesTest {
    private val context get() = RuntimeEnvironment.getApplication()
    @Test fun guideDistinguishesAllowedLineFromAutomaticOrBlockedDisplay() {
        assertEquals(R.string.line_hint_enable_after_send, afterSendLineHint(mapOf("line_visible" to "true")))
        assertEquals(R.string.line_hint_disabled, afterSendLineHint(mapOf("line_visible" to "false", "peek" to "true")))
        assertEquals(R.string.warn_expand_priority, afterSendLineHint(mapOf("expanded" to "true", "expand" to "true", "peek" to "true")))
        assertEquals(R.string.builder_hint_tasker_value, afterSendLineHint(mapOf("line_visible" to "%enable_line", "peek" to "true")))
        assertEquals(R.string.line_hint_add_content, afterSendLineHint(mapOf("peek" to "true")))
        assertEquals(R.string.line_hint_host_controls, afterSendLineHint(mapOf("peek" to "true", "text" to "%status")))
    }

    @Test fun feedbackPulseSignalsNewEntriesButNotRemovalOrReordering() {
        val empty = BuilderFeedback(emptyList(), emptyList(), emptyList())
        val initial = empty.copy(tips = listOf("Tip", "Another tip"))
        assertFalse(empty.hasNewEntriesSince(null))
        assertTrue(initial.hasNewEntriesSince(null))
        assertFalse(initial.hasNewEntriesSince(initial))
        assertFalse(initial.copy(tips = initial.tips.reversed()).hasNewEntriesSince(initial))
        assertFalse(empty.hasNewEntriesSince(initial))
        // Replacement and escalation are worth signaling even when the count stays the same.
        assertTrue(initial.copy(tips = listOf("Tip", "New tip")).hasNewEntriesSince(initial))
        assertTrue(initial.copy(problems = listOf("Tip"), tips = listOf("Another tip")).hasNewEntriesSince(initial))
    }

    @Test fun eventListsKeepPillGesturesOutOfLineOnlyConfigurations() {
        val state = BuilderState()
        state.setField("tap", "callback")
        state.setField("line_start", "Status")
        assertTrue("tap" in state.events(context, false))
        state.setField("compact_visible", "false")
        val rules = state.rules()
        assertFalse("tap" in state.events(context, false, rules))
        assertFalse("tap" in rules.pluginEvents(context, false, false))
        assertTrue("long" in rules.pluginEvents(context, false, false))
        assertEquals("callback", rules.payload().stringValue("tap"))
    }

    @Test fun sharedColorsStayOutsidePillAndKeepTheirPayloadKeys() {
        val rules = BuilderRules("item", mapOf(
            "emoji" to "!", "tone" to "accent", "icon_tone" to "none",
            "line_tone" to "alert", "accent" to "#122334",
        ))
        val groups = rules.schema.groups
        assertEquals(setOf("tone", "accent"), groups.single { it.title == R.string.builder_shared_colors }.fields.map { it.key }.toSet())
        assertNull(builderOptionCategory(R.string.builder_shared_colors))
        assertTrue(groups.single { it.title == R.string.inline_pill_4b10a36b }.fields.any { it.key == "icon_tone" })
        assertTrue(groups.single { it.title == R.string.inline_line_and_actions_after_sendi_9e9c5b1f }.fields.any { it.key == "line_tone" })
        assertEquals("accent", rules.payload().stringValue("tone"))
        assertEquals("none", rules.payload().stringValue("icon_tone"))
        assertEquals("alert", rules.payload().stringValue("line_tone"))
        assertEquals("#122334", rules.payload().stringValue("accent"))
    }

    @Test fun optionsGroupSettingsByWhatTheyChange() {
        fun section(mode: String, key: String) = modeSchema(mode).groups.single { group -> group.fields.any { it.key == key } }.title
        for (mode in listOf("item", "brief", "attach", "option")) {
            assertEquals(R.string.builder_update_item, section(mode, "merge"))
            assertEquals(section(mode, "expire_s"), section(mode, "on_expire"))
        }
        for (mode in listOf("item", "brief", "attach")) {
            assertEquals(section(mode, "exp_input"), section(mode, "input_action"))
            assertEquals(section(mode, "exp_pages"), section(mode, "on_page"))
            assertEquals(section(mode, "on_shown"), section(mode, "on_hidden"))
        }
        assertEquals(section("item", "placement"), section("item", "priority"))
        assertEquals(section("item", "dismissible"), section("item", "on_dismiss"))
        assertEquals(section("brief", "page_header"), section("brief", "page_height"))
    }

    @Test fun visualEditorCombinesLegacyTitleAndBriefHeightWithoutChangingUntouchedKeys() {
        val state = BuilderState()
        state.importJson(context, """{"kind":"brief","text":"Legacy title","exp_height":180}""")
        val rules = state.rules()
        assertTrue(rules.visibleInForm("title"))
        assertTrue(rules.visibleInForm("page_height"))
        assertFalse(rules.visibleInForm("text"))
        assertFalse(rules.visibleInForm("exp_height"))
        assertEquals("Legacy title", state.values.builderFieldValue("brief", "title"))
        assertEquals("180", state.values.builderFieldValue("brief", "page_height"))
        assertEquals("Legacy title", state.buildConfiguration()["text"])
        assertEquals("180", state.buildConfiguration()["exp_height"])

        state.setVisibleField("title", "New title")
        state.setVisibleField("page_height", "200")
        assertEquals("New title", state.buildConfiguration()["title"])
        assertEquals("200", state.buildConfiguration()["page_height"])
        assertFalse("text" in state.values)
        assertFalse("exp_height" in state.values)

        state.importJson(context, """{"kind":"option","text":"Legacy switch label"}""")
        assertEquals("Legacy switch label", state.values.builderFieldValue("option", "title"))
        assertFalse(state.rules().visibleInForm("text"))
        state.setVisibleField("title", "New switch label")
        assertEquals("New switch label", state.buildConfiguration()["title"])
        assertFalse("text" in state.values)
    }

    @Test fun optionsNestUnderTheirComponentAndHideDisabledPanels() {
        assertEquals(BuilderOptionCategory.PILL, builderOptionCategory(R.string.inline_custom_pill_layout_417b4a21))
        assertEquals(BuilderOptionCategory.BRIEF, builderOptionCategory(R.string.inline_brief_tap_and_page_e1639034))
        for (group in listOf(R.string.inline_buttons_b1d42693, R.string.builder_view_pages, R.string.builder_view_input)) {
            assertEquals(BuilderOptionCategory.PANEL, builderOptionCategory(group))
        }
        assertFalse(hasPanelOptions(BuilderRules("item", mapOf("expanded" to "false", "exp_title" to "Stored"))))
        assertTrue(hasPanelOptions(BuilderRules("item", mapOf("expanded" to "true"))))
        assertFalse(hasPanelOptions(BuilderRules("brief", mapOf("page" to "false"))))
        assertTrue(hasPanelOptions(BuilderRules("brief", mapOf("page" to "false", "draws_content" to "true"))))
        assertTrue(hasPanelOptions(BuilderRules("attach", emptyMap())))
    }

    @Test fun onlyTheLastExplicitAfterSendChoiceStaysEnabled() {
        val state = BuilderState()
        state.setField("expanded", "true")
        state.setField("peek", "true")
        state.setField("expand", "true")
        assertFalse(state.values.booleanValue("peek"))
        assertTrue(state.values.booleanValue("expand"))
        assertNull(afterSendLineHint(state.values))

        state.setField("peek", "true")
        assertTrue(state.values.booleanValue("peek"))
        assertFalse(state.values.booleanValue("expand"))
    }

    @Test fun afterSendChoicePreservesVariablesAndExplainsRuntimePriority() {
        val state = BuilderState()
        state.setField("expanded", "true")
        state.setField("expand", "%open_view")
        state.setField("peek", "true")
        assertEquals("%open_view", state.values["expand"])
        assertEquals(R.string.after_send_variable_conflict, afterSendLineHint(state.values))
    }

    @Test fun guideReportsConfiguredContentThatAVisibilitySwitchHides() {
        assertEquals(R.string.warn_both_hidden, visibilityConflict("item", mapOf("compact_visible" to "false", "line_visible" to "false")))
        assertEquals(R.string.warn_expanded, visibilityConflict("item", mapOf("expanded" to "false", "exp_body" to "Hello")))
        assertEquals(R.string.warn_page, visibilityConflict("brief", mapOf("page" to "false", "exp_title" to "Hello")))
        assertNull(visibilityConflict("brief", mapOf("page" to "%show_page", "exp_title" to "Hello")))
        assertNull(visibilityConflict("brief", mapOf("page" to "false")))
    }

    @Test fun guidePointsToTheControlForAnExpiryActionWithoutATimer() {
        val fields = mapOf("on_expire" to "callback", "expire_s" to "0")
        assertEquals(listOf(R.string.warn_expire), groupConflicts(R.string.inline_updates_and_expiry_4c74f8c2, fields, BuilderRules("item", fields)))
        val dynamic = fields + ("expire_s" to "%duration")
        assertTrue(groupConflicts(R.string.inline_updates_and_expiry_4c74f8c2, dynamic, BuilderRules("item", dynamic)).isEmpty())
    }

    @Test fun unavailablePillTextTintsStayInSavedDataButNotInTheForm() {
        val rules = BuilderRules("item", mapOf("text" to "One", "text2" to "Two", "text_tone" to "alert", "text2_tone" to "none"))
        assertFalse(rules.visibleInForm("text_tone"))
        assertFalse(rules.visibleInForm("text2_tone"))
        assertEquals("alert", rules.payload()["text_tone"])
        assertEquals("none", rules.payload()["text2_tone"])
    }

    @Test fun displayRequestsDetectMissingItemsAndDisabledViewsBeforeSending() {
        val peek = IslandCommand.parse(context, mapOf("action" to "peek"))
        assertEquals(Delivery.MISSING, peek.displayRequestIssue(null))
        assertEquals(Delivery.NO_LINE, peek.displayRequestIssue(mapOf("line_visible" to "false")))
        assertNull(peek.displayRequestIssue(mapOf("text" to "Hello")))
        val expand = IslandCommand.parse(context, mapOf("action" to "expand"))
        assertEquals(Delivery.NO_VIEW, expand.displayRequestIssue(mapOf("expanded" to "false")))
        assertNull(expand.displayRequestIssue(mapOf("expanded" to "true")))
    }

    @Test fun allFieldsRespectTypeAndAvailability() {
        val fields = GROUPS.flatMap { it.fields }.map { it.key }.distinct()
        for ((mode, _) in MODES) {
            val rules = BuilderRules(mode, emptyMap())
            for (key in fields) {
                val supported = GROUPS.any { mode in it.kinds && it.fields.any { field -> field.key == key } }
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
        state.setField("text", "first")
        val first = state.rules()
        val payload = first.payload()
        state.setField("text", "second")
        assertSame(payload, first.payload())
        assertEquals("first", payload["text"])
        assertEquals("second", state.buildConfiguration()["text"])
    }

    @Test fun listVariablesAreDeferredWithoutFormatWarnings() {
        val state = BuilderState()
        state.setField("key", "status")
        state.setField("expanded", "true")
        state.setField("compact_cells", "%cells")
        state.setField("exp_pages", "%pages")
        val warnings = state.warnings(context, allowOpen = false)
        assertEquals(warnings.toString(), 1, warnings.size)
        assertTrue(state.errors(context).isEmpty())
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
        val builderState = BuilderState()
        builderState.values.putAll(mapOf("emoji" to "🙂", "icon_b64" to "image", "text" to "A", "text2" to "B"))
        assertEquals(setOf("icon_b64","text"), builderState.buildConfiguration().keys)
        builderState.setField("compact_cells", """[{"text":"custom"}]""")
        assertEquals(setOf("compact_cells","line_start","line_icon_b64"), builderState.buildConfiguration().keys)
        builderState.setField("line_visible", "false")
        assertEquals(setOf("compact_cells","line_visible"), builderState.buildConfiguration().keys)
        builderState.setField("compact_cells","")
        builderState.setField("emoji","")
        builderState.setField("icon_b64","")
        assertEquals("B", builderState.buildConfiguration()["text2"])
    }

    @Test fun surfaceGatesAndMergeClear() {
        val builderState = BuilderState()
        builderState.importJson(context, """{"key":"a","exp_title":"hi","input_action":"callback","on_page":"callback","expanded_timeout_s":0,"on_timeout":"remove"}""")
        assertEquals(setOf("key","exp_title","expanded_timeout_s"), builderState.buildConfiguration().keys)
        val old = builderState.buildConfiguration()
        builderState.setField("expanded","false")
        builderState.setField("merge","true")
        assertFalse(builderState.buildConfiguration().hasExpanded())
        val result = IslandEntries.upsert(listOf(old), "item","a",builderState.buildConfiguration(),0).single()
        assertFalse(result.hasExpanded())
        builderState.setField("expanded","true")
        assertEquals("hi", builderState.buildConfiguration()["exp_title"])
        builderState.setField("exp_input","note")
        assertTrue("input_action" in builderState.buildConfiguration())
    }

    @Test fun briefCardSurfaceFieldsAreAvailableOnlyWhenProviderDrawingIsEnabled() {
        val configuration = mapOf(
            "page" to "false",
            "shape" to "square",
            "draws_content" to "true",
            "card_tap" to "callback",
            "exp_title" to "Tasker title",
            "exp_body" to "Tasker body",
        )
        val rules = BuilderRules("brief", configuration)
        assertFalse(rules.surface)
        assertTrue(rules.cardSurface)
        assertTrue(rules.active("exp_title"))
        assertTrue(rules.active("exp_body"))
        assertTrue(rules.errors(context).isEmpty())
        assertTrue(rules.pluginEvents(context, allowOpen = false, extended = false).contains("card_tap"))

        val ordinaryCard = BuilderRules("brief", configuration - "draws_content")
        assertFalse(ordinaryCard.cardSurface)
        assertFalse(ordinaryCard.active("exp_title"))
        assertFalse("exp_title" in ordinaryCard.payload())
        assertTrue(BuilderRules("brief", configuration + ("shape" to "circle")).errors(context).isNotEmpty())
        assertTrue(BuilderRules("brief", configuration + ("card_tap" to "default")).errors(context).isNotEmpty())
    }

    @Test fun roundTripAndAtomicImport() {
        val builderState = BuilderState()
        builderState.importJson(context, """json:{"kind":"brief","merge":true,"title":"","page":false,"tap":"callback","exp_title":"hidden","expire_s":0,"token":"secret","data":{"emoji":"🪴"}}""")
        val json = builderState.json()
        assertEquals(false,json.get("page"))
        assertEquals(0,json.get("expire_s"))
        assertEquals("",json.get("title"))
        assertEquals("🪴", json.getJSONObject("data").getString("emoji"))
        assertFalse(json.has("token"))
        assertFalse(json.has("brief_tap"))
        assertFalse(json.has("exp_title"))
        val before = builderState.buildConfiguration()
        for (text in listOf("{", "{} trailing", """{"kind":"brief","unknown":true}""")) {
            assertTrue(runCatching { builderState.importJson(context, text) }.isFailure)
            assertEquals(before,builderState.buildConfiguration())
        }
        builderState.importJson(context, json.toString())
        assertEquals(before, builderState.buildConfiguration() + ("token" to "secret"))
    }

    @Test fun variablesConditionalAndRuntime() {
        val raw = mapOf("expanded" to "%flag", "exp_progress" to "%progress", "exp_body" to "%BATT% %TIME% %text %my_variable")
        val rules = BuilderRules("item",raw)
        assertEquals(raw, rules.payload())
        assertTrue(rules.errors(context).isEmpty())
        assertFalse(rules.errors(context, runtime = true).isEmpty())
        assertEquals(setOf("expanded"), BuilderRules("item", raw + ("expanded" to "false")).payload().keys)
        for (invalidProgress in listOf("-1", "101", "NaN", "1.5")) assertTrue(BuilderRules("item",mapOf("exp_progress" to invalidProgress)).errors(context).isNotEmpty())
    }

    @Test fun characterLimitsAcceptBoundaryAndDeferTaskerVariables() {
        val limits = listOf(
            Triple("item", "key", 40),
            Triple("item", "text", 32),
            Triple("item", "text2", 32),
            Triple("item", "line_start", 120),
            Triple("item", "line_end", 120),
            Triple("brief", "title", 32),
            Triple("brief", "subtitle", 120),
            Triple("brief", "trailing_text", 16),
            Triple("option", "title", 48),
            Triple("action", "key", 40),
        )
        limits.forEach { (mode, field, limit) ->
            val extra = if (mode == "action") mapOf("action" to "remove") else emptyMap()
            val value = "x".repeat(limit)
            assertTrue("$mode/$field at limit", BuilderRules(mode, extra + (field to value)).errors(context).none {
                it == context.getString(R.string.inline_check_field_1_s_7c59a4e9, field)
            })
            assertTrue("$mode/$field over limit", BuilderRules(mode, extra + (field to value + "x")).errors(context).contains(
                context.getString(R.string.inline_check_field_1_s_7c59a4e9, field)
            ))
        }
        assertTrue(BuilderRules("brief", mapOf("title" to "%TASKER_TITLE%")).errors(context).isEmpty())
    }

    @Test fun templatesSurviveRepeatedImports() {
        for (template in templateGroups.flatMap { it.templates }) {
            val name = context.getString(template.title)
            val builderState = BuilderState()
            val json = context.getString(template.json)
            assertTrue(name, json.trimStart().startsWith("{"))
            try {
                builderState.importJson(context, json)
            } catch (failure: Exception) {
                throw AssertionError("$name preset failed to parse: $json", failure)
            }
            assertTrue(name + builderState.rules().errors(context), builderState.rules().errors(context).isEmpty())
            val before = builderState.buildConfiguration()
            repeat(3) { builderState.importJson(context, builderState.json().toString()) }
            assertEquals(name,before,builderState.buildConfiguration())
        }
    }

    @Test fun pluginEventsIncludeLocalActionsAndDoNotInventIntentCallbacks() {
        val builderState = BuilderState()
        builderState.importJson(context, """{"kind":"brief","exp_buttons":[{"label":"Close","actions":"collapse"}]}""")
        assertTrue(builderState.rules().pluginEvents(context, false,false).any { it.startsWith("button") })
        assertFalse(builderState.events(context, false).any { it.startsWith("button") })
        builderState.setField("page","false")
        assertTrue(builderState.rules().pluginEvents(context, false,false).isEmpty())
    }

    @Test fun nestedUnknownFieldsRequireConsentAndBatchDoesNotLeakDisabledSettings() {
        val builderState = BuilderState()
        val text = """{"kind":"brief","exp_buttons":[{"label":"OK","future":"a"}]}"""
        assertTrue(runCatching { builderState.importJson(context, text) }.exceptionOrNull()!!.message!!.contains("exp_buttons[0].future"))
        builderState.importJson(context, """{"action":"batch","entries":[{"expanded":false,"exp_title":"old","text":"ok"}]}""")
        assertFalse(builderState.buildConfiguration().stringValue("entries").contains("old"))
        builderState.setField("entries","""[{"exp_progress":101}]""")
        assertFalse(builderState.errors(context).isEmpty())
    }

    @Test fun centralIntentValidationRejectsUnknownFieldsOversizedRowsAndDeepJson() {
        assertTrue(runCatching {
            IslandEntries.validateInput(context, mapOf("key" to "a", "unexpected" to "value"))
        }.isFailure)
        assertTrue("action" in IslandEntries.validateInput(context, mapOf("action" to "", "key" to "a")))

        val rows = (0..BuilderJson.ROWS_LIMIT).joinToString(",") { """{"label":"L$it","value":"V"}""" }
        assertTrue(runCatching {
            IslandEntries.validateInput(context, mapOf("key" to "rows", "exp_rows" to "[$rows]"))
        }.isFailure)

        val nested = """{"value":${"[".repeat(300)}0${"]".repeat(300)}}"""
        assertTrue(runCatching { parseConfiguration(context, nested) }.isFailure)
    }

    @Test fun documentReaderAcceptsTheExactLimitAndRejectsOverflow() {
        val text = "ą".repeat(BuilderJson.MAX_DOCUMENT_CHARS)
        assertEquals(text, text.reader().readDocument(context))
        assertThrows(IllegalArgumentException::class.java) { (text + "x").reader().readDocument(context) }
    }

    @Test fun editingChecksShorthandRowLimitsIncludingInsidePages() {
        val rows = (1..BuilderJson.ROWS_LIMIT).joinToString(";") { "L$it=V" }
        assertTrue(BuilderRules("item", mapOf("exp_rows" to "$rows;; ")).errors(context).isEmpty())
        val overflow = "$rows;extra=value"
        assertTrue(BuilderRules("item", mapOf("exp_rows" to overflow)).errors(context).isNotEmpty())
        val pages = """[{"exp_rows":"$overflow"}]"""
        assertTrue(BuilderRules("item", mapOf("exp_pages" to pages)).errors(context).isNotEmpty())
        assertTrue(BuilderRules("item", mapOf("exp_pages" to pages)).errors(context, runtime = true).isEmpty())
        assertEquals(BuilderJson.ROWS_LIMIT, pairs(overflow, "label", "value").size)
    }

    @Test fun unsupportedSavedActionStaysEditableWithoutLeakingItsToken() {
        val state = BuilderState()
        state.openExisting(context, mapOf("kind" to "brief", "title" to "Day", "future" to "v2", "token" to "auth"))
        assertTrue(state.unsupported.isNotEmpty())
        val source = requireNotNull(state.rejectedSource)
        assertFalse(source.contains("auth"))
        assertEquals("auth", state.values["token"])
        state.importJson(context, source, acceptUnknown = true)
        assertEquals("Day", state.buildConfiguration()["title"])
        assertNull(state.rejectedSource)
    }
}
