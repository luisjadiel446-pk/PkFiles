package com.luisjadiel.pkfiles.alerts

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
import android.os.Environment
import android.os.StatFs
import com.luisjadiel.pkfiles.MainActivity
import com.luisjadiel.pkfiles.PkFilesApp
import com.luisjadiel.pkfiles.R
import com.luisjadiel.pkfiles.data.Alerts
import com.luisjadiel.pkfiles.data.Format
import java.io.File
import kotlin.concurrent.thread

/** Revisa cada 15 minutos (el mínimo de Android) el espacio libre y las descargas nuevas. */
class AlertsJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        thread {
            runCatching { check(this) }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = false

    companion object {
        private const val JOB_ID = 7

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            // Si ya está programado no se toca: volver a programarlo reinicia la cuenta.
            if (scheduler.getPendingJob(JOB_ID) != null) return
            scheduler.schedule(
                JobInfo.Builder(JOB_ID, ComponentName(context, AlertsJob::class.java))
                    .setPeriodic(15 * 60 * 1000L)
                    .setPersisted(true)
                    .build()
            )
        }

        /** También se llama al abrir la app, para fijar el punto de partida cuanto antes. */
        @Synchronized
        fun check(context: Context) {
            if (!Environment.isExternalStorageManager()) return
            val settings = (context.applicationContext as PkFilesApp).settings
            val prefs = context.getSharedPreferences("alerts", Context.MODE_PRIVATE)
            val root = Environment.getExternalStorageDirectory()

            if (settings.alertLowSpace) {
                val stat = StatFs(root.path)
                val result = Alerts.lowSpace(stat.availableBytes, stat.totalBytes, prefs.getBoolean("warned_space", false))
                prefs.edit().putBoolean("warned_space", result.warned).apply()
                if (result.notify) {
                    notify(context, "space", "Poco espacio libre", 101, "Quedan ${Format.size(stat.availableBytes)} libres", root.path)
                }
            }

            val downloads = File(root, "Download")
            val current = downloads.listFiles()?.filter { it.isFile }?.map { it.name }?.toSet() ?: return
            val seen = prefs.getStringSet("seen_downloads", null)
            prefs.edit().putStringSet("seen_downloads", HashSet(current)).apply()
            // La primera vez solo se toma nota de lo que ya había.
            if (seen == null || !settings.alertDownloads) return
            val fresh = Alerts.newDownloads(current, seen)
            if (fresh.isNotEmpty()) {
                val title = if (fresh.size == 1) "Nueva descarga" else "${fresh.size} descargas nuevas"
                notify(context, "downloads", "Descargas nuevas", 102, fresh.take(3).joinToString(", ") , downloads.path, title)
            }
        }

        private fun notify(
            context: Context, channel: String, channelName: String, id: Int, text: String, folder: String,
            title: String = channelName
        ) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(channel, channelName, NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(
                context, id,
                Intent(context, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_OPEN_PATH, folder)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            manager.notify(
                id,
                Notification.Builder(context, channel)
                    .setSmallIcon(R.drawable.ic_stat)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build()
            )
        }
    }
}
