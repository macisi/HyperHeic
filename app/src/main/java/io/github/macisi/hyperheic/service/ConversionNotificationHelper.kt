package io.github.macisi.hyperheic.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import io.github.macisi.hyperheic.MainActivity
import io.github.macisi.hyperheic.R
import io.github.macisi.hyperheic.core.FormatUtils
import io.github.macisi.hyperheic.model.BatchConversionSummary
import org.json.JSONObject

object ConversionNotificationHelper {
    const val CHANNEL_PROGRESS = "hyperheic_conversion_progress"
    const val CHANNEL_DONE = "hyperheic_conversion_done"
    const val NOTIF_ID_PROGRESS = 1001
    const val NOTIF_ID_DONE = 1002

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val progressChannel = NotificationChannel(
            CHANNEL_PROGRESS,
            context.getString(R.string.notif_channel_progress_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_progress_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val doneChannel = NotificationChannel(
            CHANNEL_DONE,
            context.getString(R.string.notif_channel_done_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_done_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        manager.createNotificationChannel(progressChannel)
        manager.createNotificationChannel(doneChannel)
    }

    fun buildProgressNotification(
        context: Context,
        progress: ConversionProgress
    ): Notification {
        ensureChannels(context)
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            context,
            1,
            Intent(context, ConversionForegroundService::class.java).apply {
                action = ConversionForegroundService.ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = context.getString(R.string.progress_title, progress.currentIndex, progress.totalCount)
        val savedText = FormatUtils.formatSize(progress.liveSavedBytes)
        val contentText = context.getString(
            R.string.notif_progress_text,
            savedText,
            progress.currentFileName
        )
        val completed = (progress.currentIndex - 1).coerceIn(0, progress.totalCount)
        val total = progress.totalCount.coerceAtLeast(1)

        return if (Build.VERSION.SDK_INT >= 36) {
            val stopAction = Notification.Action.Builder(
                null,
                context.getString(R.string.action_stop),
                stopIntent
            ).build()

            val style = Notification.ProgressStyle()
                .addProgressSegment(Notification.ProgressStyle.Segment(total))
                .setProgress(completed)
                .setStyledByProgress(true)

            val builder = Notification.Builder(context, CHANNEL_PROGRESS)
                .setSmallIcon(R.drawable.ic_stat_hyperheic)
                .setContentTitle(title)
                .setContentText(contentText)
                .setContentIntent(contentIntent)
                .addAction(stopAction)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShortCriticalText("${progress.currentIndex}/$total")
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setStyle(style)

            if (Build.VERSION.SDK_INT_FULL >= Build.VERSION_CODES_FULL.BAKLAVA_1) {
                builder.setRequestPromotedOngoing(true)
            }

            val notification = builder.build()

            attachXiaomiFocusParam(
                notification = notification,
                title = title,
                content = savedText,
                chipText = "${progress.currentIndex}/$total",
                progressPercent = ((completed * 100f) / total).toInt().coerceIn(0, 100)
            )
            notification
        } else {
            NotificationCompat.Builder(context, CHANNEL_PROGRESS)
                .setSmallIcon(R.drawable.ic_stat_hyperheic)
                .setContentTitle(title)
                .setContentText(contentText)
                .setContentIntent(contentIntent)
                .addAction(0, context.getString(R.string.action_stop), stopIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setProgress(total, completed, false)
                .build()
        }
    }

    fun buildCompletionNotification(
        context: Context,
        summary: BatchConversionSummary
    ): Notification {
        ensureChannels(context)
        val contentIntent = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (summary.cancelled) {
            context.getString(R.string.summary_title_stopped)
        } else {
            context.getString(R.string.summary_title_done)
        }
        val body = when {
            summary.succeededCount > 0 -> context.getString(
                R.string.notif_done_text,
                summary.succeededCount,
                FormatUtils.formatSize(summary.savedBytes),
                summary.savedPercent
            )
            summary.failedCount == 0 && summary.skippedLargerCount > 0 -> context.getString(
                R.string.summary_all_optimal
            )
            summary.failedCount == 0 && summary.skippedMotionCount > 0 -> context.getString(
                R.string.error_skipped_motion_photo
            )
            else -> context.getString(R.string.error_convert_failed)
        }

        return NotificationCompat.Builder(context, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_hyperheic)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setSilent(true)
            .build()
    }

    /**
     * Best-effort HyperOS Super Island / Focus Notification hint.
     * Kept compact (<1 KB); non-whitelisted builds gracefully ignore this and use
     * standard Android 16+ Live Updates promotion.
     */
    private fun attachXiaomiFocusParam(
        notification: Notification,
        title: String,
        content: String,
        chipText: String,
        progressPercent: Int
    ) {
        try {
            val island = JSONObject().apply {
                put("islandProperty", 1)
                put(
                    "smallIslandArea",
                    JSONObject().apply {
                        put("highlightText", chipText)
                    }
                )
                put(
                    "bigIslandArea",
                    JSONObject().apply {
                        put("leftTitle", title)
                        put("rightText", content)
                        put("progress", progressPercent)
                    }
                )
            }
            val paramV2 = JSONObject().apply {
                put("business", "hyperheic_convert")
                put("updatable", true)
                put("timeout", 30)
                put("cancel", false)
                put("param_island", island)
            }
            val root = JSONObject().apply {
                put("param_v2", paramV2)
            }
            notification.extras.putString("miui.focus.param", root.toString())
        } catch (_: Throwable) {
        }
    }
}
