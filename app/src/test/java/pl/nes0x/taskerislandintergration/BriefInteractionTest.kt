package pl.nes0x.taskerislandintergration

import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.content.pm.SigningInfo
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Looper
import android.util.Base64
import com.joaomgcd.taskerpluginlibrary.TaskerPluginConstants as Api
import com.sameerasw.island.sdk.HostGrantStore
import com.sameerasw.island.sdk.HostInfo
import com.sameerasw.island.sdk.HostRequestType
import com.sameerasw.island.sdk.IIslandHost
import com.sameerasw.island.sdk.IIslandProvider
import com.sameerasw.island.sdk.IslandCodec
import com.sameerasw.island.sdk.IslandHostHandle
import com.sameerasw.island.sdk.IslandPayload
import com.sameerasw.island.sdk.IslandSchema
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
import java.io.ByteArrayOutputStream
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BriefInteractionTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val surfaceKey = "brief.desk"
    private val requests = mutableListOf<Pair<String, String>>()
    private var published: IslandPayload? = null
    private var publications = 0
    private var snapshot: Bitmap? = null
    private val host = object : IIslandHost.Stub() {
        override fun publish(schema: Int, json: String, assets: Bundle) {
            publications++
            published = IslandCodec.decode(schema, json, assets)?.payload
        }

        override fun snapshot(itemKey: String, bitmap: Bitmap) {
            snapshot = bitmap
        }

        override fun request(itemKey: String, type: String, args: Bundle) {
            requests += itemKey to type
        }
    }

    @Before
    fun connect() {
        Store.rotateToken(app)
        Store.setAllowUnauthenticatedAccess(app, false)
        val handle = IslandHostHandle::class.java.getConstructor(IIslandHost::class.java).newInstance(host)
        IslandBridge.attach(app, handle, HostInfo(ESSENTIALS, supportsAttachments = true),
            identify = { _, _ -> EssentialsHost(Publisher.NES0X, "22.1-beta.3", 76) })
        shadowOf(Looper.getMainLooper()).idle()
        IslandBridge.handle(app, mapOf("action" to "clear"))
    }

    @After
    fun disconnect() {
        IslandBridge.detach()
        shadowOf(Looper.getMainLooper()).idle()
        Store.setAllowOpen(app, false)
        Store.setAllowUnauthenticatedAccess(app, false)
    }

    @Test
    fun briefClickPublishesTapAndRequestsHostClosingPath() {
        send("""{"kind":"brief","key":"desk","title":"Biurko","brief_tap":"callback+collapse","data":"toggle-light"}""")
        val (kind, spec) = requireNotNull(IslandBridge.surfaceSpec(surfaceKey))
        assertEquals("brief", kind)
        assertEquals("Biurko", published?.briefCards?.single()?.title)
        assertNotNull(published?.briefCards?.single()?.pageHeightDp)
        IslandBridge.briefPageShown(surfaceKey)
        IslandBridge.act(app, surfaceKey, kind, "desk", "tap", spec.briefTap())
        val callback = callbacks().single()
        assertEquals("tap", callback.getStringExtra("gesture"))
        assertEquals("brief", callback.getStringExtra("kind"))
        assertEquals("desk", callback.getStringExtra("key"))
        assertEquals("toggle-light", callback.getStringExtra("data"))
        assertEquals(listOf(surfaceKey to HostRequestType.OPEN_APP), requests)

        val launch = app.packageManager.getLaunchIntentForPackage(app.packageName)
        assertEquals(HostLaunchActivity::class.java.name, launch?.component?.className)
        val activity = Robolectric.buildActivity(HostLaunchActivity::class.java, launch).create().get()
        assertTrue(activity.isFinishing)
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun buttonCanSendAValueAndRemoveItsCard() {
        send("""{"kind":"brief","key":"desk","data":"context","exp_buttons":[{"label":"Gotowe","id":"done","value":"1","actions":"callback+remove"}]}""")
        val (_, spec) = requireNotNull(IslandBridge.surfaceSpec(surfaceKey))
        val button = SurfaceButton.parse(spec.s("exp_buttons")).single()
        IslandBridge.briefPageShown(surfaceKey)
        IslandBridge.act(app, surfaceKey, "brief", "desk", "button", button.actions, button.id, button.value)
        val callback = callbacks().single()
        assertEquals("button", callback.getStringExtra("gesture"))
        assertEquals("done", callback.getStringExtra("id"))
        assertEquals("1", callback.getStringExtra("value"))
        assertEquals("context", callback.getStringExtra("data"))
        assertNull(IslandBridge.surfaceSpec(surfaceKey))
        assertTrue(published?.briefCards.orEmpty().isEmpty())
        assertEquals(listOf(surfaceKey to HostRequestType.OPEN_APP), requests)
    }

    @Test
    fun originalHostDoesNotReceiveForkActionsFromTaskerBatch() {
        val handle = IslandHostHandle::class.java.getConstructor(IIslandHost::class.java).newInstance(host)
        IslandBridge.attach(app, handle, HostInfo(ESSENTIALS),
            identify = { _, _ -> EssentialsHost(Publisher.ORIGINAL, "22.1-beta.3", 76) })
        shadowOf(Looper.getMainLooper()).idle()
        send("""{"action":"batch","entries":[{"key":"timer","expanded":true,"dismissible":true,"expanded_timeout_s":5,"on_timeout":"callback","on_dismiss":"remove"}]}""")
        val item = requireNotNull(published).items.single()
        assertTrue(item.dismissible)
        assertNull(item.expandedTimeoutMs)
        assertNull(item.onExpandedTimeout)
        assertNull(item.interactions.onDismiss)
        assertEquals("callback", Store.load(app, "item").single()["on_timeout"])
    }

    @Test
    fun expandedTimeoutCanCallbackAndRemoveTheItem() {
        send("""{"key":"timer","expanded":"true","expanded_timeout_s":5,"on_timeout":"callback+remove","data":"timer"}""")

        val payload = published?.items?.single()
        assertEquals(5_000L, payload?.expandedTimeoutMs)
        assertEquals("timeout:timer", payload?.onExpandedTimeout?.target)

        IslandBridge.dispatch(app, "timeout", "timer")
        shadowOf(Looper.getMainLooper()).idle()

        assertNull(IslandBridge.surfaceSpec("timer"))
        assertEquals("timeout", callbacks().single().getStringExtra("gesture"))
        assertEquals("timer", callbacks().single().getStringExtra("data"))
    }

    @Test
    fun timeoutActionCanUseTheEssentialsDefaultDuration() {
        send("""{"key":"timer","expanded":"true","on_timeout":"callback"}""")

        val payload = published?.items?.single()
        assertNull(payload?.expandedTimeoutMs)
        assertEquals("timeout:timer", payload?.onExpandedTimeout?.target)
    }

    @Test
    fun dismissGestureCanCallbackAndRemoveTheItem() {
        send("""{"key":"dismiss-me","dismissible":true,"on_dismiss":"callback+remove"}""")

        assertEquals("dismiss:dismiss-me", published?.items?.single()?.interactions?.onDismiss?.target)
        IslandBridge.dispatch(app, "dismiss", "dismiss-me")
        shadowOf(Looper.getMainLooper()).idle()

        assertNull(IslandBridge.surfaceSpec("dismiss-me"))
        assertEquals("dismiss", callbacks().single().getStringExtra("gesture"))
    }

    @Test
    fun explicitOpeningUsesTheSameLaunchRouteExactlyOnce() {
        Store.setAllowOpen(app, true)
        IslandBridge.handle(app, mapOf("action" to "open_app"))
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
        assertNull(IslandBridge.surfaceSpec(surfaceKey))
        assertTrue(callbacks().isEmpty())
    }

    @Test
    fun authenticatedMergeKeepsDataAndExpirySendsOneCallback() {
        Store.setToken(app, "accepted")
        send("""{"kind":"brief","key":"desk","title":"Blocked"}""", authenticated = false)
        assertTrue(published?.briefCards.orEmpty().isEmpty())
        send("""{"kind":"brief","key":"desk","title":"Desk","data":"context","token":"accepted","expire_s":120,"on_expire":"callback"}""")
        val expiry = Store.load(app, "brief").single().getValue("_exp")
        send("""{"kind":"brief","key":"desk","subtitle":"Updated","merge":true,"token":"accepted"}""")
        assertEquals("Desk", published?.briefCards?.single()?.title)
        assertEquals("Updated", published?.briefCards?.single()?.subtitle)
        val merged = Store.load(app, "brief").single()
        assertEquals(expiry, merged["_exp"])
        Store.save(app, "brief", listOf(merged + ("_exp" to (System.currentTimeMillis() - 1_000).toString())))
        IslandBridge.republish(app)
        IslandBridge.republish(app)
        assertTrue(published?.briefCards.orEmpty().isEmpty())
        assertEquals("expire", callbacks().single().getStringExtra("gesture"))
        assertEquals("context", callbacks().single().getStringExtra("data"))
    }

    @Test
    fun optionCallbackAndMediaAttachmentUseTheirOwnKeys() {
        send("""{"kind":"attach","key":"desk","match_title":"Track","beat_ms":500}""")
        send("""{"kind":"option","key":"desk","title":"Option","data":"context"}""")
        IslandBridge.optionChanged(app, "desk", true)
        shadowOf(Looper.getMainLooper()).idle()
        val callback = callbacks().single()
        assertEquals("option", callback.getStringExtra("kind"))
        assertEquals("true", callback.getStringExtra("value"))
        assertEquals("context", callback.getStringExtra("data"))
        assertEquals(true, published?.options?.single()?.checked)
        assertEquals("Track", published?.attachments?.single()?.matchTitle)
        assertEquals("attach", IslandBridge.surfaceSpec("attach.desk")?.first)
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
    fun appThemeDefaultsToSystemAndPersistsExplicitChoice() {
        assertEquals(AppTheme.SYSTEM, Store.theme(app))
        Store.setTheme(app, AppTheme.DARK)
        assertEquals(AppTheme.DARK, Store.theme(app.applicationContext))
        Store.setTheme(app, AppTheme.LIGHT)
        assertEquals(AppTheme.LIGHT, Store.theme(app))
    }

    @Test
    fun compactCellCanHaveIconAndTextTogether() {
        val assets = mutableMapOf<String, Bitmap>()
        val spec = mapOf("key" to "music", "compact_cells" to """[{"text":"Track","emoji":"🎵"}]""")
        val cell = Payloads.item(spec, assets).compact.single()
        assertEquals("Track", cell.text)
        assertNotNull(assets[cell.iconId])
    }

    @Test
    fun batchUsesOnePublicationAndRejectsAnInvalidOrUnauthenticatedPackage() {
        Store.setToken(app, "accepted")
        val initial = publications
        send("""{"action":"batch","entries":[{"key":"status","text":"Blocked"}]}""", authenticated = false)
        send("""{"action":"batch","token":"accepted","entries":[{"key":"status","text":"Blocked"},{"kind":"unknown"}]}""")
        assertEquals(initial, publications)
        assertTrue(Store.load(app, "item").isEmpty())
        send("""{"action":"batch","token":"accepted","entries":[{"key":"status","text":"Gotowe","data":"context"},{"kind":"brief","key":"plan","title":"Plan"},{"key":"status","merge":true,"text2":"2"}]}""")
        assertEquals(initial + 1, publications)
        assertEquals(listOf("Gotowe", "2"), published?.items?.single()?.compact?.map { it.text })
        assertEquals("Plan", published?.briefCards?.single()?.title)
        assertEquals("context", Store.load(app, "item").single()["data"])
    }

    @Test
    fun unauthenticatedSendAndInvalidPayloadsAreRejectedByTheCentralGate() {
        val initial = publications
        send("""{"key":"untrusted","text":"blocked"}""", authenticated = false)
        assertEquals(initial, publications)
        assertTrue(Store.load(app, "item").isEmpty())

        Store.setAllowUnauthenticatedAccess(app, true)
        send("""{"key":"open","text":"allowed"}""", authenticated = false)
        assertEquals("open", Store.load(app, "item").single()["key"])
        Store.setAllowUnauthenticatedAccess(app, false)

        val afterOpen = publications
        send("""{"key":"invalid","exp_progress":101}""")
        send("""{"key":"unknown","unrecognized":"value"}""")
        send("""{"key":"${"x".repeat(41)}%KEY%","text":"too long"}""")
        assertEquals(afterOpen, publications)
        assertEquals("open", Store.load(app, "item").single()["key"])
        assertTrue(runCatching { IslandBridge.handle(app, mapOf("key" to "direct", "exp_progress" to "101")) }.isFailure)
    }

    @Test
    fun callbackBroadcastIsScopedByDefaultAndOpenOnlyWhenRequested() {
        TaskerEvents.send(app, "item", "private", "tap", data = "private-data")
        val scoped = callbacks().last()
        assertEquals("net.dinglisch.android.taskerm", scoped.`package`)
        assertEquals("private-data", scoped.getStringExtra("data"))

        Store.setAllowUnauthenticatedAccess(app, true)
        TaskerEvents.send(app, "item", "open", "tap", data = "public-data")
        val open = callbacks().last()
        assertNull(open.`package`)
        assertEquals("public-data", open.getStringExtra("data"))
    }

    @Test
    fun sendIntentSupportsJsonTokensButSeparateWrongTokensCannotBeOverridden() {
        val token = Store.token(app)
        send("""{"token":"$token","key":"json-token","text":"accepted"}""", authenticated = false)
        assertEquals("json-token", Store.load(app, "item").single()["key"])

        send(
            """{"token":"$token","key":"wrong-extra","text":"rejected"}""",
            extras = mapOf("token" to "wrong-token"),
            authenticated = false,
        )
        assertEquals("json-token", Store.load(app, "item").single()["key"])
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
    fun replacingHostCancelsPendingRequestsButKeepsEntries() {
        send("""{"key":"timer","text":"Ready","peek":true}""")
        val replacement = IslandHostHandle::class.java.getConstructor(IIslandHost::class.java).newInstance(host)
        IslandBridge.attach(app, replacement, HostInfo(ESSENTIALS),
            identify = { _, _ -> EssentialsHost(Publisher.NES0X, "22.1-beta.3", 76) })
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertTrue(requests.isEmpty())
        assertEquals("timer", published?.items?.single()?.key)
        send("""{"action":"peek","key":"timer"}""")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
        assertEquals(listOf("timer" to HostRequestType.PEEK), requests)
    }

    @Test
    fun bitmapIconsRespectBinderBudgetAndKeepTheirAspectRatio() {
        val image = Bitmap.createBitmap(256, 128, Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream().also { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val assets = mutableMapOf<String, Bitmap>()
        val item = Payloads.item(
            mapOf("key" to "music", "icon_b64" to Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)),
            assets,
        )
        val icon = assets.getValue(requireNotNull(item.compact.single().iconId))
        assertEquals(64, icon.width)
        assertEquals(32, icon.height)
        val fallback = Payloads.item(mapOf("key" to "fallback", "icon_b64" to "invalid", "emoji" to "🎵"), assets)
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
        val pm = shadowOf(app.packageManager)
        val signing = SigningInfo().also {
            shadowOf(it).setSignatures(arrayOf(Signature(byteArrayOf(1, 2, 3))))
        }
        pm.installPackage(PackageInfo().apply {
            packageName = hostPackage
            signingInfo = signing
        })
        val service = Robolectric.buildService(TaskerIslandIntegrationService::class.java).create()
        try {
            val provider = IIslandProvider.Stub.asInterface(service.get().onBind(Intent(IslandSchema.SERVICE_ACTION)))
            pm.setPackagesForCallingUid("example.other")
            assertFalse(provider.grantHost())
            pm.setPackagesForCallingUid(hostPackage)
            assertFalse(provider.isHostAuthorized)
            assertTrue(provider.grantHost())
            assertTrue(provider.isHostAuthorized)
            provider.attach(host, HostInfo(hostPackage).toBundle())
            shadowOf(Looper.getMainLooper()).idle()
            send("""{"key":"demo","text":"Visible"}""")
            assertEquals("demo", published?.items?.single()?.key)

            IslandBridge.revokeHost(app, hostPackage)
            assertFalse(provider.isHostAuthorized)
            assertTrue(HostGrantStore(app).granted().isEmpty())
            assertTrue(published?.items.orEmpty().isEmpty())
            assertFalse(IslandBridge.connected)
            assertEquals("demo", Store.load(app, "item").single()["key"])

            assertTrue(provider.grantHost())
            provider.attach(host, HostInfo(hostPackage).toBundle())
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals("demo", published?.items?.single()?.key)
        } finally {
            HostGrantStore(app).revoke(hostPackage)
            service.destroy()
        }
    }

    @Test
    fun editorToSdkAndBackThroughBothTaskerTransports() {
        val examples = mapOf(
            Block.Pill to """{"key":"status","text":"Ready","tap":"callback"}""",
            Block.Brief to """{"kind":"brief","key":"desk","title":"Plan","exp_buttons":[{"label":"OK","id":"ok","actions":"callback","value":"1"}]}""",
            Block.Attachment to """{"kind":"attach","key":"audio","exp_title":"Music","exp_height":88}""",
            Block.Option to """{"kind":"option","key":"silent","checked":false}""",
        )
        for (plugin in listOf(false, true)) {
            IslandBridge.handle(app, mapOf("action" to "clear"))
            for ((block, json) in examples) {
                val state = BuilderState()
                state.importJson(json, block.operation)
                assertTrue(state.errors().isEmpty())
                if (plugin) {
                    val intent = PluginProtocol.configuration(app, block, state.spec())
                    PluginProtocol.execute(app, intent.setAction(Api.ACTION_FIRE_SETTING))
                } else send(state.json().toString())
            }
            val feed = requireNotNull(published)
            assertEquals("Ready", feed.items.single().compact.single().text)
            assertEquals("Plan", feed.briefCards.single().title)
            assertEquals(88, feed.attachments.single().heightDp)
            assertFalse(feed.options.single().checked)
            val (kind, spec) = requireNotNull(IslandBridge.surfaceSpec(surfaceKey))
            val button = SurfaceButton.parse(spec.s("exp_buttons")).single()
            IslandBridge.act(app, surfaceKey, kind, "desk", "button", button.actions, button.id, button.value)
            assertEquals("ok", callbacks().last().getStringExtra("id"))
            val event = shadowOf(app).broadcastIntents.last { it.getStringExtra(Api.EXTRA_ACTIVITY) == Block.Button.activity }
            val profile = PluginProtocol.configuration(app, Block.Button, mapOf("id" to "ok"))
            val output = PluginProtocol.execute(app, profile.setAction(Api.ACTION_QUERY_CONDITION).putExtras(event))
            assertEquals("1", output?.getString("%ti_value"))
        }
    }

    private fun send(json: String, extras: Spec = emptyMap(), authenticated: Boolean = true) {
        SendReceiver().onReceive(app, Intent("pl.nes0x.taskerislandintergration.SEND").apply {
            extras.forEach { (key, value) -> putExtra(key, value) }
            if (authenticated) putExtra("token", Store.token(app))
            putExtra("json", json)
        })
    }

    private fun callbacks() = shadowOf(app).broadcastIntents.filter { it.action == TaskerEvents.ACTION }
}
