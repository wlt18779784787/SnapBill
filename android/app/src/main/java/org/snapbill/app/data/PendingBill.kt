package org.snapbill.app.data

data class PendingBill(
    val id: Long = 0L,
    val amount: Double,
    val type: String,
    val category: String,
    val subcategory: String = "",
    val merchant: String = "",
    val note: String = "",
    val paymentMethod: String = "",
    val rawText: String = "",
    val billTime: String,
    val sourcePackage: String,
    val sourceApp: String,
    val notificationKey: String = "",
    val sourceKind: String = PaymentSourceKind.NOTIFICATION,
    val scenePackage: String = sourcePackage,
    val sceneApp: String = sourceApp,
    val gatewayPackage: String = "",
    val gatewayName: String = "",
    val transactionId: String = "",
    val eventKey: String = "",
    val userEdited: Boolean = false,
    val bannerDismissed: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = ""
)
