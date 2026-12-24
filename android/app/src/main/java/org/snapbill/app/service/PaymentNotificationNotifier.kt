package org.snapbill.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.PendingBill
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.util.formatMoney

object PaymentNotificationNotifier {
    const val CHANNEL_ID = "payment_confirmations_v2"
    private const val LEGACY_CHANNEL_ID = "payment_confirmations"
    const val SUMMARY_CHANNEL_ID = "payment_pending_summary"
    const val SUMMARY_ID = 90_001
    const val EXTRA_PENDING_ID = "pending_bill_id"
    const val ACTION_CONFIRM = "org.snapbill.app.action.CONFIRM_PAYMENT"
    const val ACTION_IGNORE = "org.snapbill.app.action.IGNORE_PAYMENT"
    const val ACTION_MODIFY = "org.snapbill.app.action.MODIFY_PAYMENT"
    const val ACTION_OPEN_PENDING = "org.snapbill.app.action.OPEN_PENDING"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val silentSoundUri = Uri.parse(
            "android.resource://${context.packageName}/raw/notification_silent"
        )
        val notificationAudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "支付记账确认",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "支付完成后确认是否记入秒记"
                    setSound(silentSoundUri, notificationAudioAttributes)
                    enableVibration(false)
                    enableLights(false)
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                }
            )
        }
        if (manager.getNotificationChannel(LEGACY_CHANNEL_ID) != null) {
            manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
        }
        if (manager.getNotificationChannel(SUMMARY_CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    SUMMARY_CHANNEL_ID,
                    "待确认账单提醒",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "显示待确认账单数量和入口"
                    setSound(null, null)
                    enableVibration(false)
                    enableLights(false)
                }
            )
        }
    }

    fun show(context: Context, pending: PendingBill) {
        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        if (!NotificationPermission.canPost(context, CHANNEL_ID)) return

        val contentIntent = actionIntent(context, ACTION_OPEN_PENDING, pending.id)
        // Do not call setSilent(true) here. Android suppresses the heads-up banner when a
        // notification is marked silent, regardless of channel importance. The HIGH channel
        // uses a silent WAV resource and disabled vibration to keep the banner quiet.
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bill)
            .setColor(ContextCompat.getColor(context, R.color.theme_blue))
            .setContentTitle("秒记 · ${pending.sourceApp}")
            .setContentText("${formatMoney(pending.amount)}  ${pending.merchant.ifBlank { "未识别商户" }}")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    buildString {
                        append(formatMoney(pending.amount))
                        append("  ")
                        append(pending.merchant.ifBlank { "未识别商户" })
                        append("\n")
                        append(pending.category)
                        if (pending.subcategory.isNotBlank()) append(" · ${pending.subcategory}")
                        append("  ·  ")
                        append(pending.paymentMethod)
                    }
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(0)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(PENDING_RETENTION_MS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_bill)
                    .setColor(ContextCompat.getColor(context, R.color.theme_blue))
                    .setContentTitle("秒记")
                    .setContentText("有一笔待确认账单")
                    .setContentIntent(contentIntent)
                    .setAutoCancel(true)
                    .build()
            )
            .setContentIntent(contentIntent)
            .setNumber(PendingBillService.count())
            .addAction(action(context, "确认记账", ACTION_CONFIRM, pending.id))
            .addAction(action(context, "修改", ACTION_MODIFY, pending.id))
            .addAction(action(context, "忽略", ACTION_IGNORE, pending.id))
            .build()
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        manager.notify(TAG, pending.id.toInt(), notification)
        updateSummary(context)
    }

    fun updateSummary(context: Context) {
        ensureChannel(context)
        val count = PendingBillService.count()
        val manager = NotificationManagerCompat.from(context)
        if (!NotificationPermission.canPost(context, SUMMARY_CHANNEL_ID)) return
        if (count <= 0) {
            manager.cancel(TAG, SUMMARY_ID)
            return
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_PENDING, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, SUMMARY_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, SUMMARY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bill)
            .setColor(ContextCompat.getColor(context, R.color.theme_blue))
            .setContentTitle("秒记待确认账单")
            .setContentText("有 $count 笔账单等待确认")
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setNumber(count)
            .setTimeoutAfter(PENDING_RETENTION_MS)
            .build()
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        manager.notify(TAG, SUMMARY_ID, notification)
    }

    fun cancel(context: Context, id: Long) {
        NotificationManagerCompat.from(context).cancel(TAG, id.toInt())
        updateSummary(context)
    }

    fun dismissBanner(context: Context, id: Long) {
        PendingBillService.markBannerDismissed(id)
        cancel(context, id)
    }

    fun cancelAll(context: Context) {
        NotificationManagerCompat.from(context).cancelAll()
        updateSummary(context)
    }

    private fun action(
        context: Context,
        title: String,
        action: String,
        id: Long
    ): NotificationCompat.Action = NotificationCompat.Action.Builder(
        R.drawable.ic_bill,
        title,
        actionIntent(context, action, id)
    ).setAuthenticationRequired(true).build()

    private fun actionIntent(context: Context, action: String, id: Long): PendingIntent {
        val intent = if (action == ACTION_OPEN_PENDING) {
            Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_PENDING, true)
            }
        } else {
            Intent(context, PaymentNotificationActionReceiver::class.java).apply {
                this.action = action
                putExtra(EXTRA_PENDING_ID, id)
            }
        }
        return if (action == ACTION_OPEN_PENDING) {
            PendingIntent.getActivity(
                context, id.toInt(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            PendingIntent.getBroadcast(
                context, (id * 10 + action.hashCode()).toInt(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }

    const val TAG = "payment_confirmation"
    private const val PENDING_RETENTION_MS = 30L * 24 * 60 * 60 * 1000
}

private object NotificationPermission {
    fun canPost(context: Context, channelId: String): Boolean {
        if (
            android.os.Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = context.getSystemService(NotificationManager::class.java)
                .getNotificationChannel(channelId)
            if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
                return false
            }
        }
        return true
    }
}
