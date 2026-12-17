package pl.nes0x.taskerislandintegration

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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BuilderIntegrationTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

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
}
