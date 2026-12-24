package org.snapbill.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.PaymentSignalDraft
import org.snapbill.app.data.SmartBookkeepingSettings

/**
 * Optional fallback when a shopping app pays without posting a system notification. The service
 * only reads visible text on locally enabled apps, ignores editable/password nodes, never clicks
 * or types, and never stores the whole page.
 */
class PaymentAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val handler = Handler(Looper.getMainLooper())
    private val stateMachine = PaymentAccessibilityStateMachine()

    private var latestPackage = ""
    private var latestWindowId = -1
    private var scanScheduled = false

    private val scanRunnable = Runnable {
        scanScheduled = false
        scanLatestWindow()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        runCatching {
            val info = serviceInfo ?: return@runCatching
            info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            info.notificationTimeout = 180
            info.flags = info.flags or
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            serviceInfo = info
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            return
        }
        val packageName = event.packageName?.toString().orEmpty()
        if (!SmartBookkeepingSettings.shouldObserveAccessibility(packageName)) return
        if (!isScreenAvailable()) return

        latestPackage = packageName
        latestWindowId = event.windowId
        if (!scanScheduled) {
            scanScheduled = true
            handler.postDelayed(scanRunnable, SCAN_DEBOUNCE_MS)
        }
    }

    private fun scanLatestWindow() {
        if (latestPackage.isBlank()) return
        if (!SmartBookkeepingSettings.shouldObserveAccessibility(latestPackage)) return
        if (!isScreenAvailable()) return

        val root = findRoot(latestWindowId) ?: return
        val rootPackage = root.packageName?.toString().orEmpty()
        if (rootPackage != latestPackage) return
        val texts = collectSafeText(root)
        if (texts.isEmpty()) return

        val detection = stateMachine.observe(
            packageName = latestPackage,
            windowId = latestWindowId,
            rawTexts = texts,
            nowMs = System.currentTimeMillis()
        ) ?: return

        submitAndMaybeEnrich(detection)
    }

    private fun findRoot(windowId: Int): AccessibilityNodeInfo? {
        if (windowId >= 0) {
            runCatching {
                windows?.firstOrNull { it.id == windowId }?.root
            }.getOrNull()?.let { return it }
        }
        return rootInActiveWindow
    }

    private fun collectSafeText(root: AccessibilityNodeInfo): List<String> {
        val result = ArrayList<String>(48)
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.add(root to 0)
        var visited = 0
        while (stack.isNotEmpty() && visited < MAX_VISITED_NODES && result.size < 100) {
            val (node, depth) = stack.removeLast()
            visited++
            val className = node.className?.toString().orEmpty()
            if (node.isPassword || node.isEditable || className.contains("EditText", true)) {
                continue
            }
            val text = node.text?.toString()?.cleanNodeText().orEmpty()
            val description = node.contentDescription?.toString()?.cleanNodeText().orEmpty()
            if (text.isNotBlank()) result.add(text)
            if (description.isNotBlank() && description != text) result.add(description)

            if (depth < MAX_TREE_DEPTH) {
                for (index in node.childCount - 1 downTo 0) {
                    runCatching { node.getChild(index) }.getOrNull()?.let { child ->
                        stack.add(child to depth + 1)
                    }
                }
            }
        }
        return result.distinct().take(100)
    }

    private fun String.cleanNodeText(): String =
        replace(Regex("\\s+"), " ").trim().take(180)

    private fun submitAndMaybeEnrich(detection: AccessibilityPaymentDetection) {
        scope.launch {
            val appContext = applicationContext
            val result = PaymentEventCollector.collect(appContext, detection.signal)
            if (result?.shouldNotify == true) {
                PaymentNotificationNotifier.show(appContext, result.pending)
            }

            val needsEnrichment = detection.signal.category == "其他" ||
                detection.signal.merchant.isBlank() ||
                detection.signal.merchant == "其他"
            if (!needsEnrichment) return@launch
            val active = ModelConfigStore.getActiveModel() ?: return@launch
            val sanitized = PaymentPrivacySanitizer.sanitize(detection.sanitizedSnippet)
            val parsed = runCatching {
                LlmService.parseText(
                    active,
                    "这是支付结果页面的脱敏摘要，请只解析这一笔支出，不要推测缺失信息：\n$sanitized"
                ).firstOrNull()
            }.getOrNull() ?: return@launch

            val enriched = detection.signal.copy(
                category = detection.signal.category.takeUnless { it == "其他" }
                    ?: parsed.category.takeIf { it.isNotBlank() && it != "其他" }
                    ?: detection.signal.category,
                subcategory = detection.signal.subcategory.ifBlank {
                    parsed.subcategory.takeIf { it.isNotBlank() }.orEmpty()
                },
                merchant = parsed.merchant.trim().takeIf {
                    it.isNotBlank() && it != "其他" && detection.signal.merchant.isBlank()
                } ?: detection.signal.merchant,
                note = parsed.note.trim().ifBlank { detection.signal.note },
                type = detection.signal.type,
                amount = detection.signal.amount,
                billTime = detection.signal.billTime
            )
            PaymentEventCollector.collect(appContext, enriched)
        }
    }

    private fun isScreenAvailable(): Boolean {
        val power = getSystemService(PowerManager::class.java)
        if (power != null && !power.isInteractive) return false
        val keyguard = getSystemService(KeyguardManager::class.java)
        return keyguard == null || !keyguard.isKeyguardLocked
    }

    override fun onInterrupt() {
        handler.removeCallbacks(scanRunnable)
        scanScheduled = false
        stateMachine.reset()
    }

    override fun onDestroy() {
        handler.removeCallbacks(scanRunnable)
        scope.cancel()
        stateMachine.reset()
        super.onDestroy()
    }

    companion object {
        private const val SCAN_DEBOUNCE_MS = 320L
        private const val MAX_VISITED_NODES = 450
        private const val MAX_TREE_DEPTH = 28
    }
}
