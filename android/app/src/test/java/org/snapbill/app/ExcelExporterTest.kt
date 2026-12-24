package org.snapbill.app

import org.junit.Assert.assertTrue
import org.junit.Test
import org.snapbill.app.data.Bill
import org.snapbill.app.util.ExcelExporter
import java.io.File

class ExcelExporterTest {

    @Test
    fun buildsReadableWorkbook() {
        val bills = listOf(
            Bill(
                id = 1, amount = 25.5, type = "expense", category = "餐饮",
                subcategory = "午餐", merchant = "星巴克", note = "午饭", source = "text",
                rawText = "午饭 25.5", billTime = "2026-12-19 12:30"
            ),
            Bill(
                id = 2, amount = 5000.0, type = "income", category = "工资",
                merchant = "", note = "12月工资", source = "image",
                rawText = "", billTime = "2026-12-10 09:00"
            ),
            Bill(
                id = 3, amount = 8.0, type = "expense", category = "交通",
                merchant = "", note = "地铁 & <测试>", source = "text",
                rawText = "", billTime = "2026-12-19 08:15"
            )
        )
        val bytes = ExcelExporter.buildBytes(bills, "2026年12月")
        assertTrue(bytes.isNotEmpty())
        val out = File("build/tmp/test-export.xlsx")
        out.parentFile?.mkdirs()
        out.writeBytes(bytes)
    }
}
