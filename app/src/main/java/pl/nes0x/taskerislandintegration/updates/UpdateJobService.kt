package pl.nes0x.taskerislandintegration.updates

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import androidx.core.content.edit
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import pl.nes0x.taskerislandintegration.R
import pl.nes0x.taskerislandintergration.UpdateJobService

internal object UpdateNotifications {
    private const val UPDATE_ID = 110
    private const val CHANNEL = "app_updates"

    fun scheduled(context: Context): Boolean =
        requireNotNull(context.getSystemService(JobScheduler::class.java)).getPendingJob(UPDATE_ID) != null

    fun allowed(context: Context): Boolean {
        val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun schedule(context: Context): Boolean {
        if (!allowed(context)) return false
        val job = JobInfo.Builder(UPDATE_ID, ComponentName(context, UpdateJobService::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(TimeUnit.DAYS.toMillis(1))
            .setPersisted(true)
            .build()
        return requireNotNull(context.getSystemService(JobScheduler::class.java)).schedule(job) == JobScheduler.RESULT_SUCCESS
    }

    fun cancel(context: Context) {
        requireNotNull(context.getSystemService(JobScheduler::class.java)).cancel(UPDATE_ID)
        requireNotNull(context.getSystemService(NotificationManager::class.java)).cancel(UPDATE_ID)
    }

    fun notifyOnce(context: Context, version: String) {
        val preferences = context.getSharedPreferences(CHANNEL, Context.MODE_PRIVATE)
        if (!allowed(context) || preferences.getString("lastNotified", null) == version) return
        val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL, context.getString(R.string.update_channel_name), NotificationManager.IMPORTANCE_DEFAULT
        ))
        val openRelease = PendingIntent.getActivity(context, 0, releaseIntent(version), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_update)
            .setContentTitle(context.getString(R.string.update_notification_title, version))
            .setContentText(context.getString(R.string.update_notification_text))
            .setContentIntent(openRelease)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(UPDATE_ID, notification)
            preferences.edit { putString("lastNotified", version) }
        } catch (_: SecurityException) {
            // Permission may have been revoked during the check.
        }
    }
}

abstract class UpdateJobServiceBase : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var runningCheck: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        if (!UpdateNotifications.allowed(this)) return false
        runningCheck = scope.launch {
            val result = withContext(Dispatchers.IO) { checkForUpdate(installedVersion()) }
            if (UpdateNotifications.scheduled(this@UpdateJobServiceBase)) {
                result.getOrNull()?.let { UpdateNotifications.notifyOnce(this@UpdateJobServiceBase, it) }
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        runningCheck?.cancel()
        return false
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
