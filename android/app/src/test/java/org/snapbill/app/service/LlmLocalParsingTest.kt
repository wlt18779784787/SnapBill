package org.snapbill.app.service

import org.junit.Assert.assertEquals
import org.junit.Test

class LlmLocalParsingTest {

    @Test
    fun splitsLunchAndTaxiIntoTwoClassifiedBills() {
        val bills = LocalBillParser.splitLocalBills("午餐 25、打车 30")
        assertEquals(2, bills.size)

        assertEquals(25.0, bills[0].amount, 0.001)
        assertEquals("餐饮", bills[0].category)
        assertEquals("午餐", bills[0].subcategory)
        assertEquals("午餐", bills[0].note)
        assertEquals("expense", bills[0].type)

        assertEquals(30.0, bills[1].amount, 0.001)
        assertEquals("交通", bills[1].category)
        assertEquals("打车", bills[1].subcategory)
        assertEquals("打车", bills[1].note)
    }

    @Test
    fun splitsThreeEventsSeparatedByChineseCommaAndNewline() {
        val bills = LocalBillParser.splitLocalBills("早餐 8，地铁 4\n咖啡 18")
        assertEquals(3, bills.size)
        assertEquals("早餐", bills[0].subcategory)
        assertEquals("公交地铁", bills[1].subcategory)
        assertEquals("饮品", bills[2].subcategory)
    }

    @Test
    fun ignoresDateAndTimeNumbersWhenReadingAmounts() {
        val bills = LocalBillParser.splitLocalBills("12月3日 8点 午餐 25、打车 30")
        assertEquals(2, bills.size)
        assertEquals(25.0, bills[0].amount, 0.001)
        assertEquals(30.0, bills[1].amount, 0.001)
    }

    @Test
    fun keywordClassifierHandlesIncomeAndCommonExpenses() {
        val salary = BillClassifier.classify("工资 8000", "expense", "其他", "")
        assertEquals("income", salary.type)
        assertEquals("工资", salary.category)
        assertEquals("工资", salary.subcategory)

        val medicine = BillClassifier.classify("药店买药 32", "expense", "其他", "")
        assertEquals("医疗", medicine.category)
        assertEquals("药品", medicine.subcategory)

        val rent = BillClassifier.classify("房租 2500", "expense", "其他", "")
        assertEquals("居住", rent.category)
        assertEquals("房租", rent.subcategory)
    }
}
