package pl.nes0x.taskerislandintegration.ui

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintegration.builder.BuilderState
import pl.nes0x.taskerislandintegration.builder.impact
import pl.nes0x.taskerislandintegration.builder.islandSettingsIntent
import pl.nes0x.taskerislandintegration.builder.reviewMessages
import pl.nes0x.taskerislandintegration.builder.feedback.warnings
import pl.nes0x.taskerislandintegration.host.Connection
import pl.nes0x.taskerislandintegration.host.ESSENTIALS
import pl.nes0x.taskerislandintegration.host.EssentialsHost
import pl.nes0x.taskerislandintegration.host.Publisher
import pl.nes0x.taskerislandintegration.host.connectionState
import pl.nes0x.taskerislandintegration.island.CommandResult
import pl.nes0x.taskerislandintegration.host.Delivery
import pl.nes0x.taskerislandintegration.host.Dispatch
import pl.nes0x.taskerislandintegration.island.IslandCommand

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FeedbackTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun reviewDoesNotRepeatASuccessfulSendForItsFollowUp() {
        val sent = CommandResult(Dispatch(Delivery.SENT), saved = true, followUp = Dispatch(Delivery.SENT))
        assertEquals(listOf(context.getString(R.string.review_sent_short)), sent.reviewMessages(context))
        val failed = sent.copy(followUp = Dispatch(Delivery.FAILED))
        assertEquals(
            listOf(
                context.getString(R.string.review_sent_short),
                context.getString(R.string.review_follow_up_short, Delivery.FAILED.message(context)),
            ),
            failed.reviewMessages(context),
        )
        val onlyLocal = CommandResult(Dispatch(Delivery.OFFLINE), saved = true)
        assertEquals(listOf(context.getString(R.string.review_saved_offline)), onlyLocal.reviewMessages(context))
    }

    @Test fun connectionDistinguishesApprovalFromAnActiveSession() {
        val installed = EssentialsHost(Publisher.UNKNOWN, "1", 1)
        assertEquals(Connection.MISSING, connectionState(installed.copy(publisher = Publisher.ABSENT), false, false, false))
        assertEquals(Connection.APPROVAL, connectionState(installed, false, false, false))
        assertEquals(Connection.VERIFY_ACCESS, connectionState(installed, false, true, false))
        assertEquals(Connection.DISCONNECTED, connectionState(installed, false, true, true))
        assertEquals(Connection.CONNECTED, connectionState(installed, true, true, true))
    }

    @Test fun confirmationUsesActualReplacementRulesWithoutExposingContent() {
        val existing = listOf(mapOf("key" to "previous", "exp_body" to "private"))
        val command = IslandCommand.parse(context, mapOf("kind" to "attach", "key" to "new", "token" to "secret"))
        val impact = command.impact(context, 0) { existing }
        assertTrue("previous" in impact)
        assertFalse("private" in impact || "secret" in impact)
        assertNotEquals(IslandCommand.parse(context, mapOf("action" to "clear")).clearTargets,
            IslandCommand.parse(context, mapOf("action" to "clear", "kind" to "item")).clearTargets)
    }

    @Test fun warningsUseValuesBeforeInactiveFieldsAreFiltered() {
        val draft = BuilderState()
        draft.setField("key", "sample")
        assertTrue(draft.warnings(context, false).isEmpty())
        draft.importJson(context, """{"key":"sample","text":"a","text2":"b","emoji":"x","peek":true,"expand":true,"expanded":true}""")
        assertFalse("text2" in draft.buildConfiguration())
        assertFalse("peek" in draft.buildConfiguration())
        assertEquals(2, draft.warnings(context, false).size)
        draft.setField("emoji", "")
        draft.setField("expand", "")
        assertTrue(draft.warnings(context, false).isEmpty())
        draft.setField("line_visible", "false")
        assertEquals(listOf(Delivery.NO_LINE.message(context)), draft.warnings(context, false))
        draft.importJson(context, """{"key":"sample","kind":"brief","page":false,"exp_buttons":"OK=ok"}""")
        assertEquals(1, draft.warnings(context, false).size)
        draft.setField("page", "true")
        assertTrue(draft.warnings(context, false).isEmpty())
    }

    @Test fun settingsRoutesAreScopedAndContainNoEntryData() {
        mapOf("item" to "island", "brief" to "island/island_brief_enabled",
            "attach" to "island-placement/island_attachments").forEach { (kind, path) ->
            val intent = islandSettingsIntent(kind)
            assertEquals(ESSENTIALS, intent.`package`)
            assertEquals("essentials://open/$path", intent.dataString)
            assertNull(intent.extras)
        }
    }
}
