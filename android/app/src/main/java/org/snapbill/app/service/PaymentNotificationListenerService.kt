package org.snapbill.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.PaymentSignalDraft
import org.snapbill.app.data.PaymentSourceKind
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.data.SmartBookkeepingSettings

class PaymentNotificationListenerService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val packageName = sbn.packageName ?: return
        if (!SmartBookkeepingSettings.shouldListen(packageName)) return
        // Avoid turning an old active notification into a new bill when the listener is enabled.
        if (System.currentTimeMillis() - sbn.postTime > MAX_NOTIFICATION_AGE_MS) return
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val extraText = collectExtraText(sbn, extras)
        val raw = PaymentNotificationParser.rawText(title, text, bigText, subText, extraText)
        if (!PaymentNotificationParser.isCandidate(raw)) return
        if (!PaymentNotificationParser.hasAmount(raw)) return

        scope.launch {
            val local = PaymentNotificationParser.parse(
                context = applicationContext,
                packageName = packageName,
                title = title,
                text = text,
                bigText = bigText,
                subText = subText,
                postTime = sbn.postTime,
                extraText = extraText
            )
            val draft = local ?: parseWithConfiguredModel(packageName, raw, sbn.postTime)
            if (draft != null) submitDraft(draft, sbn.key, sbn.postTime)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName != packageName) return
        if (sbn.tag != PaymentNotificationNotifier.TAG) return
        PendingBillService.markBannerDismissed(sbn.id.toLong())
    }

    private fun collectExtraText(
        sbn: StatusBarNotification,
        extras: android.os.Bundle
    ): String {
        val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()
        val bigTitle = extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()
        val textLines = runCatching {
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                ?.mapNotNull { item -> item?.toString()?.trim()?.takeIf(String::isNotBlank) }
                ?.joinToString("\n")
                .orEmpty()
        }.getOrDefault("")
        val ticker = sbn.notification.tickerText?.toString()
        return listOfNotNull(summaryText, bigTitle, textLines, ticker)
            .mapNotNull { it.trim().takeIf(String::isNotBlank) }
            .joinToString("\n")
    }

    private fun parseWithConfiguredModel(
        packageName: String,
        raw: String,
        postTime: Long
    ): PaymentNotificationDraft? {
        val active = ModelConfigStore.getActiveModel() ?: return null
        val parsed = runCatching {
            LlmService.parseText(active, "这是支付平台通知，请只解析这笔交易：\n$raw")
                .firstOrNull()
        }.getOrNull() ?: return null
        return PaymentNotificationParser.fromLlm(
            context = applicationContext,
            packageName = packageName,
            raw = raw,
            parsed = parsed,
            postTime = postTime
        )
    }

    private fun submitDraft(
        draft: PaymentNotificationDraft,
        notificationKey: String,
        postTime: Long
    ) {
        val signal = PaymentSignalDraft(
            amount = draft.amount,
            type = draft.type,
            category = draft.category,
            subcategory = draft.subcategory,
            merchant = draft.merchant,
            note = draft.note,
            paymentMethod = draft.paymentMethod,
            rawText = draft.rawText,
            billTime = draft.billTime,
            sourceKind = PaymentSourceKind.NOTIFICATION,
            eventKey = "n:${notificationKey.ifBlank {
                "${draft.sourcePackage}:$postTime:${draft.amount}:${draft.merchant.hashCode()}"
            }}",
            transactionId = draft.transactionId,
            scenePackage = draft.sourcePackage,
            sceneApp = draft.sourceApp,
            gatewayPackage = draft.sourcePackage,
            gatewayName = draft.sourceApp,
            occurredAtMs = postTime
        )
        val result = PaymentEventCollector.collect(applicationContext, signal) ?: return
        if (result.shouldNotify) {
            PaymentNotificationNotifier.show(applicationContext, result.pending)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val MAX_NOTIFICATION_AGE_MS = 10 * 60 * 1000L
    }
}
