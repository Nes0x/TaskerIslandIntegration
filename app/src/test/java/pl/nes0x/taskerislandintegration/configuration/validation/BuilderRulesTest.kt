package pl.nes0x.islandkit.cards.configuration.validation

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.nes0x.islandkit.cards.configuration.ConfigurationJson
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.booleanValue
import pl.nes0x.islandkit.cards.configuration.configurationMessage
import pl.nes0x.islandkit.cards.configuration.fieldValueOrAlias
import pl.nes0x.islandkit.cards.configuration.hasExpanded
import pl.nes0x.islandkit.cards.configuration.pairs
import pl.nes0x.islandkit.cards.configuration.parseConfiguration
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.core.R as CoreR
import pl.nes0x.islandkit.cards.model.Pill
import pl.nes0x.islandkit.cards.ui.R as KitR
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.BuilderOptionCategory
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.taskerislandintegration.builder.UnknownDraftFields
import pl.nes0x.taskerislandintegration.builder.afterSendLineHint
import pl.nes0x.taskerislandintegration.builder.builderOptionCategory
import pl.nes0x.taskerislandintegration.builder.events
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderFeedback
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderHighlight
import pl.nes0x.taskerislandintegration.builder.feedback.BuilderOperationFeedback
import pl.nes0x.taskerislandintegration.builder.feedback.warnings
import pl.nes0x.taskerislandintegration.builder.groupConflicts
import pl.nes0x.taskerislandintegration.builder.hasPanelOptions
import pl.nes0x.taskerislandintegration.builder.listVariableExample
import pl.nes0x.taskerislandintegration.builder.pluginEvents
import pl.nes0x.taskerislandintegration.builder.readDocument
import pl.nes0x.taskerislandintegration.builder.templateGroups
import pl.nes0x.taskerislandintegration.builder.visibilityConflict
import pl.nes0x.taskerislandintegration.builder.visibleInForm
import pl.nes0x.taskerislandintegration.host.Delivery
import pl.nes0x.taskerislandintegration.host.EssentialsHost
import pl.nes0x.taskerislandintegration.host.HostPayloadFactory
import pl.nes0x.taskerislandintegration.host.Publisher
import pl.nes0x.taskerislandintegration.host.forExport
import pl.nes0x.taskerislandintegration.island.IslandCommand
import pl.nes0x.taskerislandintegration.island.IslandEntries
import pl.nes0x.taskerislandintegration.island.displayRequestIssue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BuilderRulesTest {
    private val context get() = RuntimeEnvironment.getApplication()
    @Test fun everyListVariableExamplePassesRuntimeValidation() {
        for (key in ConfigurationJson.lists) {
            val mode = if (key == "entries") "action" else "item"
            val raw = when (key) {
                "entries" -> mapOf("action" to "batch")
                "compact_cells" -> emptyMap()
                else -> mapOf("expanded" to "true")
            } + (key to listVariableExample(key))
            val rules = BuilderRules(mode, raw)
            assertTrue(key, key in rules.payload())
            assertEquals(key, emptyList<String>(), rules.errors(context, runtime = true))
        }
    }

    @Test fun guideDistinguishesAllowedLineFromAutomaticOrBlockedDisplay() {
        assertEquals(KitR.string.line_hint_enable_after_send, afterSendLineHint(mapOf("line_visible" to "true")))
        assertEquals(KitR.string.line_hint_disabled, afterSendLineHint(mapOf("line_visible" to "false", "peek" to "true")))
        assertEquals(KitR.string.warn_expand_priority, afterSendLineHint(mapOf("expanded" to "true", "expand" to "true", "peek" to "true")))
        assertEquals(KitR.string.builder_hint_tasker_value, afterSendLineHint(mapOf("line_visible" to "%enable_line", "peek" to "true")))
        assertEquals(KitR.string.line_hint_add_content, afterSendLineHint(mapOf("peek" to "true")))
        assertEquals(KitR.string.line_hint_host_controls, afterSendLineHint(mapOf("peek" to "true", "text" to "%status")))
    }

    @Test fun feedbackHighlightIgnoresTipsAndResolvedOrReorderedProblems() {
        val empty = BuilderFeedback(emptyList(), emptyList(), emptyList())
        val tips = empty.copy(tips = listOf("Tip", "Another tip"))
        org.junit.Assert.assertNull(tips.newHighlight(empty))
        val initial = tips.copy(problems = listOf("First", "Second"))
        val highlight = BuilderHighlight("First", attention = true)
        assertEquals(highlight, initial.newHighlight(tips))
        org.junit.Assert.assertNull(initial.copy(problems = initial.problems.reversed()).newHighlight(initial))
        org.junit.Assert.assertNull(tips.newHighlight(initial))
        assertFalse(tips.contains(highlight))
        assertTrue(initial.contains(highlight))
    }

    @Test fun feedbackButtonPulsesForNewEntriesEvenWhenTheCountStaysTheSame() {
        val original = BuilderFeedback(emptyList(), emptyList(), listOf("Tip", "Another"))
        val replacement = original.copy(tips = listOf("Tip", "New"))
        assertTrue(replacement.hasNewEntriesSince(original))
        assertFalse(original.copy(tips = original.tips.reversed()).hasNewEntriesSince(original))
        assertFalse(original.copy(tips = listOf("Tip")).hasNewEntriesSince(original))
    }

    @Test fun feedbackHighlightsNewOperationResultsButNotAnOlderReceiptAfterClearing() {
        val empty = BuilderFeedback(emptyList(), emptyList(), emptyList())
        val old = BuilderOperationFeedback(1, listOf("Copied"), attention = false)
        val urgent = BuilderOperationFeedback(2, listOf("Could not send", "Try a smaller image"), attention = true)
        val afterCopy = empty.copy(results = listOf(old))
        val afterFailure = empty.copy(results = listOf(urgent, old))
        assertEquals(BuilderHighlight("Could not send", true, 2), afterFailure.newHighlight(afterCopy))
        org.junit.Assert.assertNull(afterCopy.newHighlight(afterFailure))
        assertEquals(2, afterFailure.count)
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
        assertEquals(setOf("tone", "accent"), groups.single { it.title == CoreR.string.builder_shared_colors }.fields.map { it.key }.toSet())
        assertNull(builderOptionCategory(CoreR.string.builder_shared_colors))
        assertTrue(groups.single { it.title == CoreR.string.inline_pill_4b10a36b }.fields.any { it.key == "icon_tone" })
        assertTrue(groups.single { it.title == CoreR.string.inline_line_and_actions_after_sendi_9e9c5b1f }.fields.any { it.key == "line_tone" })
        assertEquals("accent", rules.payload().stringValue("tone"))
        assertEquals("none", rules.payload().stringValue("icon_tone"))
        assertEquals("alert", rules.payload().stringValue("line_tone"))
        assertEquals("#122334", rules.payload().stringValue("accent"))
    }

    @Test fun optionsGroupSettingsByWhatTheyChange() {
        fun section(mode: String, key: String) = modeSchema(mode).groups.single { group -> group.fields.any { it.key == key } }.title
        for (mode in listOf("item", "brief", "attach", "option")) {
            assertEquals(CoreR.string.builder_update_item, section(mode, "merge"))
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
        assertEquals("Legacy title", state.values.fieldValueOrAlias("brief", "title"))
        assertEquals("180", state.values.fieldValueOrAlias("brief", "page_height"))
        assertEquals("Legacy title", state.buildConfiguration()["text"])
        assertEquals("180", state.buildConfiguration()["exp_height"])

        state.setVisibleField("title", "New title")
        state.setVisibleField("page_height", "200")
        assertEquals("New title", state.buildConfiguration()["title"])
        assertEquals("200", state.buildConfiguration()["page_height"])
        assertFalse("text" in state.values)
        assertFalse("exp_height" in state.values)

        state.importJson(context, """{"kind":"option","text":"Legacy switch label"}""")
        assertEquals("Legacy switch label", state.values.fieldValueOrAlias("option", "title"))
        assertFalse(state.rules().visibleInForm("text"))
        state.setVisibleField("title", "New switch label")
        assertEquals("New switch label", state.buildConfiguration()["title"])
        assertFalse("text" in state.values)
    }

    @Test fun optionsNestUnderTheirComponentAndHideDisabledPanels() {
        assertEquals(BuilderOptionCategory.PILL, builderOptionCategory(CoreR.string.inline_custom_pill_layout_417b4a21))
        assertEquals(BuilderOptionCategory.BRIEF, builderOptionCategory(CoreR.string.inline_brief_tap_and_page_e1639034))
        for (group in listOf(CoreR.string.inline_buttons_b1d42693, CoreR.string.builder_view_pages, CoreR.string.builder_view_input)) {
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
        assertEquals(KitR.string.after_send_variable_conflict, afterSendLineHint(state.values))
    }

    @Test fun guideReportsConfiguredContentThatAVisibilitySwitchHides() {
        assertEquals(KitR.string.warn_both_hidden, visibilityConflict("item", mapOf("compact_visible" to "false", "line_visible" to "false")))
        assertEquals(KitR.string.warn_expanded, visibilityConflict("item", mapOf("expanded" to "false", "exp_body" to "Hello")))
        assertEquals(KitR.string.warn_page, visibilityConflict("brief", mapOf("page" to "false", "exp_title" to "Hello")))
        assertNull(visibilityConflict("brief", mapOf("page" to "%show_page", "exp_title" to "Hello")))
        assertNull(visibilityConflict("brief", mapOf("page" to "false")))
    }

    @Test fun guidePointsToTheControlForAnExpiryActionWithoutATimer() {
        val fields = mapOf("on_expire" to "callback", "expire_s" to "0")
        assertEquals(listOf(KitR.string.warn_expire), groupConflicts(CoreR.string.inline_updates_and_expiry_4c74f8c2, fields, BuilderRules("item", fields)))
        val dynamic = fields + ("expire_s" to "%duration")
        assertTrue(groupConflicts(CoreR.string.inline_updates_and_expiry_4c74f8c2, dynamic, BuilderRules("item", dynamic)).isEmpty())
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

    @Test fun flagsUseTheSameAliasesInValidationPreviewAndPublication() {
        for (off in listOf("0", "no", "NIE", " false ")) {
            val rules = BuilderRules("item", mapOf(
                "compact_visible" to off, "line_visible" to off, "expanded" to off,
                "peek" to "yes", "exp_title" to "Hidden", "text" to "Hidden",
            ))
            assertTrue(rules.errors(context).isEmpty())
            assertFalse(rules.active("peek"))
            assertFalse(rules.surface)
            val item = HostPayloadFactory.item(rules.payload(), mutableMapOf())
            assertFalse(item.compactVisible)
            assertNull(item.line)
            assertNull(item.expanded)
            assertFalse(HostPayloadFactory.attachment(mapOf("moving_lights" to off)).movingLights)
            assertFalse(BuilderRules("brief", mapOf("page" to off)).surface)
        }
        for (on in listOf("1", "yes", "TAK", " true ")) {
            assertTrue(BuilderRules("item", mapOf("expanded" to on)).surface)
        }
        assertTrue(BuilderRules("item", mapOf("expanded" to "maybe")).errors(context).isNotEmpty())
    }

    @Test fun batchUsesTheSameKindAndLegacyFieldsAsSingleImports() {
        val state = BuilderState()
        state.importJson(context, """{"action":"batch","entries":[{"kind":" BRIEF ","tap":"callback","title":"Test"},{"kind":"","text":"Pill"}]}""")
        val entries = state.json().getJSONArray("entries")
        assertEquals("brief", entries.getJSONObject(0).getString("kind"))
        assertEquals("callback", entries.getJSONObject(0).getString("brief_tap"))
        assertEquals("Test", entries.getJSONObject(0).getString("title"))
        assertEquals("Pill", entries.getJSONObject(1).getString("text"))
        assertTrue(state.errors(context).isEmpty())
        for (invalid in listOf("""{"kind":"future"}""", """{"peek":true}""", """{"action":"remove"}""", """{"kind":"brief","unknown":1}""")) {
            state.setField("entries", "[{},$invalid]")
            assertTrue(invalid, state.errors(context).isNotEmpty())
        }
    }

    @Test fun pageShutdownExportsNewContentOnlyForExplicitCustomDrawing() {
        val raw = mapOf("merge" to "true", "page" to "false", "exp_body" to "New", "exp_input" to "Hidden")
        assertFalse("exp_body" in BuilderRules("brief", raw).payload())
        val rules = BuilderRules("brief", raw + ("draws_content" to "true"))
        assertEquals("New", rules.payload()["exp_body"])
        assertFalse("exp_input" in rules.payload())
        assertFalse("exp_body" in BuilderRules("brief", raw + ("draws_content" to "false")).payload())
    }

    @Test fun numericLimitsMatchTheHostAndRespectInactiveFields() {
        fun check(mode: String, key: String, min: Int, max: Int, other: IslandConfiguration = emptyMap()) {
            fun errors(value: String) = BuilderRules(mode, other + (key to value)).errors(context, runtime = true)
            for (value in listOf(min, max)) assertTrue("$mode/$key = $value", errors("$value").isEmpty())
            for (value in listOf("${min - 1}", "${max + 1}", "NaN", "Infinity", "%pending")) {
                assertTrue("$mode/$key = $value", errors(value).isNotEmpty())
            }
        }
        check("brief", "page_height", 80, 640)
        check("item", "exp_height", 80, 640)
        check("attach", "exp_height", 40, 240)
        check("attach", "beat_ms", 250, 2000)
        check("item", "expanded_timeout_s", 0, 86400, mapOf("expanded" to "true"))
        check("item", "peek_ms", 1000, 8000, mapOf("peek" to "true"))
        check("action", "peek_ms", 1000, 8000, mapOf("action" to "peek"))
        assertTrue(BuilderRules("action", mapOf("action" to "peek", "peek_ms" to "0")).errors(context).isEmpty())
        val hidden = mapOf("expand" to "true", "peek" to "true", "text" to "Hi")
        assertEquals(KitR.string.line_hint_host_controls, afterSendLineHint(hidden))
        assertTrue(BuilderRules("item", hidden + mapOf("expanded" to "true", "peek_ms" to "10")).errors(context).isEmpty())
    }

    @Test fun hiddenForkSettingsCannotBlockExportOrChangeTheDraft() {
        val state = BuilderState()
        state.importJson(context, """{"expanded":true,"expanded_timeout_s":99999,"on_timeout":"callback"}""")
        val draft = state.rules()
        val rules = draft.forExport()
        assertFalse("expanded_timeout_s" in rules.payload())
        assertTrue(rules.errors(context).isEmpty())
        assertFalse("timeout" in state.events(context, false, rules))
        assertEquals("99999", state.values["expanded_timeout_s"])
    }

    @Test fun rawJsonExportFiltersEntryFieldsButPreservesOpaqueDataAndArrayEncoding() {
        val source = org.json.JSONObject()
            .put("entries", """[{"on_timeout":"remove","token":"test","data":{"on_timeout":"keep"}}]""")
            .put("on_dismiss", "remove")
        val exported = org.json.JSONObject(
            pl.nes0x.islandkit.cards.configuration.ConfigurationJson.publicDocument(
                source, pl.nes0x.taskerislandintegration.host.extendedFields,
            ),
        )
        assertFalse(exported.has("on_dismiss"))
        assertTrue(exported.get("entries") is String)
        val item = org.json.JSONArray(exported.getString("entries")).getJSONObject(0)
        assertFalse(item.has("token"))
        assertFalse(item.has("on_timeout"))
        assertEquals("keep", item.getJSONObject("data").getString("on_timeout"))
    }

    @Test fun batchExportRemovesOnlyRetiredFieldsAndLeavesDraftIntact() {
        val raw = """[{"key":"timer","expanded":true,"expanded_timeout_s":5,"on_timeout":"callback","dismissible":true}]"""
        val draft = BuilderRules("action", mapOf("action" to "batch", "entries" to raw))
        val exported = org.json.JSONArray(draft.forExport().payload().getValue("entries")).getJSONObject(0)
        assertFalse(exported.has("expanded_timeout_s"))
        assertFalse(exported.has("on_timeout"))
        assertTrue(exported.getBoolean("dismissible"))
        assertTrue(draft.payload().getValue("entries").contains("on_timeout"))
    }

    @Test fun dependentControlsFollowContentAndKeepUnknownTaskerLists() {
        val page = """[{"exp_title":"Page"}]"""
        val progress = """[{"exp_progress":0}]"""
        fun visible(pages: String) = BuilderRules("brief", mapOf("exp_pages" to pages)).active("exp_progress_label")
        assertFalse(visible(page))
        assertTrue(visible(progress))
        assertTrue(visible(" %pages "))
        val empty = BuilderRules("brief", mapOf("exp_buttons" to "[]"))
        assertFalse(empty.active("exp_button_columns"))
        assertFalse(empty.pluginEvents(context, false, false).any { it.startsWith("button") })
        val state = BuilderState()
        state.importJson(context, """{"kind":"brief","exp_buttons":" %buttons ","exp_rows":" %rows "}""")
        assertTrue(state.buttons.isEmpty())
        assertTrue(state.rows.isEmpty())
        assertTrue(state.rules().active("exp_button_columns"))
        assertTrue(state.errors(context).isEmpty())
        assertTrue(state.rules().errors(context, runtime = true).isNotEmpty())
        assertFalse(BuilderRules("attach", mapOf("merge" to "true", "beat_ms" to "")).active("beat_offset_ms"))
    }

    @Test fun buttonsAndGesturesCheckEachActionWithoutBreakingLegacyAliases() {
        fun rules(actions: String) = BuilderRules("brief", mapOf(
            "exp_buttons" to """[{"label":"A","id":"a"},{"label":"B","actions":"$actions"}]""",
        ))
        assertTrue(rules("tasker+expand:MyKey+open+none").errors(context, runtime = true).isEmpty())
        val issue = context.getString(CoreR.string.invalid_button_action, 2)
        assertEquals(listOf(issue), rules("callback+typo").errors(context))
        assertEquals(listOf(issue), rules("expand:").errors(context))
        assertTrue(rules("%action").errors(context).isEmpty())
        assertEquals(listOf(issue), rules("%action").errors(context, runtime = true))
        assertTrue(BuilderRules("item", mapOf("tap" to "%action+typo")).errors(context).isNotEmpty())
        assertTrue(BuilderRules("item", mapOf("tap" to "%action")).errors(context, runtime = true).isNotEmpty())
        assertTrue(BuilderRules("action", mapOf("action" to "dismiss", "kind" to "ATTACH")).errors(context).isNotEmpty())
    }

    @Test fun sdkTruncationIsExplainedWithoutRejectingExistingValues() {
        fun check(mode: String, key: String, limit: Int, warning: Int, value: (String) -> String = { it }) {
            val state = BuilderState()
            state.reset(mode)
            val message = context.getString(warning)
            state.setField(key, value("X".repeat(limit)))
            assertFalse(message in state.warnings(context, false))
            state.setField(key, value("X".repeat(limit + 1)))
            assertTrue(message in state.warnings(context, false))
            assertTrue(state.rules().errors(context, runtime = true).isEmpty())
        }
        check("attach", "match_title", 120, R.string.warn_track_title_limit)
        check("item", "compact_cells", 32, R.string.warn_cell_text_limit) { """[{"text":"$it"}]""" }
        check("option", "text", 48, R.string.warn_switch_title_limit)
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
            val label = context.getString(BuilderRules(mode, extra).fields.getValue(field).label)
            assertTrue("$mode/$field at limit", BuilderRules(mode, extra + (field to value)).errors(context).none {
                it == context.getString(CoreR.string.inline_check_field_1_s_7c59a4e9, label)
            })
            assertTrue("$mode/$field over limit", BuilderRules(mode, extra + (field to value + "x")).errors(context).contains(
                context.getString(CoreR.string.inline_check_field_1_s_7c59a4e9, label)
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
        val failure = requireNotNull(runCatching { builderState.importJson(context, text) }.exceptionOrNull())
        assertTrue(failure is UnknownDraftFields)
        assertTrue("exp_buttons[0].future" in failure.configurationMessage(context, R.string.review_json))
        builderState.importJson(context, """{"action":"batch","entries":[{"expanded":false,"exp_title":"old","text":"ok"}]}""")
        assertFalse(builderState.buildConfiguration().stringValue("entries").contains("old"))
        builderState.setField("entries","""[{"exp_progress":101}]""")
        assertFalse(builderState.errors(context).isEmpty())
    }

    @Test fun centralIntentValidationRejectsUnknownFieldsOversizedRowsAndDeepJson() {
        assertTrue(runCatching {
            validateInput(context, mapOf("key" to "a", "unexpected" to "value"))
        }.isFailure)
        assertTrue("action" in validateInput(context, mapOf("action" to "", "key" to "a")))

        val rows = (0..ConfigurationJson.ROWS_LIMIT).joinToString(",") { """{"label":"L$it","value":"V"}""" }
        assertTrue(runCatching {
            validateInput(context, mapOf("key" to "rows", "exp_rows" to "[$rows]"))
        }.isFailure)

        val nested = """{"value":${"[".repeat(300)}0${"]".repeat(300)}}"""
        assertTrue(runCatching { parseConfiguration(context, nested) }.isFailure)
    }

    @Test fun documentReaderAcceptsTheExactLimitAndRejectsOverflow() {
        val text = "ą".repeat(ConfigurationJson.MAX_DOCUMENT_CHARS)
        assertEquals(text, text.reader().readDocument(context))
        assertThrows(IllegalArgumentException::class.java) { (text + "x").reader().readDocument(context) }
    }

    @Test fun editingChecksShorthandRowLimitsIncludingInsidePages() {
        val rows = (1..ConfigurationJson.ROWS_LIMIT).joinToString(";") { "L$it=V" }
        assertTrue(BuilderRules("item", mapOf("exp_rows" to "$rows;; ")).errors(context).isEmpty())
        val overflow = "$rows;extra=value"
        assertTrue(BuilderRules("item", mapOf("exp_rows" to overflow)).errors(context).isNotEmpty())
        val pages = """[{"exp_rows":"$overflow"}]"""
        assertTrue(BuilderRules("item", mapOf("exp_pages" to pages)).errors(context).isNotEmpty())
        assertTrue(BuilderRules("item", mapOf("exp_pages" to pages)).errors(context, runtime = true).isEmpty())
        assertEquals(ConfigurationJson.ROWS_LIMIT, pairs(overflow, "label", "value").size)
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
