package org.snapbill.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.snapbill.app.MainActivity
import org.snapbill.app.data.PendingBillService

class PaymentNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingId = intent.getLongExtra(PaymentNotificationNotifier.EXTRA_PENDING_ID, 0L)
        if (pendingId <= 0L) return
        when (intent.action) {
            PaymentNotificationNotifier.ACTION_CONFIRM -> {
                PendingBillService.confirm(pendingId)
                PaymentNotificationNotifier.cancel(context, pendingId)
            }
            PaymentNotificationNotifier.ACTION_IGNORE -> {
                PaymentNotificationNotifier.dismissBanner(context, pendingId)
            }
            PaymentNotificationNotifier.ACTION_MODIFY -> {
                PaymentNotificationNotifier.cancel(context, pendingId)
                val open = Intent(context, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_OPEN_PENDING_ID, pendingId)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                context.startActivity(open)
            }
        }
    }
}
