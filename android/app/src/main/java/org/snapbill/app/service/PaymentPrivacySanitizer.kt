package org.snapbill.app.service

internal object PaymentPrivacySanitizer {
    private val email = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val phone = Regex("(?<!\\d)1[3-9]\\d{9}(?!\\d)")
    private val idCard = Regex("(?<![0-9A-Za-z])\\d{17}[0-9Xx](?![0-9A-Za-z])")
    private val bankCard = Regex("(?<!\\d)\\d{12,19}(?!\\d)")
    private val orderNumber = Regex(
        "(?<![0-9A-Za-z])(?=[0-9A-Za-z-]{8,48}(?![0-9A-Za-z-]))" +
            "(?=[0-9A-Za-z-]*[0-9])[0-9A-Za-z-]{8,48}"
    )
    private val privateLabel = Regex(
        "(姓名|收款人|付款人|收货人|地址)[：:\\s]+[^\\n，,。；;]{1,40}"
    )

    fun sanitize(text: String): String {
        var result = text.replace(email, "[邮箱]")
        result = result.replace(idCard, "[证件号]")
        result = result.replace(bankCard, "[银行卡]")
        result = result.replace(phone, "[手机号]")
        result = result.replace(orderNumber, "[单号]")
        result = result.replace(privateLabel) { match ->
            "${match.groupValues[1]}：[已隐藏]"
        }
        return result
    }
}
