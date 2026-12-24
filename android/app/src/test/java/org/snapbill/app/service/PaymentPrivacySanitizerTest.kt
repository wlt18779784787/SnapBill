package org.snapbill.app.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentPrivacySanitizerTest {
    @Test
    fun masksSensitiveInformationButKeepsPaymentMeaning() {
        val input = """
            支付成功 实付 ¥88.50
            商户：瑞幸咖啡
            手机号 13800138000
            邮箱 user@example.com
            姓名：张三
            订单号：202612211234567890
        """.trimIndent()

        val sanitized = PaymentPrivacySanitizer.sanitize(input)

        assertTrue(sanitized.contains("88.50"))
        assertTrue(sanitized.contains("瑞幸咖啡"))
        assertFalse(sanitized.contains("13800138000"))
        assertFalse(sanitized.contains("user@example.com"))
        assertFalse(sanitized.contains("张三"))
        assertFalse(sanitized.contains("202612211234567890"))
    }
}
