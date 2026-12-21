package pl.nes0x.taskerislandintegration.updates

import android.app.NotificationManager
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import pl.nes0x.taskerislandintegration.R

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateNotificationsTest {
    @Test fun schedulesOnlyOnRequestAndDoesNotRepeatDismissedVersion() {
        val context = RuntimeEnvironment.getApplication()
        val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
        assertFalse(UpdateNotifications.scheduled(context))
        shadowOf(manager).setNotificationsEnabled(false)
        assertFalse(UpdateNotifications.schedule(context))
        shadowOf(manager).setNotificationsEnabled(true)
        assertTrue(UpdateNotifications.schedule(context))
        assertTrue(UpdateNotifications.scheduled(context))
        UpdateNotifications.notifyOnce(context, "2.0")
        val notification = manager.activeNotifications.single().notification
        assertEquals(context.getString(R.string.update_notification_title, "2.0"), notification.extras.getString("android.title"))
        assertEquals(context.getString(R.string.update_notification_text), notification.extras.getString("android.text"))
        assertEquals("https://github.com/Nes0x/TaskerIslandIntegration/releases/tag/v2.0",
            shadowOf(notification.contentIntent).savedIntent.dataString)
        manager.cancelAll()
        UpdateNotifications.notifyOnce(context, "2.0")
        assertTrue(manager.activeNotifications.isEmpty())
        UpdateNotifications.notifyOnce(context, "2.1")
        assertEquals(1, manager.activeNotifications.size)
        UpdateNotifications.cancel(context)
        assertFalse(UpdateNotifications.scheduled(context))
        assertTrue(manager.activeNotifications.isEmpty())
    }
}
