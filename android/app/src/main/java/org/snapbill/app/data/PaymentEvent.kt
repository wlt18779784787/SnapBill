package org.snapbill.app.data

data class PaymentApp(
    val packageName: String,
    val label: String,
    val isGateway: Boolean = false
)

/**
 * Built-in page recognition targets. The list is intentionally limited to shopping and local
 * services where payment result pages are common; users can add other launchable apps locally.
 */
object PaymentApps {
    const val WECHAT = "com.tencent.mm"
    const val ALIPAY = "com.eg.android.AlipayGphone"
    const val UNIONPAY = "com.unionpay"
    const val TAOBAO = "com.taobao.taobao"
    const val DOUYIN = "com.ss.android.ugc.aweme"
    const val PINDUODUO = "com.xunmeng.pinduoduo"
    const val JD = "com.jingdong.app.mall"
    const val MEITUAN = "com.sankuai.meituan"
    const val DIANPING = "com.dianping.v1"
    const val XIAOHONGSHU = "com.xingin.xhs"
    const val ELEME = "me.ele"

    val GATEWAYS: List<PaymentApp> = listOf(
        PaymentApp(WECHAT, "微信", isGateway = true),
        PaymentApp(ALIPAY, "支付宝", isGateway = true)
    )

    val PAGE_DEFAULTS: List<PaymentApp> = listOf(
        PaymentApp(WECHAT, "微信", isGateway = true),
        PaymentApp(ALIPAY, "支付宝", isGateway = true),
        PaymentApp(UNIONPAY, "云闪付"),
        PaymentApp(MEITUAN, "美团"),
        PaymentApp(JD, "京东"),
        PaymentApp(DOUYIN, "抖音"),
        PaymentApp(PINDUODUO, "拼多多"),
        PaymentApp(TAOBAO, "淘宝")
    )

    val LEGACY_DEFAULTS: Set<String> = setOf(DIANPING, XIAOHONGSHU, ELEME)

    private val ALL = (GATEWAYS + PAGE_DEFAULTS).distinctBy { it.packageName }

    fun find(packageName: String): PaymentApp? =
        ALL.firstOrNull { it.packageName == packageName }

    fun label(packageName: String): String =
        find(packageName)?.label ?: packageName

    fun isGateway(packageName: String): Boolean =
        find(packageName)?.isGateway == true
}

object PaymentSourceKind {
    const val NOTIFICATION = "notification"
    const val ACCESSIBILITY = "accessibility"
}

data class PaymentSignalDraft(
    val amount: Double,
    val type: String,
    val category: String,
    val subcategory: String = "",
    val merchant: String = "",
    val note: String = "",
    val paymentMethod: String = "",
    val rawText: String = "",
    val billTime: String,
    val sourceKind: String,
    val eventKey: String,
    val transactionId: String = "",
    val scenePackage: String,
    val sceneApp: String,
    val gatewayPackage: String = "",
    val gatewayName: String = "",
    val occurredAtMs: Long,
    val fingerprint: String = ""
)

data class PaymentEventRecord(
    val id: Long = 0L,
    val eventKey: String,
    val secondaryEventKey: String = "",
    val transactionId: String = "",
    val fingerprint: String = "",
    val amount: Double,
    val type: String,
    val occurredAtMs: Long,
    val notificationSeen: Boolean = false,
    val accessibilitySeen: Boolean = false,
    val pendingId: Long = 0L,
    val billId: Long? = null,
    val status: String = "pending",
    val scenePackage: String = "",
    val gatewayPackage: String = "",
    val updatedAtSec: Long = 0L
)

data class PaymentCollectionResult(
    val pendingId: Long,
    val pending: PendingBill,
    val changed: Boolean,
    val shouldNotify: Boolean
)
