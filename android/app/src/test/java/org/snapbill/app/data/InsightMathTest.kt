package org.snapbill.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class InsightMathTest {
    @Test
    fun summarizeSortsExpenseCategoriesAndCalculatesPercentages() {
        val bills = listOf(
            Bill(amount = 80.0, type = "expense", category = "餐饮", source = "manual", billTime = "2026-12-23 12:00"),
            Bill(amount = 20.0, type = "expense", category = "交通", source = "manual", billTime = "2026-12-23 09:00"),
            Bill(amount = 5000.0, type = "income", category = "工资", source = "manual", billTime = "2026-12-10 09:00")
        )

        val (total, categories) = InsightMath.summarize(bills, "expense")

        assertEquals(100.0, total, 0.001)
        assertEquals("餐饮", categories.first().name)
        assertEquals(80, categories.first().percent)
        assertEquals(20, categories.last().percent)
    }

    @Test
    fun summarizeReturnsEmptyForMissingType() {
        val (total, categories) = InsightMath.summarize(emptyList(), "income")

        assertEquals(0.0, total, 0.001)
        assertEquals(emptyList<InsightCategory>(), categories)
    }
}
