package org.snapbill.app.data

data class InsightCategory(
    val name: String,
    val amount: Double,
    val percent: Int
)

object InsightMath {
    fun summarize(bills: List<Bill>, type: String): Pair<Double, List<InsightCategory>> {
        val filtered = bills.filter { it.type == type }
        val total = filtered.sumOf { it.amount }
        val categories = filtered
            .groupBy { it.category }
            .map { (name, items) -> name to items.sumOf { it.amount } }
            .sortedByDescending { it.second }
            .map { (name, amount) ->
                val percent = if (total > 0.0) (amount / total * 100).toInt().coerceIn(1, 100) else 0
                InsightCategory(name, amount, percent)
            }
        return total to categories
    }
}
