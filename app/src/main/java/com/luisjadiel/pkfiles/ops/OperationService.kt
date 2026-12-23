package com.luisjadiel.pkfiles.ops

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import com.luisjadiel.pkfiles.PkFilesApp
import com.luisjadiel.pkfiles.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Mantiene viva la app con una notificación de progreso mientras hay una operación larga. */
class OperationService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val ops = (application as PkFilesApp).ops
        if (intent?.action == ACTION_CANCEL) {
            ops.cancel()
            // Si el servicio solo se creó para cancelar, no debe quedarse encendido.
            if (job?.isActive != true) stopSelf(startId)
            return START_NOT_STICKY
        }
        ensureChannel()
        startForeground(NOTIFICATION_ID, build("Preparando…", 0, 0), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        job?.cancel()
        var lastShown = ""
        job = scope.launch {
            ops.state.collect { state ->
                if (state == null || state.finished) {
                    // Aviso de que terminó (o falló), para quien haya salido de la app.
                    if (state != null) {
                        getSystemService(NotificationManager::class.java).notify(
                            DONE_ID,
                            Notification.Builder(this@OperationService, CHANNEL_ID)
                                .setSmallIcon(R.drawable.ic_stat)
                                .setContentTitle(state.title)
                                .setContentText(state.error ?: "Terminado")
                                .setAutoCancel(true)
                                .setTimeoutAfter(60_000)
                                .build()
                        )
                    }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                    job?.cancel()
                } else {
                    // Solo se actualiza cuando cambia el porcentaje o el archivo, no en cada bloque copiado.
                    val percent = if (state.totalBytes > 0) state.doneBytes * 100 / state.totalBytes else 0
                    val shown = "$percent ${state.currentName}"
                    if (shown != lastShown) {
                        lastShown = shown
                        val manager = getSystemService(NotificationManager::class.java)
                        manager.notify(NOTIFICATION_ID, build(state.title + " " + state.currentName, state.doneBytes, state.totalBytes))
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Operaciones de archivos", NotificationManager.IMPORTANCE_LOW))
    }

    private fun build(text: String, done: Long, total: Long): Notification {
        val cancel = PendingIntent.getService(
            this, 0, Intent(this, OperationService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val percent = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("PkFiles")
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, percent, total <= 0)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Cancelar", cancel).build())
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "operations"
        private const val NOTIFICATION_ID = 42
        private const val DONE_ID = 43
        private const val ACTION_CANCEL = "com.luisjadiel.pkfiles.CANCEL"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, OperationService::class.java))
        }
    }
}
