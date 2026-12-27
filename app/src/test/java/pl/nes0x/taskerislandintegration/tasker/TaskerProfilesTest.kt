package pl.nes0x.taskerislandintegration.tasker

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.w3c.dom.Element
import pl.nes0x.taskerislandintegration.builder.templateGroups
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.parseConfiguration
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.storage.Project

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class TaskerProfilesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun batteryExportIncludesTheBatteryEventAndUsesTheNativeIslandAction() {
        val document = TaskerProfile.BATTERY.document(context)
        assertFalse(document.contains(IslandStore.token(context)))
        assertTrue(TaskerProfile.BATTERY.file.endsWith(".prf.xml"))
        val root = document.root()
        val profile = root.element("Profile")
        assertEquals("203", profile.element("Event").text("code"))
        val task = root.element("Task")
        assertEquals(task.text("id"), profile.text("mid0"))
        val payload = task.payload()
        assertEquals("tasker_starter_battery", payload.stringValue("key"))
        assertEquals("%BATT%", payload.stringValue("text"))
    }

    @Test
    @Config(qualifiers = "pl")
    fun polishTaskNamesKeepTheOriginalCommandAndKey() {
        val root = TaskerProfile.CHARGING.document(context).root()
        val show = root.element("Task")
        val remove = root.element("Task", 1)
        assertTrue(show.text("nme").endsWith(" - Pokaż"))
        assertTrue(remove.text("nme").endsWith(" - Usuń"))
        assertEquals("tasker_starter_charging", show.payload().stringValue("key"))
        assertEquals("remove", remove.payload().stringValue("action"))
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
        assertEquals(show.payload().stringValue("key"), remove.payload().stringValue("key"))
        assertEquals("remove", remove.payload().stringValue("action"))
    }

    private fun String.root(): Element = byteInputStream().use {
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it).documentElement.also { root ->
            assertEquals("TaskerData", root.tagName)
        }
    }

    private fun Element.element(tag: String, index: Int = 0): Element =
        getElementsByTagName(tag).item(index) as Element

    private fun Element.text(tag: String): String = element(tag).textContent

    @Test fun bothProfilesReuseTheMatchingGalleryTemplate() {
        for (profile in TaskerProfile.entries) {
            assertTrue(templateGroups.flatMap { it.templates }.any {
                it.json == profile.templateJson && it.title == profile.templateTitle && it.icon == profile.icon
            })
            val expected = parseConfiguration(context, context.getString(profile.templateJson)) - "key" - "kind"
            val actual = profile.document(context).root().element("Task").payload() - "key" - "kind"
            assertEquals(expected, actual)
            assertFalse(profile.document(context, credential = IslandStore.token(context)).contains("<Project"))
        }
    }

    @Test fun privateProfileAuthorizesBothNativeActionsOnThisDevice() {
        val token = IslandStore.token(context)
        val root = TaskerProfile.CHARGING.document(context, credential = token).root()
        for (index in 0..1) {
            val configuration = root.element("Task", index).payload(expectedCredential = token)
            assertTrue(IslandStore.isAuthorized(context, configuration["token"]))
        }
    }

    @Test fun privateDestinationExcludesRemoteProviders() {
        assertTrue(isLocalTaskerProfileDestination(Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload")))
        assertTrue(isLocalTaskerProfileDestination(Uri.parse("content://com.android.providers.downloads.documents/document/123")))
        assertFalse(isLocalTaskerProfileDestination(Uri.parse("content://example.cloud.documents/document/123")))
        assertFalse(isLocalTaskerProfileDestination(Uri.parse("file://com.android.providers.downloads.documents/123")))
        val intent = CreateLocalTaskerProfile().createIntent(context, "example-private.prf.xml")
        assertTrue(intent.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY, false))
    }

    @Test fun actionCodeAgreesWithAnExportedNativePluginAction() {
        assertEquals(
            1256900802,
            taskerPluginActionCode("com.termux.tasker", "com.termux.tasker.EditConfigurationActivity"),
        )
    }

    private fun Element.payload(expectedCredential: String? = null): IslandConfiguration {
        val action = element("Action")
        fun arg(sr: String, tag: String = "Str"): Element {
            val nodes = action.getElementsByTagName(tag)
            return (0 until nodes.length).map { nodes.item(it) as Element }
                .single { it.getAttribute("sr") == sr }
        }
        assertEquals("370415012", action.text("code"))
        assertEquals(context.packageName, arg("arg1").textContent)
        assertEquals("pl.nes0x.taskerislandintergration.EditIslandAction", arg("arg2").textContent)
        assertEquals("5", arg("arg3", "Int").getAttribute("val"))

        val values = action.element("Vals")
        val children = values.childNodes
        val bundle = Bundle()
        for (index in 0 until children.length) {
            val entry = children.item(index) as? Element ?: continue
            val key = entry.tagName
            if (key.endsWith("-type")) continue
            when (values.text("$key-type")) {
                "java.lang.String" -> bundle.putString(key, entry.textContent)
                "java.lang.Integer" -> bundle.putInt(key, entry.textContent.toInt())
                "java.lang.Boolean" -> bundle.putBoolean(key, entry.textContent.toBooleanStrict())
                else -> fail("Unsupported type in Tasker profile: $key")
            }
        }
        assertTrue(bundle.getBoolean("net.dinglisch.android.tasker.subbundled"))
        assertEquals(expectedCredential, bundle.getString("ti_field_token"))
        val intent = Intent().putExtra(TaskerPluginConstants.EXTRA_BUNDLE, bundle)
        val (block, configuration) = requireNotNull(PluginProtocol.read(intent))
        assertEquals(TaskerBlock.IslandAction, block)
        if (configuration.stringValue("text").contains("%BATT")) {
            assertTrue(bundle.getString("net.dinglisch.android.tasker.extras.VARIABLE_REPLACE_KEYS")
                .orEmpty().split(' ').contains("ti_field_text"))
        }
        val authorized = PluginProtocol.createConfigurationIntent(context, block, configuration)
        val saved = requireNotNull(PluginProtocol.read(authorized)).second
        assertEquals(IslandStore.token(context), saved["token"])
        assertEquals(configuration - "token", saved - "token")
        return configuration
    }
}
