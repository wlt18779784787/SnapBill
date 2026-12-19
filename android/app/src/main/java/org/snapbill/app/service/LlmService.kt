package org.snapbill.app.service

import org.json.JSONArray
import org.json.JSONObject
import org.snapbill.app.data.ActiveModel
import org.snapbill.app.data.Categories
import org.snapbill.app.data.SubCategories
import org.snapbill.app.util.TimeUtils
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

data class ParsedBill(
    val amount: Double,
    val type: String,
    val category: String,
    val subcategory: String,
    val merchant: String,
    val note: String,
    val billTime: String
)

class LlmException(message: String, val code: String? = null) : Exception(message)

object LlmService {

    private const val CONNECT_TIMEOUT = 15_000
    private const val READ_TIMEOUT = 60_000

    fun parseText(active: ActiveModel, text: String): List<ParsedBill> {
        val localBills = LocalBillParser.splitLocalBills(text)
        val segments = text.split(Regex("[、,，;；\\n]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val modelResult = runCatching {
            val userContent = "请解析下面这条记账内容，注意拆成独立的多笔账单：\n$text"
            val content = callChat(active, buildSystemPrompt(), userContent)
            parseBillsJson(content, sourceText = text)
        }
        val bills = modelResult.getOrElse { error ->
            if (localBills.isNotEmpty()) return localBills
            throw if (error is LlmException) error
            else LlmException(error.message ?: "识别失败，请重试")
        }
        if (localBills.isNotEmpty()) {
            if (bills.size < localBills.size) return localBills
            if (bills.size == localBills.size) {
                return bills.mapIndexed { index, bill ->
                    val hint = if (segments.size == bills.size) segments[index]
                    else localBills[index].note
                    applyKeywordRule(bill, hint)
                }
            }
        }
        if (bills.size == 1) return bills.map { applyKeywordRule(it, text) }
        return bills
    }

    fun parseImage(active: ActiveModel, base64Jpeg: String, caption: String? = null): List<ParsedBill> {
        val instruction = buildString {
            append("请识别这张账单图片中的所有消费或收入信息，每笔独立事件各生成一条账单，并按规则解析。")
            if (!caption.isNullOrBlank()) append("\n用户补充说明：${caption.trim()}")
        }
        val content = JSONArray()
            .put(JSONObject().put("type", "text").put("text", instruction))
            .put(
                JSONObject().put("type", "image_url")
                    .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64Jpeg"))
            )
        val reply = callChat(active, buildSystemPrompt(), content)
        return parseBillsJson(reply, sourceText = null)
    }

    fun testConnection(active: ActiveModel): String {
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", "你是连接测试助手。"))
            .put(JSONObject().put("role", "user").put("content", "请只回复 OK"))
        val body = JSONObject()
            .put("model", active.modelName)
            .put("messages", messages)
            .put("temperature", 0)
            .put("max_tokens", 8)
        postChat(active, body)
        return "连接成功"
    }

    private fun buildSystemPrompt(): String {
        val categories = Categories.ALL.joinToString("、")
        val subcategoryLines = Categories.ALL.joinToString("\n") { category ->
            "   - $category：${SubCategories.forCategory(category).joinToString("、")}"
        }
        return """
            你是记账解析助手。请把用户的记账内容解析成严格 JSON，不要输出任何解释或 markdown。
            当前时间：${TimeUtils.nowBillTime()}
            同一句话或同一张图片里可能包含多笔消费或收入。必须把每个独立事件拆成 bills 数组里的一个元素；禁止把多笔合并成一笔，也禁止把多笔金额相加。
            例如“午餐 25、打车 30”必须返回两个元素：一笔餐饮/午餐 25，一笔交通/打车 30。
            只返回如下 JSON 对象：
            {"bills": [{"amount": 数字, "type": "expense" 或 "income", "category": "一级分类", "subcategory": "子分类，可为空", "merchant": "商家，可为空", "note": "简短备注，可为空", "bill_time": "YYYY-MM-DD HH:mm"}]}
            规则：
            1. 每个事件生成一个 bill，amount 是该事件对应的正数金额，单位元。
            2. type：花钱、消费、付款、支出为 "expense"；收入、工资、到账、退款为 "income"。
            3. category 必须且只能是以下之一：$categories。
            4. subcategory 必须与所选 category 对应，只能从下面每个分类的子分类里选一个；无法判断时填空字符串：
$subcategoryLines
            5. bill_time 精确到分钟，格式 YYYY-MM-DD HH:mm；根据“今天/昨天/前天/上午/下午/晚上”等相对时间结合当前时间推算；未提到时间则使用当前时间。
            6. merchant 是商家名称（如“星巴克”），note 是这个事件本身的简短说明（如“午餐”“打车”）。
            7. note 必须填写事件内容，并据此选择最贴切的 category 和 subcategory，不要全部填“其他”。
        """.trimIndent()
    }

    private fun callChat(active: ActiveModel, systemPrompt: String, userContent: Any): String {
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemPrompt))
            .put(JSONObject().put("role", "user").put("content", userContent))
        val body = JSONObject()
            .put("model", active.modelName)
            .put("messages", messages)
            .put("temperature", 0)
        return postChat(active, body)
    }

    private fun postChat(active: ActiveModel, body: JSONObject): String {
        validateConfig(active)
        val endpoint = active.baseUrl.trim().trimEnd('/') + "/chat/completions"
        val conn = try {
            URL(endpoint).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw LlmException("接口地址格式不正确，请检查设置")
        }
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = CONNECT_TIMEOUT
            conn.readTimeout = READ_TIMEOUT
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Authorization", "Bearer ${active.apiKey}")

            val payload = body.toString().toByteArray(Charsets.UTF_8)
            conn.outputStream.use { it.write(payload) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = readAll(stream)

            if (code !in 200..299) {
                throw mapHttpError(code, responseText, active)
            }

            val json = try {
                JSONObject(responseText)
            } catch (e: Exception) {
                throw LlmException("模型返回格式异常，请检查接口地址是否正确")
            }
            val content = extractContent(json)
            if (content.isNullOrBlank()) {
                throw LlmException("模型返回内容为空，请重试")
            }
            return content
        } catch (e: LlmException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw LlmException("请求超时，请检查网络后重试")
        } catch (e: UnknownHostException) {
            throw LlmException("网络连接失败，请检查网络")
        } catch (e: IOException) {
            throw LlmException("网络连接失败，请检查网络")
        } finally {
            conn.disconnect()
        }
    }

    private fun extractContent(json: JSONObject): String? {
        val choices = json.optJSONArray("choices") ?: return null
        val message = choices.optJSONObject(0)?.optJSONObject("message") ?: return null
        return when (val content = message.opt("content")) {
            is String -> content
            is JSONArray -> buildString {
                for (i in 0 until content.length()) {
                    content.optJSONObject(i)?.optString("text")?.let { append(it) }
                }
            }
            else -> null
        }
    }

    private fun mapHttpError(code: Int, body: String, active: ActiveModel): LlmException {
        val message = extractErrorMessage(body)
        val lower = (message + " " + body).lowercase()
        val visionRelated = lower.contains("image") || lower.contains("vision") ||
            lower.contains("multimodal") || lower.contains("image_url") ||
            lower.contains("visual") || lower.contains("图片") || lower.contains("不支持图")
        return when {
            code == 401 || code == 403 -> LlmException("API Key 无效或没有权限，请检查设置")
            code == 404 -> LlmException("接口地址或模型名不正确，请检查设置")
            code == 429 -> LlmException("请求太频繁或额度不足，请稍后再试")
            code in 500..599 -> LlmException("模型服务暂时不可用（HTTP $code）")
            (code == 400 || code == 422) && visionRelated -> LlmException(
                "当前模型 ${active.provider.name} 无法识别图片" +
                    (if (message.isNotBlank()) "：$message" else ""),
                "NO_VISION"
            )
            (code == 400 || code == 422) && lower.contains("model") ->
                LlmException("模型名不正确${if (message.isNotBlank()) "：$message" else ""}")
            else -> LlmException("调用失败（HTTP $code）${if (message.isNotBlank()) "：$message" else ""}")
        }
    }

    private fun extractErrorMessage(body: String): String {
        return try {
            val json = JSONObject(body)
            val err = json.opt("error")
            val msg = when (err) {
                is JSONObject -> err.optString("message")
                is String -> err
                else -> json.optString("message")
            }
            msg.ifBlank { body.take(160) }
        } catch (_: Exception) {
            body.take(160)
        }
    }

    private fun parseBillsJson(content: String, sourceText: String?): List<ParsedBill> {
        var text = content.trim()
        text = text.replace(Regex("^```(?:json)?\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*```$"), "")
            .trim()

        val firstObj = text.indexOf('{')
        val firstArr = text.indexOf('[')
        val useArray = firstArr >= 0 && (firstObj < 0 || firstArr < firstObj)
        val rawObjects = ArrayList<JSONObject>()
        if (useArray) {
            val end = text.lastIndexOf(']')
            if (end <= firstArr) throw LlmException("模型没有返回有效的账单数据，请重试")
            val arr = try {
                JSONArray(text.substring(firstArr, end + 1))
            } catch (e: Exception) {
                throw LlmException("模型返回的账单数据无法解析，请重试")
            }
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { rawObjects.add(it) }
            }
        } else {
            val start = firstObj
            val end = text.lastIndexOf('}')
            if (start < 0 || end <= start) {
                throw LlmException("模型没有返回有效的账单数据，请重试")
            }
            val obj = try {
                JSONObject(text.substring(start, end + 1))
            } catch (e: Exception) {
                throw LlmException("模型返回的账单数据无法解析，请重试")
            }
            val billsArray = obj.optJSONArray("bills")
                ?: obj.optJSONArray("items")
                ?: obj.optJSONArray("data")
            if (billsArray != null) {
                for (i in 0 until billsArray.length()) {
                    billsArray.optJSONObject(i)?.let { rawObjects.add(it) }
                }
            } else {
                val nested = obj.optJSONObject("bill") ?: obj.optJSONObject("data")
                if (obj.has("amount") || obj.has("金额")) rawObjects.add(obj)
                else if (nested != null) rawObjects.add(nested)
            }
        }
        if (rawObjects.isEmpty()) {
            throw LlmException("模型没有返回有效的账单数据，请重试")
        }

        val bills = rawObjects.mapNotNull { parseBillObject(it, sourceText) }
        if (bills.isEmpty()) {
            throw LlmException("没有识别到有效金额，请重试")
        }
        return bills.map { bill ->
            val hint = listOf(bill.note, bill.merchant).filter(String::isNotBlank).joinToString(" ")
            applyKeywordRule(bill, hint)
        }
    }

    private fun parseBillObject(obj: JSONObject, sourceText: String?): ParsedBill? {
        val rawAmount = obj.opt("amount") ?: obj.opt("金额")
        val parsedAmount: Double? = when (rawAmount) {
            is Number -> rawAmount.toDouble()
            is String -> rawAmount.trim()
                .replace("¥", "")
                .replace("￥", "")
                .replace(",", "")
                .replace("元", "")
                .toDoubleOrNull()
            else -> null
        }
        val amount = parsedAmount?.let { kotlin.math.abs(it) }
        if (amount == null || !amount.isFinite() || amount <= 0.0) return null

        val rawType = (obj.optString("type").ifBlank { obj.optString("类型") }).trim().lowercase()
        val type = if (rawType.contains("income") || rawType.contains("收入")) "income" else "expense"
        val rawCategory = obj.optString("category").ifBlank { obj.optString("分类") }
        val rawSub = obj.optString("subcategory").ifBlank { obj.optString("子分类") }
        val category = Categories.normalize(rawCategory)
        val subcategory = SubCategories.normalize(category, rawSub)
        val merchant = (obj.optString("merchant").ifBlank { obj.optString("商家") }).trim()
        val note = (obj.optString("note").ifBlank { obj.optString("备注") }).trim()
        val rawTime = obj.optString("bill_time").ifBlank { obj.optString("时间") }
        val billTime = sanitizeBillTime(
            TimeUtils.normalizeBillTime(rawTime),
            sourceText
        )
        return ParsedBill(
            amount = amount,
            type = type,
            category = category,
            subcategory = subcategory,
            merchant = merchant,
            note = note,
            billTime = billTime
        )
    }

    private fun applyKeywordRule(bill: ParsedBill, hint: String): ParsedBill {
        val classification = BillClassifier.classify(
            hint, bill.type, bill.category, bill.subcategory
        )
        return bill.copy(
            type = classification.type,
            category = classification.category,
            subcategory = classification.subcategory
        )
    }

    /**
     * Models sometimes invent a date/time (e.g. a year from their training data), which makes
     * the saved bill disappear from the current period's list and statistics. Keep the model's
     * time only when the input actually mentions a date/time or the timestamp is sane.
     */
    private fun sanitizeBillTime(billTime: String, sourceText: String?): String {
        val parsedDate = TimeUtils.parseBillTime(billTime) ?: return TimeUtils.nowBillTime()
        val diff = parsedDate.time - System.currentTimeMillis()
        val day = 24L * 3600 * 1000

        if (sourceText != null) {
            val hasExplicitTime = DATE_HINT_REGEX.containsMatchIn(sourceText)
            if (!hasExplicitTime) {
                return if (kotlin.math.abs(diff) <= 10 * 60 * 1000L) billTime
                else TimeUtils.nowBillTime()
            }
            return if (diff > -366 * day && diff < 366 * day) billTime
            else TimeUtils.nowBillTime()
        }

        // Image receipts: past dates are fine, reject obviously future timestamps.
        return if (diff > -3660 * day && diff < day) billTime else TimeUtils.nowBillTime()
    }

    private val DATE_HINT_REGEX = Regex(
        "今天|今日|昨天|昨日|前天|明天|后天|上周|本周|这周|下周|上个月|上月|本月|这个月|下个月|" +
            "去年|今年|明年|星期|周[一二三四五六日天]|上午|下午|中午|早上|晚上|凌晨|昨晚|今晚|今早|明早|" +
            "\\d{1,4}\\s*[年/.-]\\s*\\d{1,2}|\\d{1,2}\\s*[月日号]|\\d{1,2}\\s*[:点时]"
    )

    private fun validateConfig(active: ActiveModel) {
        if (active.apiKey.isBlank()) throw LlmException("请先填写 API Key")
        if (active.baseUrl.isBlank()) throw LlmException("请先填写接口地址")
        if (active.modelName.isBlank()) throw LlmException("请先填写模型名")
        if (!active.baseUrl.startsWith("http://") && !active.baseUrl.startsWith("https://")) {
            throw LlmException("接口地址需要以 http:// 或 https:// 开头")
        }
    }

    private fun readAll(stream: InputStream?): String {
        if (stream == null) return ""
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
}
