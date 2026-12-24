package org.snapbill.app.data

data class Bill(
    val id: Long = 0L,
    val amount: Double,
    val type: String,
    val category: String,
    val subcategory: String = "",
    val merchant: String = "",
    val note: String = "",
    val paymentMethod: String = "",
    val source: String,
    val rawText: String = "",
    val billTime: String,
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
    const val FOOD = "餐饮"
    const val TRANSPORT = "交通"
    const val SHOPPING = "购物"
    const val ENTERTAINMENT = "娱乐"
    const val MEDICAL = "医疗"
    const val EDUCATION = "教育"
    const val HOUSING = "居住"
    const val COMMUNICATION = "通讯"
    const val SALARY = "工资"
    const val INVESTMENT = "投资"
    const val OTHER = "其他"

    val ALL: List<String> = listOf(
        FOOD, TRANSPORT, SHOPPING, ENTERTAINMENT, MEDICAL, EDUCATION,
        HOUSING, COMMUNICATION, SALARY, INVESTMENT, OTHER
    )

    fun isValid(name: String?): Boolean = name != null && ALL.contains(name)

    fun normalize(name: String?): String {
        val trimmed = name?.trim().orEmpty()
        return if (ALL.contains(trimmed)) trimmed else OTHER
    }
}

object SubCategories {
    const val UNCATEGORIZED = "未分类"

    val MAP: Map<String, List<String>> = linkedMapOf(
        Categories.FOOD to listOf(
            "早餐", "午餐", "晚餐", "外卖", "饮品", "零食", "买菜", "聚会", "其他"
        ),
        Categories.TRANSPORT to listOf(
            "公交地铁", "打车", "加油", "停车", "过路费", "车辆保养", "其他"
        ),
        Categories.SHOPPING to listOf(
            "生活日用品", "服饰鞋包", "数码家电", "美妆护肤", "家居", "其他"
        ),
        Categories.ENTERTAINMENT to listOf(
            "电影演出", "游戏", "运动健身", "会员订阅", "旅游", "其他"
        ),
        Categories.MEDICAL to listOf("药品", "门诊", "住院", "体检", "其他"),
        Categories.EDUCATION to listOf("学费", "书籍", "培训课程", "考试报名", "其他"),
        Categories.HOUSING to listOf("房租", "房贷", "水电气", "物业", "装修维修", "其他"),
        Categories.COMMUNICATION to listOf("话费", "宽带", "流量包", "其他"),
        Categories.SALARY to listOf("工资", "奖金", "加班费", "补贴", "其他"),
        Categories.INVESTMENT to listOf("理财收益", "股票基金", "利息", "分红", "其他"),
        Categories.OTHER to listOf("人情往来", "宠物", "公益捐赠", "其他")
    )

    fun forCategory(category: String): List<String> =
        MAP[Categories.normalize(category)] ?: emptyList()

    fun isValid(category: String, subcategory: String?): Boolean {
        val sub = subcategory?.trim().orEmpty()
        return sub.isNotEmpty() && forCategory(category).contains(sub)
    }

    fun normalize(category: String, subcategory: String?): String {
        val sub = subcategory?.trim().orEmpty()
        return if (forCategory(category).contains(sub)) sub else ""
    }

    fun displayName(subcategory: String?): String =
        subcategory?.trim().orEmpty().ifBlank { UNCATEGORIZED }
}
