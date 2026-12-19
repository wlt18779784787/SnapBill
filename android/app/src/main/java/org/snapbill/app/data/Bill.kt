package org.snapbill.app.data

data class Bill(
    val id: Long = 0L,
    val amount: Double,
    val type: String,          // "expense" or "income"
    val category: String,
    val merchant: String = "",
    val note: String = "",
    val source: String,        // "text" or "image"
    val rawText: String = "",
    val billTime: String,      // YYYY-MM-DD HH:mm
    val createdAt: String = "",
    val updatedAt: String = ""
)

data class CategoryStat(
    val category: String,
    val income: Double,
    val expense: Double
) {
    val total: Double get() = income + expense
}

object Categories {
    val ALL: List<String> = listOf(
        "餐饮", "交通", "购物", "娱乐", "医疗", "教育",
        "居住", "通讯", "工资", "投资", "其他"
    )

    fun isValid(name: String?): Boolean = name != null && ALL.contains(name)

    fun normalize(name: String?): String {
        val trimmed = name?.trim().orEmpty()
        return if (ALL.contains(trimmed)) trimmed else "其他"
    }
}
