package org.snapbill.app.service

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.snapbill.app.data.Categories
import org.snapbill.app.data.SubCategories

data class MerchantRule(
    val merchant: String,
    val category: String,
    val subcategory: String
)

object MerchantRuleStore {
    private const val PREFS = "smart_bookkeeping_merchant_rules"
    private const val KEY_RULES = "rules"

    fun find(context: Context, merchant: String): MerchantRule? {
        return read(context)
            .filter { matchesMerchant(it.merchant, merchant) }
            .maxByOrNull { normalize(it.merchant).length }
    }

    internal fun matchesMerchant(ruleMerchant: String, notificationMerchant: String): Boolean {
        val rule = normalize(ruleMerchant)
        val notification = normalize(notificationMerchant)
        if (rule.length < 2 || notification.length < 2) return false
        return notification.contains(rule) || rule.contains(notification)
    }

    fun save(context: Context, merchant: String, category: String, subcategory: String) {
        val cleanMerchant = merchant.trim()
        if (cleanMerchant.isBlank()) return
        val cleanCategory = Categories.normalize(category)
        val cleanSubcategory = SubCategories.normalize(cleanCategory, subcategory)
        val current = read(context).filterNot {
            normalize(it.merchant) == normalize(cleanMerchant)
        }.toMutableList()
        current += MerchantRule(cleanMerchant, cleanCategory, cleanSubcategory)
        val array = JSONArray()
        current.forEach {
            array.put(
                JSONObject()
                    .put("merchant", it.merchant)
                    .put("category", it.category)
                    .put("subcategory", it.subcategory)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_RULES, array.toString()).apply()
    }

    fun all(context: Context): List<MerchantRule> = read(context)

    fun delete(context: Context, merchant: String) {
        val needle = normalize(merchant)
        val kept = read(context).filterNot { normalize(it.merchant) == needle }
        val array = JSONArray()
        kept.forEach {
            array.put(
                JSONObject()
                    .put("merchant", it.merchant)
                    .put("category", it.category)
                    .put("subcategory", it.subcategory)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_RULES, array.toString()).apply()
    }

    private fun read(context: Context): List<MerchantRule> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_RULES, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val merchant = item.optString("merchant").trim()
                    if (merchant.isBlank()) continue
                    val category = Categories.normalize(item.optString("category"))
                    add(
                        MerchantRule(
                            merchant,
                            category,
                            SubCategories.normalize(category, item.optString("subcategory"))
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun normalize(value: String): String =
        value.lowercase().replace(Regex("[\\s·._()（）\\-]"), "")
}
