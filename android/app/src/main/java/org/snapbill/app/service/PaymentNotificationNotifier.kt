package org.snapbill.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.PendingBill
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.util.formatMoney

object PaymentNotificationNotifier {
    const val CHANNEL_ID = "payment_confirmations"
    const val SUMMARY_ID = 90_001
    const val EXTRA_PENDING_ID = "pending_bill_id"
    const val ACTION_CONFIRM = "org.snapbill.app.action.CONFIRM_PAYMENT"
    const val ACTION_IGNORE = "org.snapbill.app.action.IGNORE_PAYMENT"
    const val ACTION_MODIFY = "org.snapbill.app.action.MODIFY_PAYMENT"
    const val ACTION_OPEN_PENDING = "org.snapbill.app.action.OPEN_PENDING"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "支付记账确认",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "支付完成后确认是否记入秒记"
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
            }
        )
    }

    fun show(context: Context, pending: PendingBill) {
        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        if (!NotificationPermission.canPost(context)) return

        val contentIntent = actionIntent(context, ACTION_OPEN_PENDING, pending.id)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bill)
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
            .setSilent(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_bill)
                    .setContentTitle("秒记")
                    .setContentText("有一笔待确认账单")
                    .setSilent(true)
                    .build()
            )
            .setContentIntent(contentIntent)
            .setNumber(PendingBillService.count())
            .addAction(action(context, "确认记账", ACTION_CONFIRM, pending.id))
            .addAction(action(context, "修改", ACTION_MODIFY, pending.id))
            .addAction(action(context, "忽略", ACTION_IGNORE, pending.id))
            .build()
        manager.notify(TAG, pending.id.toInt(), notification)
        updateSummary(context)
    }

    fun updateSummary(context: Context) {
        ensureChannel(context)
        val count = PendingBillService.count()
        val manager = NotificationManagerCompat.from(context)
        if (!NotificationPermission.canPost(context)) return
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
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bill)
            .setContentTitle("秒记待确认账单")
            .setContentText("有 $count 笔账单等待确认")
            .setContentIntent(pendingIntent)
            .setSilent(true)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setNumber(count)
            .setGroup(GROUP)
            .build()
        manager.notify(TAG, SUMMARY_ID, notification)
    }

    fun cancel(context: Context, id: Long) {
        NotificationManagerCompat.from(context).cancel(TAG, id.toInt())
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
    private const val GROUP = "pending_bills"
}

private object NotificationPermission {
    fun canPost(context: Context): Boolean =
        android.os.Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
}
