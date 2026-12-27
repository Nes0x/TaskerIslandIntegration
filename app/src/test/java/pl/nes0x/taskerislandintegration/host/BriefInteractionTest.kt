package pl.nes0x.taskerislandintegration.host

import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.content.pm.SigningInfo
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Looper
import android.util.Base64
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants
import com.sameerasw.island.sdk.HostGrantStore
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.HostRequestType
import com.sameerasw.island.sdk.IIslandHost
import com.sameerasw.island.sdk.IIslandProvider
import com.sameerasw.island.sdk.IslandCodec
import com.sameerasw.island.sdk.IslandHostHandle
import com.sameerasw.island.sdk.IslandPayload
import com.sameerasw.island.sdk.IslandSchema
import java.io.ByteArrayOutputStream
import java.time.Duration
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.islandkit.cards.configuration.IslandConfiguration
import pl.nes0x.islandkit.cards.configuration.SurfaceButton
import pl.nes0x.islandkit.cards.configuration.briefTap
import pl.nes0x.islandkit.cards.configuration.integerOrNull
import pl.nes0x.islandkit.cards.configuration.stringValue
import pl.nes0x.islandkit.cards.configuration.surfaceField
import pl.nes0x.taskerislandintegration.host.Delivery
import pl.nes0x.taskerislandintegration.island.IslandBridge
import pl.nes0x.taskerislandintegration.island.IslandCommand
import pl.nes0x.taskerislandintegration.storage.IslandStore
import pl.nes0x.taskerislandintegration.tasker.PluginProtocol
import pl.nes0x.taskerislandintegration.tasker.SEND_ACTION
import pl.nes0x.taskerislandintegration.tasker.TaskerBlock
import pl.nes0x.taskerislandintegration.tasker.TaskerEvents
import pl.nes0x.taskerislandintegration.design.AppTheme
import pl.nes0x.taskerislandintergration.HostLaunchActivity
import pl.nes0x.taskerislandintergration.MainActivity
import pl.nes0x.taskerislandintergration.SendReceiver
import pl.nes0x.taskerislandintergration.TaskerIslandIntegrationService

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BriefInteractionTest {
    @Test fun overdueActionRunsOnceBeforeSameKeyReplacementCanBeRemoved() {
        val due = mapOf("key" to "desk", "_exp" to "1", "on_expire" to "callback+remove", "data" to "old")
        IslandStore.save(application, "item", listOf(due))
        send("""{"key":"desk","text":"new","merge":true}""")
        IslandBridge.refreshExpiry(application)
        IslandBridge.refreshExpiry(application)
        assertEquals("new", IslandStore.load(application, "item").single()["text"])
        val expired = callbacks().filter { it.getStringExtra("gesture") == "expire" }
        assertEquals("old", expired.single().getStringExtra("data"))
    }

    @Test fun switchEchoDoesNotRepeatAnEventOrPublication() {
        send("""{"kind":"option","key":"lamp","title":"Lamp","checked":false}""")
        val initial = publications
        IslandBridge.optionChanged(application, "lamp", true)
        IslandBridge.optionChanged(application, "lamp", true)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(initial + 1, publications)
        assertEquals("true", IslandStore.load(application, "option").single()["checked"])
        assertEquals(1, callbacks().count { it.getStringExtra("gesture") == "option" })
    }

    @Test fun aDuplicateActionInCustomJsonCannotTurnAnUpdateIntoClear() {
        send("""{"key":"a","text":"saved"}""")
        val initial = publications
        send("""{"action":"republish","action":"clear"}""")
        assertEquals(initial, publications)
        assertEquals("saved", IslandStore.load(application, "item").single()["text"])
    }

    private val application get() = RuntimeEnvironment.getApplication()
    private val surfaceKey = "brief.desk"
    private val requests = mutableListOf<Pair<String, String>>()
    private var published: IslandPayload? = null
    private var publications = 0
    private var publishError: android.os.RemoteException? = null
    private var requestFailure: android.os.RemoteException? = null
    private var snapshot: Bitmap? = null
    private val host = object : IIslandHost.Stub() {
        override fun publish(schema: Int, json: String, assets: Bundle) {
            publishError?.let { throw it }
            publications++
            published = IslandCodec.decode(schema, json, assets)?.payload
        }

        override fun snapshot(itemKey: String, bitmap: Bitmap) {
            snapshot = bitmap
        }

        override fun request(itemKey: String, type: String, args: Bundle) {
            requestFailure?.let { throw it }
            requests += itemKey to type
        }
    }

    @Before
    fun connect() {
        IslandStore.rotateToken(application)
        IslandStore.setAllowUnauthenticatedAccess(application, false)
        val handle = IslandHostHandle::class.java.getConstructor(IIslandHost::class.java).newInstance(host)
        IslandBridge.attach(application, handle, HostInfo(ESSENTIALS, supportsAttachments = true),
            identify = { _, _ -> EssentialsHost(Publisher.ORIGINAL, "22.1-beta.3", 76) })
        shadowOf(Looper.getMainLooper()).idle()
        IslandBridge.handle(application, mapOf("action" to "clear"))
    }

    @After
    fun disconnect() {
        IslandBridge.detach()
        shadowOf(Looper.getMainLooper()).idle()
        IslandStore.setAllowOpen(application, false)
        IslandStore.setAllowUnauthenticatedAccess(application, false)
    }

    @Test
    fun briefClickPublishesTapAndRequestsHostClosingPath() {
        send("""{"kind":"brief","key":"desk","title":"Biurko","brief_tap":"callback+collapse","data":"toggle-light"}""")
        val (kind, configuration) = requireNotNull(IslandBridge.surfaceConfiguration(surfaceKey))
        assertEquals("brief", kind)
        assertEquals("Biurko", published?.briefCards?.single()?.title)
        assertNotNull(published?.briefCards?.single()?.pageHeightDp)
        IslandBridge.briefPageShown(surfaceKey)
        IslandBridge.performGestureActions(application, surfaceKey, kind, "desk", "tap", configuration.briefTap())
        val callback = callbacks().single()
        assertEquals("tap", callback.getStringExtra("gesture"))
        assertEquals("brief", callback.getStringExtra("kind"))
        assertEquals("desk", callback.getStringExtra("key"))
        assertEquals("toggle-light", callback.getStringExtra("data"))
        assertEquals(listOf(surfaceKey to HostRequestType.OPEN_APP), requests)

        val launch = application.packageManager.getLaunchIntentForPackage(application.packageName)
        assertEquals(HostLaunchActivity::class.java.name, launch?.component?.className)
        val activity = Robolectric.buildActivity(HostLaunchActivity::class.java, launch).create().get()
        assertTrue(activity.isFinishing)
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun buttonCanSendAValueAndRemoveItsCard() {
        send("""{"kind":"brief","key":"desk","data":"context","exp_buttons":[{"label":"Gotowe","id":"done","value":"1","actions":"callback+remove"}]}""")
        val (_, configuration) = requireNotNull(IslandBridge.surfaceConfiguration(surfaceKey))
        val button = SurfaceButton.parse(configuration.stringValue("exp_buttons")).single()
        IslandBridge.briefPageShown(surfaceKey)
        IslandBridge.performGestureActions(application, surfaceKey, "brief", "desk", "button", button.actions, button.identifier, button.value)
        val callback = callbacks().single()
        assertEquals("button", callback.getStringExtra("gesture"))
        assertEquals("done", callback.getStringExtra("id"))
        assertEquals("1", callback.getStringExtra("value"))
        assertEquals("context", callback.getStringExtra("data"))
        assertNull(IslandBridge.surfaceConfiguration(surfaceKey))
        assertTrue(published?.briefCards.orEmpty().isEmpty())
        assertEquals(listOf(surfaceKey to HostRequestType.OPEN_APP), requests)
    }

    @Test
    fun directAndBatchedPatchesCannotReenableDisabledSurfaces() {
        send("""{"key":"desk","exp_title":"Initial","on_hidden":"callback"}""")
        send("""{"key":"desk","merge":true,"expanded":false,"exp_title":"Inactive","peek":true,"line_visible":false}""")
        assertNull(published?.items?.single()?.expanded)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(301))
        assertTrue(requests.isEmpty())

        send("""{"kind":"brief","key":"desk","brief_tap":"ignore","exp_body":"old"}""")
        send("""{"action":"batch","entries":[{"kind":"brief","key":"desk","merge":true,"tap":"callback"}]}""")
        assertEquals("callback", IslandBridge.surfaceConfiguration(surfaceKey)?.second?.briefTap())
        send("""{"action":"batch","entries":[{"kind":"brief","key":"desk","merge":true,"page":false,"exp_body":"inactive"}]}""")
        send("""{"kind":"brief","key":"desk","merge":true,"page":true}""")
        val card = requireNotNull(IslandBridge.surfaceConfiguration(surfaceKey)).second
        assertEquals("default", card.briefTap())
        assertFalse("exp_body" in card)
    }

    @Test
    fun hiddenLineAlsoSuppressesAutomaticPeekOnMerge() {
        send("""{"key":"desk","line_visible":false}""")
        send("""{"key":"desk","merge":true,"peek":true}""")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(301))
        assertTrue(requests.isEmpty())
    }

    @Test
    fun originalHostDoesNotReceiveForkActionsFromTaskerBatch() {
        val handle = IslandHostHandle::class.java.getConstructor(IIslandHost::class.java).newInstance(host)
        IslandBridge.attach(application, handle, HostInfo(ESSENTIALS),
            identify = { _, _ -> EssentialsHost(Publisher.ORIGINAL, "22.1-beta.3", 76) })
        shadowOf(Looper.getMainLooper()).idle()
        send("""{"action":"batch","entries":[{"key":"timer","expanded":true,"dismissible":true,"expanded_timeout_s":5,"on_timeout":"callback","on_dismiss":"remove"}]}""")
        val item = requireNotNull(published).items.single()
        assertTrue(item.dismissible)
        assertNull(item.expandedTimeoutMs)
        assertNull(item.onExpandedTimeout)
        assertNull(item.interactions.onDismiss)
        assertEquals("callback", IslandStore.load(application, "item").single()["on_timeout"])
    }

    @Test
    fun retiredTimeoutDoesNotCallbackOrRemoveTheItem() {
        send("""{"key":"timer","expanded":"true","expanded_timeout_s":5,"on_timeout":"callback+remove","data":"timer"}""")

        val payload = published?.items?.single()
        assertNull(payload?.expandedTimeoutMs)
        assertNull(payload?.onExpandedTimeout)

        IslandBridge.dispatch(application, "timeout", "timer")
        shadowOf(Looper.getMainLooper()).idle()

        assertNotNull(IslandBridge.surfaceConfiguration("timer"))
        assertTrue(callbacks().isEmpty())
    }

    @Test
    fun legacyTimeoutActionIsOmittedEvenWithDefaultDuration() {
        send("""{"key":"timer","expanded":"true","on_timeout":"callback"}""")

        val payload = published?.items?.single()
        assertNull(payload?.expandedTimeoutMs)
        assertNull(payload?.onExpandedTimeout)
    }

    @Test
    fun retiredDismissCallbackIsIgnoredWhileDismissibleRemainsSupported() {
        send("""{"key":"dismiss-me","dismissible":true,"on_dismiss":"callback+remove"}""")

        assertTrue(requireNotNull(published).items.single().dismissible)
        assertNull(published?.items?.single()?.interactions?.onDismiss)
        IslandBridge.dispatch(application, "dismiss", "dismiss-me")
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(requireNotNull(published).items.any { it.key == "dismiss-me" })
        assertTrue(callbacks().isEmpty())
    }

    @Test
    fun failedOpenDoesNotArmTheNextBriefClose() {
        IslandStore.setAllowOpen(application, true)
        requestFailure = android.os.RemoteException()
        IslandBridge.handle(application, mapOf("action" to "open_app"))
        requestFailure = null
        IslandBridge.briefPageShown(surfaceKey)
        IslandBridge.handle(application, mapOf("kind" to "brief", "key" to "desk", "action" to "collapse"))
        assertEquals(listOf(surfaceKey to HostRequestType.OPEN_APP), requests)
        val activity = Robolectric.buildActivity(HostLaunchActivity::class.java).create().get()
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun binderDeathCancelsPendingRequestsAndIgnoresRepeatedDetach() {
        send("""{"key":"timer","text":"Ready","peek":true}""")
        requestFailure = android.os.DeadObjectException()
        IslandBridge.keepAlive("timer")
        assertFalse(IslandBridge.connected)
        val broadcasts = shadowOf(application).broadcastIntents.size
        IslandBridge.detach()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertEquals(broadcasts, shadowOf(application).broadcastIntents.size)
        assertTrue(requests.isEmpty())
        assertEquals("timer", IslandStore.load(application, "item").single()["key"])
    }

    @Test
    fun explicitOpeningUsesTheSameLaunchRouteExactlyOnce() {
        IslandStore.setAllowOpen(application, true)
        IslandBridge.handle(application, mapOf("action" to "open_app"))
        val activity = Robolectric.buildActivity(HostLaunchActivity::class.java).create().get()
        val launch = shadowOf(activity).nextStartedActivity
        assertEquals(MainActivity::class.java.name, launch?.component?.className)
        val second = Robolectric.buildActivity(HostLaunchActivity::class.java).create().get()
        assertNull(shadowOf(second).nextStartedActivity)
    }

    @Test
    fun clearTargetsOnlyTheRequestedKindAndInvalidJsonChangesNothing() {
        send("""{"kind":"brief","key":"desk","title":"Biurko"}""")
        send("""{"kind":"item","key":"clock","text":"Timer"}""")
        send("{", mapOf("action" to "clear"))
        assertEquals("desk", published?.briefCards?.single()?.key)
        assertEquals("clock", published?.items?.single()?.key)
        send("""{"kind":"brief","action":"clear"}""")
        assertTrue(published?.briefCards.orEmpty().isEmpty())
        assertEquals("clock", published?.items?.single()?.key)
    }

    @Test
    fun hiddenPageStillPublishesTheCardWithoutAnInteractiveSurface() {
        send("""{"kind":"brief","key":"desk","title":"Biurko","page":false,"brief_tap":"callback+collapse"}""")
        assertEquals("desk", published?.briefCards?.single()?.key)
        assertNull(published?.briefCards?.single()?.pageHeightDp)
        assertNull(IslandBridge.surfaceConfiguration(surfaceKey))
        assertTrue(callbacks().isEmpty())
    }

    @Test
    fun authenticatedMergeKeepsDataAndExpirySendsOneCallback() {
        IslandStore.setToken(application, "accepted")
        send("""{"kind":"brief","key":"desk","title":"Blocked"}""", authenticated = false)
        assertTrue(published?.briefCards.orEmpty().isEmpty())
        send("""{"kind":"brief","key":"desk","title":"Desk","data":"context","token":"accepted","expire_s":120,"on_expire":"callback"}""")
        val expiry = IslandStore.load(application, "brief").single().getValue("_exp")
        send("""{"kind":"brief","key":"desk","subtitle":"Updated","merge":true,"token":"accepted"}""")
        assertEquals("Desk", published?.briefCards?.single()?.title)
        assertEquals("Updated", published?.briefCards?.single()?.subtitle)
        val merged = IslandStore.load(application, "brief").single()
        assertEquals(expiry, merged["_exp"])
        IslandStore.save(application, "brief", listOf(merged + ("_exp" to (System.currentTimeMillis() - 1_000).toString())))
        IslandBridge.republish(application)
        IslandBridge.republish(application)
        assertTrue(published?.briefCards.orEmpty().isEmpty())
        assertEquals("expire", callbacks().single().getStringExtra("gesture"))
        assertEquals("context", callbacks().single().getStringExtra("data"))
    }

    @Test
    fun optionCallbackAndMediaAttachmentUseTheirOwnKeys() {
        send("""{"kind":"attach","key":"desk","match_title":"Track","beat_ms":500}""")
        send("""{"kind":"option","key":"desk","title":"Option","data":"context"}""")
        IslandBridge.optionChanged(application, "desk", true)
        shadowOf(Looper.getMainLooper()).idle()
        val callback = callbacks().single()
        assertEquals("option", callback.getStringExtra("kind"))
        assertEquals("true", callback.getStringExtra("value"))
        assertEquals("context", callback.getStringExtra("data"))
        assertEquals(true, published?.options?.single()?.checked)
        assertEquals("Track", published?.attachments?.single()?.matchTitle)
        assertEquals("attach", IslandBridge.surfaceConfiguration("attach.desk")?.first)
    }

    @Test
    fun attachmentPublicationTracksHostCapabilities() {
        send("""{"kind":"attach","key":"desk","match_title":"Track"}""")
        assertEquals("Track", published?.attachments?.single()?.matchTitle)

        IslandBridge.updateHostInfo(HostInfo("com.sameerasw.essentials", supportsAttachments = false))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(published?.attachments.orEmpty().isEmpty())

        IslandBridge.updateHostInfo(HostInfo(ESSENTIALS, supportsAttachments = true))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Track", published?.attachments?.single()?.matchTitle)
    }

    @Test
    fun pageShutdownKeepsCustomCardDetailsAcrossDirectAndBatchedUpdates() {
        IslandBridge.updateHostInfo(HostInfo(ESSENTIALS, supportsCardShapes = true))
        shadowOf(Looper.getMainLooper()).idle()
        send("""{"kind":"brief","key":"desk","draws_content":true,"page":false,"exp_title":"Title","exp_progress":10,"exp_bg":"#123456","exp_buttons":"OK=ok"}""")
        fun card() = requireNotNull(IslandBridge.surfaceConfiguration("card.wide.desk")).second
        assertNull(published?.briefCards?.single()?.pageHeightDp)
        assertEquals("Title", card()["exp_title"])
        assertFalse("exp_buttons" in card())

        send("""{"kind":"brief","key":"desk","merge":true,"page":true,"exp_input":"Note","on_shown":"callback"}""")
        assertNotNull(IslandBridge.surfaceConfiguration(surfaceKey))
        send("""{"kind":"brief","key":"desk","merge":true,"page":false,"exp_title":"Hidden page"}""")
        assertEquals("Title", card()["exp_title"])
        send("""{"action":"batch","entries":[{"kind":"brief","key":"desk","merge":true,"page":false,"draws_content":true,"exp_progress":80}]}""")
        assertNull(IslandBridge.surfaceConfiguration(surfaceKey))
        assertEquals("Title", card()["exp_title"])
        assertEquals("#123456", card()["exp_bg"])
        assertEquals("80", card()["exp_progress"])
        assertFalse("exp_input" in card())
        assertFalse("on_shown" in card())

        send("""{"kind":"brief","key":"desk","merge":true,"page":false,"draws_content":false}""")
        assertNull(IslandBridge.surfaceConfiguration("card.wide.desk"))
        assertFalse(IslandStore.load(application, "brief").single().keys.any(::surfaceField))
    }

    @Test
    fun mixedBriefShapesStayIndependentWhenOneCardChanges() {
        IslandBridge.updateHostInfo(HostInfo(ESSENTIALS, supportsAttachments = true, supportsCardShapes = true))
        shadowOf(Looper.getMainLooper()).idle()
        send("""{"kind":"brief","key":"battery","shape":"square","title":"75%"}""")
        send("""{"kind":"brief","key":"plan","shape":"wide","title":"Plan"}""")
        fun shapes() = requireNotNull(published).briefCards.associate { it.key to it.shape }
        val mixed = mapOf("battery" to "square", "plan" to "wide")
        assertEquals(mixed, shapes())
        send("""{"kind":"brief","key":"battery","merge":true,"title":"76%"}""")
        assertEquals(mixed, shapes())
        send("""{"kind":"brief","key":"plan","merge":true,"shape":"square"}""")
        assertEquals(mixed + ("plan" to "square"), shapes())
    }

    @Test
    fun briefCardShapeCapabilityRepublishesAndResolvesItsSurface() {
        send("""{"kind":"brief","key":"desk","page":false,"shape":"square","draws_content":true,"card_tap":"callback","title":"Desk"}""")
        assertEquals("wide", published?.briefCards?.single()?.shape)
        assertFalse(published?.briefCards?.single()?.drawsContent == true)

        IslandBridge.updateHostInfo(HostInfo(ESSENTIALS, supportsAttachments = true, supportsCardShapes = true))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("square", published?.briefCards?.single()?.shape)
        assertTrue(published?.briefCards?.single()?.drawsContent == true)
        assertEquals("card_tap:desk", published?.briefCards?.single()?.onTap?.target)
        assertEquals("card", IslandBridge.surfaceConfiguration("card.square.desk")?.first)
        // The host may use its own shape or widen a lone square. Both valid surface keys must draw.
        assertEquals("card", IslandBridge.surfaceConfiguration("card.wide.desk")?.first)
        assertNull(IslandBridge.surfaceConfiguration("card.circle.desk"))
        assertNull(IslandBridge.surfaceConfiguration("card.square.missing"))
        assertNull(IslandBridge.surfaceConfiguration(surfaceKey))
        IslandBridge.dispatch(application, "card_tap", "desk")
        shadowOf(Looper.getMainLooper()).idle()
        val callback = callbacks().single()
        assertEquals("brief", callback.getStringExtra("kind"))
        assertEquals("card_tap", callback.getStringExtra("gesture"))

        send("""{"kind":"brief","key":"desk","merge":true,"shape":"wide"}""")
        assertEquals("wide", published?.briefCards?.single()?.shape)
        assertEquals("card", IslandBridge.surfaceConfiguration("card.square.desk")?.first)

        IslandBridge.updateHostInfo(HostInfo(ESSENTIALS, supportsAttachments = true))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("wide", published?.briefCards?.single()?.shape)
        assertFalse(published?.briefCards?.single()?.drawsContent == true)
        assertNull(published?.briefCards?.single()?.onTap)
        assertNull(IslandBridge.surfaceConfiguration("card.square.desk"))
    }

    @Test
    fun appThemeDefaultsToDarkAndPersistsExplicitChoice() {
        assertEquals(AppTheme.DARK, IslandStore.theme(application))
        IslandStore.setTheme(application, AppTheme.SYSTEM)
        assertEquals(AppTheme.SYSTEM, IslandStore.theme(application.applicationContext))
        IslandStore.setTheme(application, AppTheme.DARK)
        assertEquals(AppTheme.DARK, IslandStore.theme(application))
        IslandStore.setTheme(application, AppTheme.LIGHT)
        assertEquals(AppTheme.LIGHT, IslandStore.theme(application))
    }

    @Test
    fun publishingLineOnlyReplacesOldContentWithoutInventingADot() {
        send("""{"key":"status","text":"•"}""")
        val initial = requireNotNull(published).items.single()
        assertTrue(initial.compactVisible)
        assertEquals("•", initial.compact.single().text)

        send("""{"key":"status","line_start":"Details","line_visible":true}""")
        val updated = requireNotNull(published).items.single()
        assertFalse(updated.compactVisible)
        assertTrue(updated.compact.single().text.isNullOrBlank())
        assertNull(updated.compact.single().iconId)
        assertEquals("Details", updated.line?.start)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE) // The legacy shadow invents a bitmap for invalid bytes.
    fun missingImageKeepsBothTextCellsAndNeverReservesAnIcon() {
        val assets = mutableMapOf<String, Bitmap>()
        val item = HostPayloadFactory.item(
            mapOf("key" to "test", "icon_b64" to "invalid", "text" to "A", "text2" to "B"), assets,
        )
        assertEquals(listOf("A", "B"), item.compact.map { it.text })
        assertTrue(assets.isEmpty())
    }

    @Test
    fun customCellsOnlySendReferencedIconsAndPreserveLineFallback() {
        val fields = mapOf("key" to "a", "emoji" to "A", "line_emoji" to "B", "compact_cells" to """[{"text":"X"}]""")
        val assets = mutableMapOf<String, Bitmap>()
        val custom = HostPayloadFactory.item(fields, assets)
        assertEquals("l.a", custom.line?.iconId)
        assertEquals(setOf("l.a"), assets.keys)
        assets.clear()
        val hidden = HostPayloadFactory.item(fields + ("line_visible" to "false"), assets)
        assertNull(hidden.line)
        assertTrue(assets.isEmpty())
        val inherited = HostPayloadFactory.item(fields - "line_emoji", assets)
        assertEquals("i.a", inherited.line?.iconId)
        assertEquals(setOf("i.a"), assets.keys)
    }

    @Test
    fun compactCellCanHaveIconAndTextTogether() {
        val assets = mutableMapOf<String, Bitmap>()
        val configuration = mapOf("key" to "music", "compact_cells" to """[{"text":"Track","emoji":"🎵"}]""")
        val cell = HostPayloadFactory.item(configuration, assets).compact.single()
        assertEquals("Track", cell.text)
        assertNotNull(assets[cell.iconId])
    }

    @Test
    fun batchUsesOnePublicationAndRejectsAnInvalidOrUnauthenticatedPackage() {
        IslandStore.setToken(application, "accepted")
        val initial = publications
        send("""{"action":"batch","entries":[{"key":"status","text":"Blocked"}]}""", authenticated = false)
        send("""{"action":"batch","token":"accepted","entries":[{"key":"status","text":"Blocked"},{"kind":"unknown"}]}""")
        assertEquals(initial, publications)
        assertTrue(IslandStore.load(application, "item").isEmpty())
        send("""{"action":"batch","token":"accepted","entries":[{"key":"status","text":"Gotowe","data":"context"},{"kind":"brief","key":"plan","title":"Plan"},{"key":"status","merge":true,"text2":"2"}]}""")
        assertEquals(initial + 1, publications)
        assertEquals(listOf("Gotowe", "2"), published?.items?.single()?.compact?.map { it.text })
        assertEquals("Plan", published?.briefCards?.single()?.title)
        assertEquals("context", IslandStore.load(application, "item").single()["data"])
    }

    @Test
    fun unauthenticatedSendAndInvalidPayloadsAreRejectedByTheCentralGate() {
        val initial = publications
        send("""{"key":"untrusted","text":"blocked"}""", authenticated = false)
        assertEquals(initial, publications)
        assertTrue(IslandStore.load(application, "item").isEmpty())

        IslandStore.setAllowUnauthenticatedAccess(application, true)
        send("""{"key":"open","text":"allowed"}""", authenticated = false)
        assertEquals("open", IslandStore.load(application, "item").single()["key"])
        IslandStore.setAllowUnauthenticatedAccess(application, false)

        val afterOpen = publications
        send("""{"key":"invalid","exp_progress":101}""")
        send("""{"key":"unknown","unrecognized":"value"}""")
        send("""{"key":"${"x".repeat(41)}%KEY%","text":"too long"}""")
        assertEquals(afterOpen, publications)
        assertEquals("open", IslandStore.load(application, "item").single()["key"])
        assertTrue(runCatching { IslandBridge.handle(application, mapOf("key" to "direct", "exp_progress" to "101")) }.isFailure)
    }

    @Test
    fun callbackUsesOnlyTheCorrectedActionAndRespectsTheSelectedScope() {
        for (open in listOf(false, true)) {
            IslandStore.setAllowUnauthenticatedAccess(application, open)
            val before = shadowOf(application).broadcastIntents.size
            TaskerEvents.send(application, "item", "test", "button", "ok", "1", "payload")
            val intent = shadowOf(application).broadcastIntents.drop(before).single()
            assertEquals("pl.nes0x.taskerislandintegration.TAPPED", intent.action)
            assertEquals(if (open) null else "net.dinglisch.android.taskerm", intent.`package`)
            assertEquals(listOf("item", "test", "button", "ok", "1", "payload"),
                listOf("kind", "key", "gesture", "id", "value", "data").map { intent.getStringExtra(it) })
        }
    }

    @Test
    fun retiredSendActionIsIgnoredEvenWithAValidToken() {
        val before = publications
        val intent = Intent("pl.nes0x.taskerislandintergration.SEND")
            .putExtra("token", IslandStore.token(application))
            .putExtra("key", "retired")
        SendReceiver().onReceive(application, intent)
        assertEquals(before, publications)
        assertTrue(IslandStore.load(application, "item").isEmpty())
    }

    @Test
    fun sendAcceptsTypedFieldsButRejectsUnsupportedExtrasAsAUnit() {
        val intent = Intent("pl.nes0x.taskerislandintegration.SEND")
            .putExtra("token", IslandStore.token(application))
            .putExtra("key", "typed")
            .putExtra("expanded", true)
            .putExtra("exp_progress", 50)
        SendReceiver().onReceive(application, intent)
        assertEquals(50, IslandBridge.surfaceConfiguration("typed")?.second?.integerOrNull("exp_progress"))
        intent.putExtra("action", "clear").putExtra("kind", Bundle())
        SendReceiver().onReceive(application, intent)
        assertNotNull(IslandBridge.surfaceConfiguration("typed"))
        intent.putExtra("kind", null as String?)
        SendReceiver().onReceive(application, intent)
        assertNotNull(IslandBridge.surfaceConfiguration("typed"))
        send("""{"action":"clear","kind":null}""")
        assertNotNull(IslandBridge.surfaceConfiguration("typed"))
    }

    @Test
    fun sendIntentSupportsJsonTokensButSeparateWrongTokensCannotBeOverridden() {
        val token = IslandStore.token(application)
        send("""{"token":"$token","key":"json-token","text":"accepted"}""", authenticated = false)
        assertEquals("json-token", IslandStore.load(application, "item").single()["key"])

        send(
            """{"token":"$token","key":"wrong-extra","text":"rejected"}""",
            extras = mapOf("token" to "wrong-token"),
            authenticated = false,
        )
        assertEquals("json-token", IslandStore.load(application, "item").single()["key"])
    }

    @Test
    fun identicalValuesSkipSerializationButReplaceEntryIdentity() {
        val first = linkedMapOf("key" to "timer", "text" to "Ready")
        IslandStore.save(application, "item", listOf(first))
        val preferences = application.getSharedPreferences("island", android.content.Context.MODE_PRIVATE)
        val before = preferences.getString("list_item", null)
        assertNotNull(before)

        val replacement = linkedMapOf("text" to "Ready", "key" to "timer")
        IslandStore.save(application, "item", listOf(replacement))

        assertEquals(before, preferences.getString("list_item", null))
        assertSame(replacement, IslandStore.load(application, "item").single())
        IslandStore.save(application, "item", listOf(replacement + ("text" to "Changed")))
        assertNotEquals(before, preferences.getString("list_item", null))
    }

    @Test
    fun identicalReplacementStillCancelsPendingPeek() {
        send("""{"key":"timer","text":"Ready","peek":true}""")
        send("""{"key":"timer","text":"Ready"}""")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertTrue(requests.isEmpty())
    }

    @Test
    fun replacingAnItemCancelsItsDelayedPeek() {
        send("""{"key":"timer","text":"Old","peek":true}""")
        send("""{"key":"timer","text":"New"}""")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertTrue(requests.isEmpty())
        send("""{"key":"timer","text":"Ready","peek":true}""")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertEquals(listOf("timer" to HostRequestType.PEEK), requests)
    }

    @Test
    fun reconnectDoesNotRestoreRetiredExtensionsOrReplayRequests() {
        fun attach(publisher: Publisher, code: Long) {
            val handle = IslandHostHandle::class.java.getConstructor(IIslandHost::class.java).newInstance(host)
            IslandBridge.attach(application, handle, HostInfo(ESSENTIALS, supportsCardShapes = true),
                identify = { _, _ -> EssentialsHost(publisher, "23.1", code) })
            shadowOf(Looper.getMainLooper()).idle()
        }

        attach(Publisher.ORIGINAL, 80)
        val result = submit(
            "key" to "timer", "text" to "Ready", "peek" to "true", "expanded" to "true",
            "expanded_timeout_s" to "5", "on_timeout" to "callback", "dismissible" to "true",
            "on_dismiss" to "callback+remove",
        )
        assertTrue(result.extensionsSkipped)
        val original = requireNotNull(published).items.single()
        assertNull(original.expandedTimeoutMs)
        assertNull(original.interactions.onDismiss)

        attach(Publisher.UNKNOWN, 84)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertEquals(Delivery.CANCELLED, result.followUp?.delivery)
        assertTrue(requests.isEmpty())
        val restored = requireNotNull(published).items.single()
        assertEquals(original.compact, restored.compact)
        assertNull(restored.expandedTimeoutMs)
        assertNull(restored.onExpandedTimeout)
        assertNull(restored.interactions.onDismiss)
        assertTrue(restored.dismissible)
        IslandBridge.dispatch(application, "dismiss", "timer")
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(callbacks().isEmpty())
        assertEquals("timer", requireNotNull(published).items.single().key)
    }

    @Test
    fun replacingHostCancelsPendingRequestsButKeepsEntries() {
        send("""{"key":"timer","text":"Ready","peek":true}""")
        IslandBridge.briefPageShown(surfaceKey)
        val replacement = IslandHostHandle::class.java.getConstructor(IIslandHost::class.java).newInstance(host)
        IslandBridge.attach(application, replacement, HostInfo(ESSENTIALS),
            identify = { _, _ -> EssentialsHost(Publisher.ORIGINAL, "22.1-beta.3", 76) })
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertTrue(requests.isEmpty())
        assertEquals("timer", published?.items?.single()?.key)
        IslandBridge.handle(application, mapOf("kind" to "brief", "key" to "desk", "action" to "collapse"))
        assertTrue(requests.isEmpty())
        send("""{"action":"peek","key":"timer"}""")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertEquals(listOf("timer" to HostRequestType.PEEK), requests)
    }

    @Test
    fun queuedCallbacksFromReplacedHandleCannotChangeTheNewSession() {
        val old = IslandHostHandle::class.java.getConstructor(IIslandHost::class.java).newInstance(host)
        val replacement = IslandHostHandle::class.java.getConstructor(IIslandHost::class.java).newInstance(host)
        fun connectHandle(handle: IslandHostHandle) {
            IslandBridge.attach(application, handle, HostInfo(ESSENTIALS, supportsAttachments = true),
                identify = { _, _ -> EssentialsHost(Publisher.ORIGINAL, "22.1-beta.3", 76) })
        }
        connectHandle(old)
        shadowOf(Looper.getMainLooper()).idle()
        send("""{"kind":"option","key":"desk","checked":false}""")
        send("""{"key":"timer","text":"Ready","tap":"remove"}""")
        connectHandle(replacement)
        IslandBridge.optionChanged(old, application, "desk", true)
        IslandBridge.dispatch(old, application, "tap", "timer")
        IslandBridge.updateHostInfo(old, HostInfo(ESSENTIALS, supportsAttachments = false))
        IslandBridge.detach(old)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(IslandBridge.connected)
        assertTrue(IslandBridge.previewHostInfo?.supportsAttachments == true)
        assertEquals("false", IslandStore.load(application, "option").single()["checked"])
        assertEquals("timer", IslandStore.load(application, "item").single()["key"])
        IslandBridge.optionChanged(replacement, application, "desk", true)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("true", IslandStore.load(application, "option").single()["checked"])
    }

    @Test
    fun bitmapIconsRespectBinderBudgetAndKeepTheirAspectRatio() {
        val image = Bitmap.createBitmap(256, 128, Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream().also { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val assets = mutableMapOf<String, Bitmap>()
        val item = HostPayloadFactory.item(
            mapOf("key" to "music", "icon_b64" to Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)),
            assets,
        )
        val icon = assets.getValue(requireNotNull(item.compact.single().iconId))
        assertEquals(64, icon.width)
        assertEquals(32, icon.height)
        val fallback = HostPayloadFactory.item(mapOf("key" to "fallback", "icon_b64" to "invalid", "emoji" to "🎵"), assets)
        assertNotNull(assets[fallback.compact.single().iconId])
    }

    @Test
    fun oversizedSnapshotIsScaledForTheHost() {
        val image = Bitmap.createBitmap(800, 1600, Bitmap.Config.ARGB_8888)
        IslandBridge.snapshot("item", image)
        val scaled = requireNotNull(snapshot)
        assertTrue(scaled.width * scaled.height <= 128 * 1024)
        assertTrue(scaled.height in (scaled.width * 2)..(scaled.width * 2 + 1))
    }

    @Test
    fun sdkBinderPairsPublishesAndHonorsLocalRevocation() {
        val hostPackage = IslandSchema.DEFAULT_HOST_PACKAGE
        val packageManagerShadow = shadowOf(application.packageManager)
        val signing = SigningInfo().also {
            shadowOf(it).setSignatures(arrayOf(Signature(byteArrayOf(1, 2, 3))))
        }
        packageManagerShadow.installPackage(PackageInfo().apply {
            packageName = hostPackage
            signingInfo = signing
        })
        val service = Robolectric.buildService(TaskerIslandIntegrationService::class.java).create()
        try {
            val provider = IIslandProvider.Stub.asInterface(service.get().onBind(Intent(IslandSchema.SERVICE_ACTION)))
            packageManagerShadow.setPackagesForCallingUid("example.other")
            assertFalse(provider.grantHost())
            packageManagerShadow.setPackagesForCallingUid(hostPackage)
            assertFalse(provider.isHostAuthorized)
            assertTrue(provider.grantHost())
            assertTrue(provider.isHostAuthorized)
            provider.attach(host, HostInfo(hostPackage).toBundle())
            shadowOf(Looper.getMainLooper()).idle()
            send("""{"key":"demo","text":"Visible"}""")
            assertEquals("demo", published?.items?.single()?.key)

            IslandBridge.revokeHost(application, hostPackage)
            assertFalse(provider.isHostAuthorized)
            assertTrue(HostGrantStore(application).granted().isEmpty())
            assertTrue(published?.items.orEmpty().isEmpty())
            assertFalse(IslandBridge.connected)
            assertEquals("demo", IslandStore.load(application, "item").single()["key"])

            assertTrue(provider.grantHost())
            provider.attach(host, HostInfo(hostPackage).toBundle())
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals("demo", published?.items?.single()?.key)
        } finally {
            HostGrantStore(application).revoke(hostPackage)
            service.destroy()
        }
    }

    @Test
    fun editorToSdkAndBackThroughBothTaskerTransports() {
        val examples = listOf(
            """{"key":"status","text":"Ready","tap":"callback"}""",
            """{"kind":"brief","key":"desk","title":"Plan","exp_buttons":[{"label":"OK","id":"ok","actions":"callback","value":"1"}]}""",
            """{"kind":"attach","key":"audio","exp_title":"Music","exp_height":88}""",
            """{"kind":"option","key":"silent","checked":false}""",
        )
        for (plugin in listOf(false, true)) {
            IslandBridge.handle(application, mapOf("action" to "clear"))
            for (json in examples) {
                val state = BuilderState()
                state.importJson(application, json)
                assertTrue(state.errors(application).isEmpty())
                if (plugin) {
                    val intent = PluginProtocol.createConfigurationIntent(application, TaskerBlock.IslandAction, state.buildConfiguration())
                    PluginProtocol.execute(application, intent.setAction(TaskerPluginConstants.ACTION_FIRE_SETTING))
                } else send(state.json().toString())
            }
            val feed = requireNotNull(published)
            assertEquals("Ready", feed.items.single().compact.single().text)
            assertEquals("Plan", feed.briefCards.single().title)
            assertEquals(88, feed.attachments.single().heightDp)
            assertFalse(feed.options.single().checked)
            val (kind, configuration) = requireNotNull(IslandBridge.surfaceConfiguration(surfaceKey))
            val button = SurfaceButton.parse(configuration.stringValue("exp_buttons")).single()
            IslandBridge.performGestureActions(application, surfaceKey, kind, "desk", "button", button.actions, button.identifier, button.value)
            assertEquals("ok", callbacks().last().getStringExtra("id"))
            val event = shadowOf(application).broadcastIntents.last { it.getStringExtra(TaskerPluginConstants.EXTRA_ACTIVITY) == TaskerBlock.AnyEvent.activity }
            val profile = PluginProtocol.createConfigurationIntent(application, TaskerBlock.AnyEvent, mapOf("event_filter" to "button", "id" to "ok"))
            val output = PluginProtocol.execute(application, profile.setAction(TaskerPluginConstants.ACTION_QUERY_CONDITION).putExtras(event))
            assertEquals("1", output?.getString("%ti_value"))
        }
    }

    private fun submit(vararg fields: Pair<String, String>) =
        IslandBridge.submit(application, IslandCommand.parse(application, mapOf(*fields)))

    @Test fun deliveryTracksActualCallsAndSuppressedRequests() {
        assertEquals(Delivery.BLOCKED, submit("action" to "open_app").dispatch.delivery)
        assertEquals(Delivery.BRIEF_INACTIVE, submit("action" to "collapse", "kind" to "brief").dispatch.delivery)
        assertEquals(Delivery.MISSING, submit("action" to "expand").dispatch.delivery)
        val saved = submit("text" to "One", "line_visible" to "false")
        assertTrue(saved.saved)
        assertEquals(Delivery.SENT, saved.dispatch.delivery)
        assertEquals(Delivery.NO_LINE, submit("action" to "peek").dispatch.delivery)
        assertEquals(Delivery.NO_VIEW, submit("action" to "expand").dispatch.delivery)
        assertTrue(requests.isEmpty())
        val queued = submit("text" to "Two", "peek" to "true").followUp!!
        assertEquals(Delivery.PENDING, queued.delivery)
        submit("text" to "Three")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertEquals(Delivery.CANCELLED, queued.delivery)
        val peek = submit("action" to "peek")
        assertEquals(Delivery.PENDING, peek.dispatch.delivery)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertEquals(Delivery.SENT, peek.dispatch.delivery)
        assertEquals(listOf("default" to HostRequestType.PEEK), requests)
    }

    @Test fun transportErrorsNeverReportSuccessfulPublication() {
        publishError = android.os.RemoteException()
        val failed = submit("text" to "Saved")
        assertTrue(failed.saved)
        assertTrue(IslandBridge.connected)
        assertEquals(Delivery.FAILED, failed.dispatch.delivery)
        assertFalse(failed.message(application).contains(Delivery.SENT.message(application)))
        publishError = android.os.DeadObjectException()
        assertEquals(Delivery.FAILED, submit("action" to "republish").dispatch.delivery)
        assertFalse(IslandBridge.connected)
        val offline = submit("text" to "Offline")
        assertTrue(offline.saved)
        assertEquals(Delivery.OFFLINE, offline.dispatch.delivery)
        assertEquals("Offline", IslandStore.load(application, "item").single()["text"])
        assertEquals(1, submit("action" to "remove").removed)
        assertEquals(0, submit("action" to "remove").removed)
    }

    @Test fun partialPublicationReportsOnlyRelevantOmissions() {
        IslandBridge.updateHostInfo(HostInfo(ESSENTIALS, supportsAttachments = false))
        shadowOf(Looper.getMainLooper()).idle()
        val audio = submit("kind" to "attach", "key" to "track")
        assertTrue(audio.saved && audio.audioSkipped)
        assertEquals("partial", audio.deliveryCode())
        assertTrue(published!!.attachments.isEmpty())
        assertFalse(audio.message(application).contains(Delivery.SENT.message(application)))
        val pill = submit("expanded" to "true", "expanded_timeout_s" to "2")
        assertTrue(pill.extensionsSkipped)
        assertFalse(pill.audioSkipped)
        assertFalse(submit("kind" to "option").extensionsSkipped)
        val all = submit("action" to "republish")
        assertTrue(all.audioSkipped && all.extensionsSkipped)
        val removal = submit("action" to "remove", "kind" to "option")
        assertFalse(removal.audioSkipped || removal.extensionsSkipped)
    }

    @Test fun detachingCancelsQueuedFeedback() {
        val request = submit("text" to "Line", "peek" to "true").followUp!!
        IslandBridge.detach()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Delivery.CANCELLED, request.delivery)
        assertTrue(requests.isEmpty())
    }

    private fun send(json: String, extras: IslandConfiguration = emptyMap(), authenticated: Boolean = true) {
        SendReceiver().onReceive(application, Intent(SEND_ACTION).apply {
            extras.forEach { (key, value) -> putExtra(key, value) }
            if (authenticated) putExtra("token", IslandStore.token(application))
            putExtra("json", json)
        })
    }

    private fun callbacks() = shadowOf(application).broadcastIntents.filter { it.action == TaskerEvents.ACTION }

    @Test fun gesturePeekOnlyTargetsItsOriginalVisibleEntry() {
        send("""{"key":"timer","text":"Ready"}""")
        fun peek() = IslandBridge.performGestureActions(application, "timer", "item", "timer", "tap", "peek")
        peek()
        send("""{"key":"timer","text":"Ready"}""")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertTrue(requests.isEmpty())
        peek()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertEquals(listOf("timer" to HostRequestType.PEEK), requests)
        send("""{"key":"timer","line_visible":false}""")
        peek()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertEquals(1, requests.size)
    }
}
