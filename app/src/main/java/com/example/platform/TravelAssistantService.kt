package com.example.platform

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import java.util.concurrent.TimeUnit

object TravelNotificationHelper {
    const val CHANNEL_ID = "tourmate_assistant_alerts"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "TourMate Travel Nudges",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Leave-by countdowns, weather shifts, and bus platform alerts"
            }
            mgr.createNotificationChannel(channel)
        }
    }

    fun showNotification(context: Context, id: Int, title: String, message: String) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val openIntent = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_tourmate)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()

        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.notify(id, notification)
    }

    fun scheduleLeaveReminder(context: Context, title: String, message: String, delayMinutes: Long) {
        val data = Data.Builder()
            .putString(TravelReminderWorker.KEY_TITLE, title)
            .putString(TravelReminderWorker.KEY_MESSAGE, message)
            .build()

        val req = OneTimeWorkRequestBuilder<TravelReminderWorker>()
            .setInitialDelay(delayMinutes.coerceAtLeast(0L), TimeUnit.MINUTES)
            .setInputData(data)
            .build()

        WorkManager.getInstance(context).enqueue(req)
    }
}

class TravelReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: "TourMate Leave-By Nudge"
        val message = inputData.getString(KEY_MESSAGE) ?: "Leave in 20 minutes to reach your bus stand safely."
        TravelNotificationHelper.showNotification(applicationContext, 2001, title, message)
        return Result.success()
    }

    companion object {
        const val KEY_TITLE = "title"
        const val KEY_MESSAGE = "message"
    }
}

class TravelAssistantService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        TravelNotificationHelper.ensureChannel(this)
        val stopName = intent?.getStringExtra(EXTRA_STOP) ?: "Active Trip Guard"
        val leaveBy = intent?.getStringExtra(EXTRA_LEAVE_BY) ?: "Monitoring return buffer & weather"

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, TravelNotificationHelper.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_tourmate)
            .setContentTitle("TourMate Companion • $stopName")
            .setContentText(leaveBy)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(101, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(101, notification)
        }
        return START_NOT_STICKY
    }

    companion object {
        const val EXTRA_STOP = "extra_stop"
        const val EXTRA_LEAVE_BY = "extra_leave_by"

        fun start(context: Context, nextStop: String, leaveBy: String) {
            val intent = Intent(context, TravelAssistantService::class.java).apply {
                putExtra(EXTRA_STOP, nextStop)
                putExtra(EXTRA_LEAVE_BY, leaveBy)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TravelAssistantService::class.java))
        }
    }
}
