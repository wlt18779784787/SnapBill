package org.snapbill.app.util

import android.content.Context
import android.content.res.ColorStateList
import android.view.View
import android.widget.ImageView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import com.google.android.material.snackbar.Snackbar
import org.snapbill.app.R
import java.util.Locale

fun formatMoney(value: Double): String = "¥" + String.format(Locale.US, "%,.2f", value)

fun formatSignedMoney(amount: Double, type: String): String =
    (if (type == "income") "+" else "−") + formatMoney(amount)

@DrawableRes
fun categoryIcon(category: String): Int = when (category) {
    "餐饮" -> R.drawable.ic_cat_food
    "交通" -> R.drawable.ic_cat_transport
    "购物" -> R.drawable.ic_cat_shopping
    "娱乐" -> R.drawable.ic_cat_entertainment
    "医疗" -> R.drawable.ic_cat_medical
    "教育" -> R.drawable.ic_cat_education
    "居住" -> R.drawable.ic_cat_housing
    "通讯" -> R.drawable.ic_cat_comm
    "工资" -> R.drawable.ic_cat_salary
    "投资" -> R.drawable.ic_cat_invest
    else -> R.drawable.ic_cat_other
}

fun Context.color(@ColorRes id: Int): Int = ContextCompat.getColor(this, id)

fun ImageView.tint(@ColorRes colorRes: Int) {
    ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(context.color(colorRes)))
}

fun showSnackbar(view: View, message: String) {
    Snackbar.make(view, message, Snackbar.LENGTH_SHORT).show()
}

fun billTitle(category: String, note: String, merchant: String): String {
    val detail = note.ifBlank { merchant }
    return if (detail.isBlank()) category else "$category · $detail"
}

fun billResultText(bill: org.snapbill.app.data.Bill): String {
    val typeName = if (bill.type == "income") "收入" else "支出"
    val noteText = bill.note.ifBlank { bill.merchant }.ifBlank { "无" }
    return "金额：${formatMoney(bill.amount)}\n类型：$typeName\n分类：${bill.category}\n时间：${bill.billTime}\n备注：$noteText"
}
