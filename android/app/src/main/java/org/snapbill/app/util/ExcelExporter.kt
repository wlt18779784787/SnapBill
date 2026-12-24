package org.snapbill.app.util

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import org.snapbill.app.data.Bill
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val CELL_STYLE_NORMAL = 0
private const val CELL_STYLE_HEADER = 1
private const val CELL_STYLE_NUMBER = 2

private sealed class XlsxCell {
    data class Text(val value: String, val style: Int = CELL_STYLE_NORMAL) : XlsxCell()
    data class Number(
        val value: Double,
        val style: Int = CELL_STYLE_NUMBER
    ) : XlsxCell()
}

private data class XlsxSheet(
    val name: String,
    val widths: List<Int>,
    val rows: List<List<XlsxCell>>
)

/** Builds a minimal, standard .xlsx workbook without external libraries. */
object ExcelExporter {

    const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    fun buildBytes(bills: List<Bill>, rangeLabel: String): ByteArray {
        val detailRows = ArrayList<List<XlsxCell>>()
        detailRows += listOf(
            header("日期"),
            header("时间"),
            header("类型"),
            header("分类"),
            header("子分类"),
            header("金额(元)"),
            header("商家"),
            header("支付方式"),
            header("备注"),
            header("来源"),
            header("原始描述")
        )
        bills.forEach { bill ->
            detailRows += listOf(
                XlsxCell.Text(bill.billTime.take(10)),
                XlsxCell.Text(
                    if (bill.billTime.length >= 16) bill.billTime.substring(11, 16) else ""
                ),
                XlsxCell.Text(if (bill.type == "income") "收入" else "支出"),
                XlsxCell.Text(bill.category),
                XlsxCell.Text(bill.subcategory.ifBlank { "未分类" }),
                XlsxCell.Number(bill.amount),
                XlsxCell.Text(bill.merchant),
                XlsxCell.Text(bill.paymentMethod),
                XlsxCell.Text(bill.note),
                XlsxCell.Text(
                    when (bill.source) {
                        "image" -> "图片"
                        "manual" -> "手动"
                        "notification" -> "支付通知"
                        "accessibility" -> "页面识别"
                        else -> "文字"
                    }
                ),
                XlsxCell.Text(bill.rawText)
            )
        }

        val daily = bills.groupBy { it.billTime.take(10) }.toSortedMap()
        val dailyRows = ArrayList<List<XlsxCell>>()
        dailyRows += listOf(
            header("日期"),
            header("支出(元)"),
            header("收入(元)"),
            header("笔数")
        )
        daily.forEach { (date, dayBills) ->
            val expense = dayBills.filter { it.type == "expense" }.sumOf { it.amount }
            val income = dayBills.filter { it.type == "income" }.sumOf { it.amount }
            dailyRows += listOf(
                XlsxCell.Text(date),
                XlsxCell.Number(expense),
                XlsxCell.Number(income),
                XlsxCell.Number(dayBills.size.toDouble(), CELL_STYLE_NORMAL)
            )
        }

        val totalIncome = bills.filter { it.type == "income" }.sumOf { it.amount }
        val totalExpense = bills.filter { it.type == "expense" }.sumOf { it.amount }
        val summaryRows = ArrayList<List<XlsxCell>>()
        summaryRows += listOf(
            header("导出时间"),
            XlsxCell.Text(
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            )
        )
        summaryRows += listOf(header("导出范围"), XlsxCell.Text(rangeLabel))
        summaryRows += listOf(
            header("账单笔数"),
            XlsxCell.Number(bills.size.toDouble(), CELL_STYLE_NORMAL)
        )
        summaryRows += listOf(header("支出合计(元)"), XlsxCell.Number(totalExpense))
        summaryRows += listOf(header("收入合计(元)"), XlsxCell.Number(totalIncome))
        summaryRows += listOf(header("结余(元)"), XlsxCell.Number(totalIncome - totalExpense))
        summaryRows.add(emptyList())
        summaryRows += listOf(
            header("分类"),
            header("支出(元)"),
            header("收入(元)")
        )
        bills.groupBy { it.category }.toSortedMap().forEach { (category, categoryBills) ->
            val expense = categoryBills.filter { it.type == "expense" }.sumOf { it.amount }
            val income = categoryBills.filter { it.type == "income" }.sumOf { it.amount }
            summaryRows += listOf(
                XlsxCell.Text(category),
                XlsxCell.Number(expense),
                XlsxCell.Number(income)
            )
        }

        val sheets = listOf(
            XlsxSheet(
                name = "账单明细",
                widths = listOf(12, 8, 8, 10, 12, 12, 16, 18, 24, 8, 30),
                rows = detailRows
            ),
            XlsxSheet(
                name = "每日汇总",
                widths = listOf(12, 14, 14, 8),
                rows = dailyRows
            ),
            XlsxSheet(
                name = "汇总",
                widths = listOf(16, 20, 16),
                rows = summaryRows
            )
        )
        return writeWorkbook(sheets)
    }

    data class SavedExport(
        val displayPath: String,
        val contentUri: android.net.Uri?,
        val shareUri: android.net.Uri?,
        val fileName: String,
        val sizeBytes: Int
    )

    /** Saves the workbook to Downloads and keeps a cache copy for FileProvider sharing. */
    fun saveToDownloads(context: Context, fileName: String, bytes: ByteArray): SavedExport {
        val displayPath = "下载/秒记/$fileName"
        val shareFile = File(context.cacheDir, "exports/$fileName").apply {
            parentFile?.mkdirs()
            writeBytes(bytes)
        }
        val shareUri = runCatching {
            androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                shareFile
            )
        }.getOrNull()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, XLSX_MIME)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/秒记")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("无法创建导出文件")
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw IOException("无法写入导出文件")
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
            return SavedExport(displayPath, uri, shareUri, fileName, bytes.size)
        }

        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "秒记"
        )
        if (!dir.exists() && !dir.mkdirs()) throw IOException("无法创建导出目录")
        val file = File(dir, fileName)
        file.outputStream().use { it.write(bytes) }
        runCatching {
            MediaScannerConnection.scanFile(
                context, arrayOf(file.absolutePath), arrayOf(XLSX_MIME), null
            )
        }
        return SavedExport(displayPath, shareUri, shareUri, fileName, bytes.size)
    }

    private fun header(text: String) = XlsxCell.Text(text, CELL_STYLE_HEADER)

    private fun writeWorkbook(sheets: List<XlsxSheet>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putText("[Content_Types].xml", contentTypesXml(sheets.size))
            zip.putText("_rels/.rels", rootRelsXml())
            zip.putText("xl/workbook.xml", workbookXml(sheets))
            zip.putText("xl/_rels/workbook.xml.rels", workbookRelsXml(sheets.size))
            zip.putText("xl/styles.xml", stylesXml())
            sheets.forEachIndexed { index, sheet ->
                zip.putText("xl/worksheets/sheet${index + 1}.xml", worksheetXml(sheet))
            }
        }
        return out.toByteArray()
    }

    private fun ZipOutputStream.putText(name: String, text: String) {
        putNextEntry(ZipEntry(name))
        write(text.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun contentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun rootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun workbookXml(sheets: List<XlsxSheet>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheets>")
        sheets.forEachIndexed { index, sheet ->
            append("""<sheet name="${escapeXml(sheet.name)}" sheetId="${index + 1}" r:id="rId${index + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun workbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    private fun stylesXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="2">""" +
            """<font><sz val="11"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="11"/><name val="Calibri"/></font>""" +
            """</fonts>""" +
            """<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>""" +
            """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="3">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
            """<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>""" +
            """<xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
            """</cellXfs>""" +
            """<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>""" +
            """</styleSheet>"""

    private fun worksheetXml(sheet: XlsxSheet): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        val maxCols = maxOf(
            sheet.widths.size,
            sheet.rows.maxOfOrNull { it.size } ?: 1
        ).coerceAtLeast(1)
        val maxRows = sheet.rows.size.coerceAtLeast(1)
        append("""<dimension ref="A1:${columnName(maxCols - 1)}$maxRows"/>""")
        append("""<sheetViews><sheetView workbookViewId="0"/></sheetViews>""")
        append("""<sheetFormatPr defaultRowHeight="15"/>""")
        if (sheet.widths.isNotEmpty()) {
            append("<cols>")
            sheet.widths.forEachIndexed { index, width ->
                append("""<col min="${index + 1}" max="${index + 1}" width="$width" customWidth="1"/>""")
            }
            append("</cols>")
        }
        append("<sheetData>")
        sheet.rows.forEachIndexed { rowIndex, row ->
            val rowNumber = rowIndex + 1
            append("""<row r="$rowNumber">""")
            row.forEachIndexed { colIndex, cell ->
                val ref = "${columnName(colIndex)}$rowNumber"
                when (cell) {
                    is XlsxCell.Text -> {
                        val style = if (cell.style != CELL_STYLE_NORMAL) """ s="${cell.style}"""" else ""
                        append("""<c r="$ref" t="inlineStr"$style><is><t xml:space="preserve">${escapeXml(cell.value)}</t></is></c>""")
                    }
                    is XlsxCell.Number -> {
                        val style = if (cell.style != CELL_STYLE_NORMAL) """ s="${cell.style}"""" else ""
                        val value = if (cell.style == CELL_STYLE_NORMAL) {
                            if (cell.value == cell.value.toLong().toDouble()) {
                                cell.value.toLong().toString()
                            } else {
                                BigDecimal.valueOf(cell.value)
                                    .setScale(2, RoundingMode.HALF_UP).toPlainString()
                            }
                        } else {
                            BigDecimal.valueOf(cell.value)
                                .setScale(2, RoundingMode.HALF_UP).toPlainString()
                        }
                        append("""<c r="$ref"$style><v>$value</v></c>""")
                    }
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun columnName(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + n % 26).toChar())
            n = n / 26 - 1
        }
        return sb.toString()
    }

    private fun escapeXml(value: String): String {
        val cleaned = value.filter { it == '\n' || it == '\t' || it >= ' ' }
        return cleaned
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
