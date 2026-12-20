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
    val createdAt: String = "",
    val updatedAt: String = ""
)
