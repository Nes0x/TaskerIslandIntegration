package pl.nes0x.taskerislandintegration

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class TaskerProfilesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun batteryExportIncludesTheBatteryEventAndUsesTheCurrentSendContract() {
        val document = TaskerProfile.BATTERY.document(context)
        assertFalse(document.contains(IslandStore.token(context)))
        assertTrue(TaskerProfile.BATTERY.file.endsWith(".prf.xml"))
        val root = document.root()
        val profile = root.element("Profile")
        assertEquals("203", profile.element("Event").text("code"))
        val task = root.element("Task")
        assertEquals(task.text("id"), profile.text("mid0"))
        val payload = task.payload()
        assertEquals("tasker_starter_battery", payload.getString("key"))
        assertEquals("%BATT%", payload.getString("text"))
    }

    @Test fun chargingUsesTheSameKeyForTheEnterAndExitTasks() {
        val root = TaskerProfile.CHARGING.document(context).root()
        val profile = root.element("Profile")
        val state = profile.element("State")
        assertEquals("10", state.text("code"))
        assertEquals("0", state.element("Int").getAttribute("val"))
        val show = root.element("Task")
        val remove = root.element("Task", 1)
        assertEquals(show.text("id"), profile.text("mid0"))
        assertEquals(remove.text("id"), profile.text("mid1"))
        assertEquals(show.payload().getString("key"), remove.payload().getString("key"))
        assertEquals("remove", remove.payload().getString("action"))
    }

    private fun String.root(): Element = byteInputStream().use {
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it).documentElement.also { root ->
            assertEquals("TaskerData", root.tagName)
        }
    }

    private fun Element.element(tag: String, index: Int = 0): Element =
        getElementsByTagName(tag).item(index) as Element

    private fun Element.text(tag: String): String = element(tag).textContent

    private fun Element.payload(): JSONObject {
        val action = element("Action")
        fun arg(sr: String, tag: String = "Str"): Element {
            val nodes = action.getElementsByTagName(tag)
            return (0 until nodes.length).map { nodes.item(it) as Element }
                .single { it.getAttribute("sr") == sr }
        }
        assertEquals("877", action.text("code"))
        assertEquals(SEND_ACTION, arg("arg0").textContent)
        assertEquals("token:$PROFILE_TOKEN_VARIABLE", arg("arg5").textContent)
        assertEquals(context.packageName, arg("arg7").textContent)
        assertEquals("pl.nes0x.taskerislandintergration.SendReceiver", arg("arg8").textContent)
        assertEquals("0", arg("arg9", "Int").getAttribute("val"))
        return JSONObject(arg("arg4").textContent.removePrefix("json:"))
    }
}
