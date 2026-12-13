package pl.nes0x.taskerislandintergration

import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants as Api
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
        val before = Store.load(context,"brief")
        val id = library.save("Day", "brief", """{"kind":"brief","title":"A","token":"private"}""")
        val saved = BuilderLibrary(context).list().single { it.id == id }
        assertFalse(saved.json.contains("private"))
        val state = BuilderState()
        state.importJson(saved.json, "brief")
        val intent = PluginProtocol.configuration(context,Block.Brief,state.spec())
        state.set("title","B")
        library.save("Night","brief",state.json().toString(),id)
        assertEquals("Night", library.list().single { it.id == id }.name)
        assertEquals("A", PluginProtocol.read(intent)!!.second["title"])
        assertEquals(before, Store.load(context,"brief"))
        library.delete(id)
        assertTrue(library.list().none { it.id == id })
    }

    @Test fun nestedReplacementEscapesQuotesAndRejectsBadProgressBeforeWriting() {
        val state = BuilderState()
        state.importJson("""{"kind":"brief","key":"quote","exp_pages":[{"exp_title":"%text","exp_progress":"%progress"}]}""")
        val intent = PluginProtocol.configuration(context, Block.Brief,state.spec()).setAction(Api.ACTION_FIRE_SETTING)
        val bundle = intent.getBundleExtra(Api.EXTRA_BUNDLE)!!
        val replacements = TaskerPlugin.Host.getSettingVariableReplaceKeys(bundle)
        assertFalse("ti_field_exp_pages" in replacements)
        val text = "a\"b\\c\n☀"
        val title = replacements.single { bundle.getString(it) == "%text" }
        val progress = replacements.single { bundle.getString(it) == "%progress" }
        bundle.putString(title,text)
        bundle.putString(progress,"bad")
        assertTrue(runCatching { PluginProtocol.execute(context,intent) }.isFailure)
        assertTrue(Store.load(context,"brief").none { it["key"] == "quote" })
        bundle.putString(progress,"0")
        PluginProtocol.execute(context,intent)
        val saved = Store.load(context,"brief").first { it["key"] == "quote" }
        assertEquals(text, JSONArray(saved["exp_pages"]).getJSONObject(0).getString("exp_title"))
    }

    @Test fun processRestorationRetainsInactiveDraftWithoutBinderImages() {
        val vm = BuilderViewModel()
        vm.state.importJson("""{"expanded":false,"expire_s":0,"data":{"status":"ok"}}""")
        vm.state.set("exp_image_b64","a".repeat(150000))
        vm.state.buttons.add(SurfaceButton("Hi", "ok"))
        vm.state.step = 1
        val bundle = Bundle()
        vm.snapshot(context,bundle)
        val restored = BuilderViewModel()
        assertTrue(restored.restore(context,bundle))
        assertEquals(1,restored.state.step)
        assertEquals(0,restored.state.json().get("expire_s"))
        assertEquals("ok",restored.state.json().getJSONObject("data").getString("status"))
        assertEquals(vm.state.draft(),restored.state.draft())
        assertFalse("exp_image_b64" in restored.state.spec())
        assertTrue(bundle.toString().length < 1024)
    }
}
