package com.mux.carz.update

import android.Manifest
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
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.mux.carz.BuildConfig
import com.mux.carz.MainActivity
import com.mux.carz.R
import java.io.IOException

/** Looks for a new release a couple of times a day and tells the player once about each one. */
class UpdateJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Thread {
            try {
                ReleaseFeed.newerThan(BuildConfig.VERSION_NAME)?.let { announce(this, it.version) }
            } catch (_: IOException) {
                // Offline or GitHub unavailable: the next run tries again.
            }
            jobFinished(params, false)
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false

    companion object {
        private const val JOB = 1
        private const val CHANNEL = "updates"
        private const val PERIOD = 12L * 60 * 60 * 1000

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            // Scheduling again would restart the period every launch.
            if (scheduler.getPendingJob(JOB) != null) return
            scheduler.schedule(
                JobInfo.Builder(JOB, ComponentName(context, UpdateJob::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(PERIOD)
                    .build()
            )
        }

        private fun announce(context: Context, version: String) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
            if (prefs.getString("announced", null) == version) return
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Game updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            manager.notify(
                JOB,
                Notification.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("Carz $version is here")
                    .setContentText("Tap to open the game and update.")
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build()
            )
            prefs.edit().putString("announced", version).apply()
        }
    }
}
