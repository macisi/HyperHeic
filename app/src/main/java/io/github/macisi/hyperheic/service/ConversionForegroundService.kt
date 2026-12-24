package io.github.macisi.hyperheic.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import io.github.macisi.hyperheic.HyperHeicApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ConversionForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val coordinator = (application as HyperHeicApp).conversionCoordinator

        if (intent?.action == ACTION_STOP) {
            coordinator.cancelConversion()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val current = coordinator.progress.value ?: ConversionProgress(
            currentIndex = 1,
            totalCount = 1,
            currentFileName = "",
            liveSavedBytes = 0L
        )
        val initialNotif = ConversionNotificationHelper.buildProgressNotification(this, current)
        runCatching {
            ServiceCompat.startForeground(
                this,
                ConversionNotificationHelper.NOTIF_ID_PROGRESS,
                initialNotif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        }.onFailure {
            stopSelf()
            return START_NOT_STICKY
        }

        if (observerJob == null) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            observerJob = serviceScope.launch {
                var sawActive = false
                coordinator.progress.collect { prog ->
                    if (prog != null) {
                        sawActive = true
                        val notif = ConversionNotificationHelper.buildProgressNotification(
                            this@ConversionForegroundService,
                            prog
                        )
                        nm.notify(ConversionNotificationHelper.NOTIF_ID_PROGRESS, notif)
                    } else if (sawActive) {
                        val finalSummary = coordinator.summary.value
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        if (finalSummary != null && !coordinator.isAppInForeground) {
                            val doneNotif = ConversionNotificationHelper.buildCompletionNotification(
                                this@ConversionForegroundService,
                                finalSummary
                            )
                            nm.notify(ConversionNotificationHelper.NOTIF_ID_DONE, doneNotif)
                        }
                        stopSelf()
                    }
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        observerJob?.cancel()
        observerJob = null
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "io.github.macisi.hyperheic.action.STOP_CONVERSION"
    }
}
