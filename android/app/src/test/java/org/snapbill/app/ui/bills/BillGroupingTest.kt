package org.snapbill.app.ui.bills

import org.junit.Assert.assertEquals
import org.junit.Test
import org.snapbill.app.data.Bill

class BillGroupingTest {
    private val expense = Bill(amount = 12.0, type = "expense", category = "餐饮",
        source = "manual", billTime = "2025-03-01 12:00")
    private val income = expense.copy(type = "income", amount = 20.0)
    private val previous = expense.copy(billTime = "2025-02-01 12:00")
    private val items = groupBills(listOf(expense, income, previous), daily = true)

    @Test fun sameDayOfDifferentMonthsHasSeparateTotals() {
        val headers = items.filterIsInstance<BillListItem.Header>()
        assertEquals(listOf("2025-03-01", "2025-02-01"), headers.map { it.key })
        assertEquals(listOf("支出 ¥12.00 · 收入 ¥20.00", "支出 ¥12.00"), headers.map { it.summary })
    }

    @Test fun collapseKeepsHeadersAndMapsVisibleRowToCorrectBill() {
        val visible = visibleBillItems(items, setOf("2025-03-01"))
        assertEquals(listOf(items[0], items[3], items[4]), visible)
        assertEquals(previous, (visible[2] as BillListItem.Row).bill)
        assertEquals(items, visibleBillItems(items, emptySet()))
    }
}
