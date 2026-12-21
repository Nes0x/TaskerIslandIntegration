package pl.nes0x.taskerislandintegration.builder

import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants
import net.dinglisch.android.tasker.TaskerPlugin
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.configuration.SurfaceButton
import pl.nes0x.taskerislandintegration.configuration.expandedPages
import pl.nes0x.taskerislandintegration.configuration.hasExpanded
import pl.nes0x.taskerislandintegration.configuration.stringValue
import pl.nes0x.taskerislandintegration.configuration.validation.BuilderRules
import pl.nes0x.taskerislandintegration.configuration.validation.validateInput
import pl.nes0x.taskerislandintegration.configuration.withPageDetails
import pl.nes0x.taskerislandintegration.host.HostPayloadFactory
import pl.nes0x.taskerislandintegration.storage.BuilderLibrary
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.storage.restore
import pl.nes0x.taskerislandintegration.storage.snapshot
import pl.nes0x.taskerislandintegration.surface.decodeEmbeddedImage
import pl.nes0x.taskerislandintegration.tasker.PluginProtocol
import pl.nes0x.taskerislandintegration.tasker.TaskerBlock
import pl.nes0x.taskerislandintegration.tasker.TaskerFields

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BuilderIntegrationTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Test fun pickedMaterialIconUsesTheExistingHostAssetField() {
        val glyph = loadMaterialCatalog(context).single { "battery_full" in it.names }
        val icon = requireNotNull(encodeMaterialGlyph(context, glyph))
        val draft = BuilderRules("brief", mapOf("key" to "battery", "title" to "Battery", "icon_b64" to icon))
        assertTrue(draft.visibleInForm("emoji"))
        assertTrue(draft.errors(context).isEmpty())
        val assets = mutableMapOf<String, android.graphics.Bitmap>()
        val card = HostPayloadFactory.brief(draft.payload(), assets)
        assertEquals(64, assets.getValue(requireNotNull(card.iconId)).width)
    }

    @Test fun headerIconSurvivesTaskerAndASeparatePanelImage() {
        val glyph = loadMaterialCatalog(context).single { "battery_full" in it.names }
        val icon = requireNotNull(encodeMaterialGlyph(context, glyph))
        val draft = BuilderRules("item", mapOf(
            "key" to "battery",
            "text" to "Battery",
            "exp_icon_b64" to icon,
            "exp_image_b64" to "%panel_image",
            "exp_pages" to """[{"exp_emoji":"🎵"},{"exp_title":"Details"}]""",
        ))
        val bundle = Bundle()
        val payload = draft.payload()
        assertTrue(draft.visibleInForm("exp_emoji"))
        assertFalse(draft.visibleInForm("exp_icon_b64"))
        TaskerFields.write(bundle, payload)
        bundle.putString("ti_field_exp_image_b64", icon)
        val restored = validateInput(context, TaskerFields.read(bundle))
        assertEquals(64, decodeEmbeddedImage(restored.getValue("exp_icon_b64"), 64)?.width)
        assertEquals(icon, restored["exp_image_b64"])
        assertTrue(restored.hasExpanded())
        val (emojiPage, inheritedPage) = requireNotNull(restored.expandedPages())
        assertNull(restored.withPageDetails(emojiPage)["exp_icon_b64"])
        assertEquals("🎵", restored.withPageDetails(emojiPage)["exp_emoji"])
        assertEquals(icon, restored.withPageDetails(inheritedPage)["exp_icon_b64"])
    }

    @Test fun materialCatalogShowsEveryGlyphOnceAndSearchesAliasesAndPolishTerms() {
        val catalog = loadMaterialCatalog(context)
        assertEquals(2_149, catalog.size)
        assertEquals(2_200, catalog.sumOf { it.names.size })
        val plane = catalog.single { "airplanemode_active" in it.names }
        assertEquals(listOf(plane), findMaterialGlyphs(catalog, "airplanemode on"))
        assertTrue(findMaterialGlyphs(catalog, "żarówka").any { "lightbulb" in it.names })
        assertTrue(findMaterialGlyphs(catalog, "bateria full").any { "battery_full" in it.names })
        assertTrue(findMaterialGlyphs(catalog, "no_such_icon_xyz").isEmpty())
    }

    @Test fun projectsAreIndependentAndExcludeTokens() {
        val library = BuilderLibrary(context)
        val before = IslandStore.load(context,"brief")
        val identifier = library.save("Day", "brief", """{"kind":"brief","title":"A","token":"private"}""")
        val saved = BuilderLibrary(context).list().single { it.identifier == identifier }
        assertFalse(saved.json.contains("private"))
        val state = BuilderState()
        state.importJson(context, saved.json)
        val intent = PluginProtocol.createConfigurationIntent(context,TaskerBlock.IslandAction,state.buildConfiguration())
        state.setField("title","B")
        library.save("Night","brief",state.json().toString(),identifier)
        assertEquals("Night", library.list().single { it.identifier == identifier }.name)
        assertEquals("A", PluginProtocol.read(intent)!!.second["title"])
        assertEquals(before, IslandStore.load(context,"brief"))
        library.delete(identifier)
        assertTrue(library.list().none { it.identifier == identifier })
    }

    @Test fun nestedReplacementEscapesQuotesAndRejectsBadProgressBeforeWriting() {
        val state = BuilderState()
        state.importJson(context, """{"kind":"brief","key":"quote","exp_pages":[{"exp_title":"%text","exp_progress":"%progress"}]}""")
        val intent = PluginProtocol.createConfigurationIntent(context, TaskerBlock.IslandAction,state.buildConfiguration()).setAction(TaskerPluginConstants.ACTION_FIRE_SETTING)
        val bundle = intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE)!!
        val replacements = TaskerPlugin.Host.getSettingVariableReplaceKeys(bundle)
        assertFalse("ti_field_exp_pages" in replacements)
        val text = "a\"b\\c\n☀"
        val title = replacements.single { bundle.getString(it) == "%text" }
        val progress = replacements.single { bundle.getString(it) == "%progress" }
        bundle.putString(title,text)
        bundle.putString(progress,"bad")
        assertTrue(runCatching { PluginProtocol.execute(context,intent) }.isFailure)
        assertTrue(IslandStore.load(context,"brief").none { it["key"] == "quote" })
        bundle.putString(progress,"0")
        PluginProtocol.execute(context,intent)
        val saved = IslandStore.load(context,"brief").first { it["key"] == "quote" }
        assertEquals(text, JSONArray(saved["exp_pages"]).getJSONObject(0).getString("exp_title"))
    }

    @Test fun newTemplatesLoadInBothLanguagesAndTaskerCanResolveTheirVariables() {
        val expected = mapOf(
            R.string.template_live_battery_json to "battery_live",
            R.string.template_brief_battery_json to "brief_battery",
            R.string.template_room_climate_json to "room_climate",
            R.string.template_next_bus_json to "next_bus",
            R.string.template_laundry_json to "laundry_done",
        )
        val resolved = mapOf("%BATT" to "73", "%room_temp" to "21.4", "%bus_line" to "147", "%bus_minutes" to "6")
        for (locale in listOf("en", "pl")) {
            val localized = context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply {
                setLocale(java.util.Locale.forLanguageTag(locale))
            })
            for ((resource, key) in expected) {
                val state = BuilderState()
                state.importJson(localized, localized.getString(resource))
                assertEquals(key, state.buildConfiguration()["key"])
                assertTrue(state.errors(localized).joinToString(), state.errors(localized).isEmpty())
                val intent = PluginProtocol.createConfigurationIntent(localized, TaskerBlock.IslandAction, state.buildConfiguration())
                    .setAction(TaskerPluginConstants.ACTION_FIRE_SETTING)
                val bundle = requireNotNull(intent.getBundleExtra(TaskerPluginConstants.EXTRA_BUNDLE))
                TaskerPlugin.Host.getSettingVariableReplaceKeys(bundle).forEach { replacement ->
                    val original = requireNotNull(bundle.getString(replacement))
                    val value = resolved.entries.fold(original) { current, (variable, replacementValue) ->
                        current.replace(variable, replacementValue)
                    }
                    bundle.putString(replacement, value)
                }
                PluginProtocol.execute(localized, intent)
                val entry = IslandStore.load(context, state.mode).single { it["key"] == key }
                when (key) {
                    "battery_live" -> assertEquals("73%", entry["text"])
                    "brief_battery" -> { assertEquals("73%", entry["title"]); assertEquals("square", entry["shape"]) }
                    "room_climate" -> { assertEquals("21.4 °C", entry["title"]); assertEquals("square", entry["shape"]) }
                    "next_bus" -> { assertEquals("6 min", entry["trailing_text"]); assertEquals("wide", entry["shape"]) }
                    "laundry_done" -> assertEquals("remove", SurfaceButton.parse(entry.stringValue("exp_buttons")).single().actions)
                }
            }
        }
    }

    @Test fun corruptSnapshotCannotPartiallyReplaceAnExistingDraft() {
        val bundle = Bundle()
        val source = BuilderViewModel()
        source.state.reset("brief")
        source.state.setField("title", "incomplete")
        source.snapshot(context, bundle)
        val file = requireNotNull(source.recovery)
        val json = org.json.JSONObject(file.readText())
        file.writeText(json.put("rows", JSONArray("[[]]")).toString())

        val current = BuilderViewModel()
        current.state.setField("text", "keep")
        assertFalse(current.restore(context, bundle))
        assertEquals("item", current.state.mode)
        assertEquals(mapOf("text" to "keep"), current.state.draft())
        assertNull(current.recovery)
    }

    @Test fun processRestorationRetainsInactiveDraftWithoutBinderImages() {
        val viewModel = BuilderViewModel()
        viewModel.state.importJson(context, """{"expanded":false,"expire_s":0,"data":{"status":"ok"}}""")
        viewModel.state.setField("exp_image_b64","a".repeat(150000))
        viewModel.state.buttons.add(SurfaceButton("Hi", "ok"))
        viewModel.state.step = 1
        val bundle = Bundle()
        viewModel.snapshot(context,bundle)
        val restored = BuilderViewModel()
        assertTrue(restored.restore(context,bundle))
        assertEquals(1,restored.state.step)
        assertEquals(0,restored.state.json().get("expire_s"))
        assertEquals("ok",restored.state.json().getJSONObject("data").getString("status"))
        assertEquals(viewModel.state.draft(),restored.state.draft())
        assertFalse("exp_image_b64" in restored.state.buildConfiguration())
        assertTrue(bundle.toString().length < 1024)
    }

    @Test fun editorSharesRulesUntilTheDraftChangesAndKeepsListVariables() {
        val editor = BuilderState()
        editor.importJson(context, """{"exp_buttons":"%buttons","exp_rows":"%rows","merge":true,"text":""}""")
        val first = editor.rules()
        editor.step = 2
        editor.dialog = "feedback"
        assertSame(first, editor.rules())
        assertEquals("%buttons", first.payload()["exp_buttons"])
        assertEquals("%rows", first.payload()["exp_rows"])
        assertEquals("", first.payload()["text"])
        editor.buttons.add(SurfaceButton("Save", "id", "callback"))
        val changed = editor.rules()
        assertNotSame(first, changed)
        assertEquals("Save", changed.buttons.single().label)
        editor.buttons.clear()
        editor.setField("text", "Hello")
        assertEquals("Hello", editor.buildConfiguration()["text"])
        assertEquals("%buttons", editor.buildConfiguration()["exp_buttons"])
    }

    @Test fun invalidPreparedImportLeavesActiveEditorAndProjectUntouched() {
        val editor = BuilderState()
        editor.importJson(context, """{"kind":"brief","title":"Before"}""")
        editor.projectIdentifier = "saved"
        val draft = DraftImport.parse(context, """{"kind":"item","exp_progress":101}""")
        assertThrows(IllegalArgumentException::class.java) {
            draft.validate(context)
            editor.applyImport(draft)
        }
        assertEquals("Before", editor.values["title"])
        assertEquals("saved", editor.projectIdentifier)
        assertEquals("brief", editor.mode)
    }
}
