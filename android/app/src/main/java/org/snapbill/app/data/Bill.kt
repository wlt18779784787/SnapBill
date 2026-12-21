package org.snapbill.app.data

data class Bill(
    val id: Long = 0L,
    val amount: Double,
    val type: String,          // "expense" or "income"
    val category: String,
    val subcategory: String = "",
    val merchant: String = "",
    val note: String = "",
    val paymentMethod: String = "",
    val source: String,        // "text", "image", "manual", "notification" or "accessibility"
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

object SubCategories {
    const val UNCATEGORIZED = "未分类"

    val MAP: Map<String, List<String>> = linkedMapOf(
        "餐饮" to listOf("早餐", "午餐", "晚餐", "外卖", "饮品", "零食", "买菜", "聚餐", "其他"),
        "交通" to listOf("公交地铁", "打车", "加油", "停车", "过路费", "车辆保养", "其他"),
        "购物" to listOf("生活日用品", "服饰鞋包", "数码家电", "美妆护肤", "家居", "其他"),
        "娱乐" to listOf("电影演出", "游戏", "运动健身", "会员订阅", "旅游", "其他"),
        "医疗" to listOf("药品", "门诊", "住院", "体检", "其他"),
        "教育" to listOf("学费", "书籍", "培训课程", "考试报名", "其他"),
        "居住" to listOf("房租", "房贷", "水电燃气", "物业", "装修维修", "其他"),
        "通讯" to listOf("话费", "宽带", "流量包", "其他"),
        "工资" to listOf("工资", "奖金", "加班费", "补贴", "其他"),
        "投资" to listOf("理财收益", "股票基金", "利息", "分红", "其他"),
        "其他" to listOf("人情往来", "宠物", "公益捐赠", "其他")
    )

    fun forCategory(category: String): List<String> =
        MAP[Categories.normalize(category)] ?: emptyList()

    fun isValid(category: String, subcategory: String?): Boolean {
        val sub = subcategory?.trim().orEmpty()
        return sub.isNotEmpty() && forCategory(category).contains(sub)
    }

    /** Keeps a valid subcategory for the category, otherwise returns "". */
    fun normalize(category: String, subcategory: String?): String {
        val sub = subcategory?.trim().orEmpty()
        return if (forCategory(category).contains(sub)) sub else ""
    }

    fun displayName(subcategory: String?): String =
        subcategory?.trim().orEmpty().ifBlank { UNCATEGORIZED }
}
