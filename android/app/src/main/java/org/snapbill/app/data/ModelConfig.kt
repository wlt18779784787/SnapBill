package org.snapbill.app.data

import android.content.Context
import android.content.SharedPreferences

data class ModelProvider(
    val id: String,
    val name: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val isCustom: Boolean = false,
    val supportsVision: Boolean = false
)

object ModelProviders {
    const val DEEPSEEK = "deepseek"
    const val KIMI = "kimi"
    const val YUANBAO = "yuanbao"
    const val CUSTOM = "custom"

    val ALL: List<ModelProvider> = listOf(
        ModelProvider(
            id = DEEPSEEK,
            name = "DeepSeek",
            defaultBaseUrl = "https://api.deepseek.com/v1",
            defaultModel = "deepseek-flash"
        ),
        ModelProvider(
            id = KIMI,
            name = "Kimi",
            defaultBaseUrl = "https://api.moonshot.cn/v1",
            defaultModel = "kimi-latest",
            supportsVision = true
        ),
        ModelProvider(
            id = YUANBAO,
            name = "腾讯元宝",
            defaultBaseUrl = "https://api.hunyuan.cloud.tencent.com/v1",
            defaultModel = "hunyuan-vision",
            supportsVision = true
        ),
        ModelProvider(
            id = CUSTOM,
            name = "自定义",
            defaultBaseUrl = "",
            defaultModel = "",
            isCustom = true,
            supportsVision = true
        )
    )

    fun find(id: String?): ModelProvider? = ALL.firstOrNull { it.id == id }
}

data class ActiveModel(
    val provider: ModelProvider,
    val apiKey: String,
    val modelName: String,
    val baseUrl: String
)

object ModelConfigStore {

    private const val PREFS_NAME = "model_config"
    private const val KEY_CURRENT = "current_provider"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        // Migrate the old DeepSeek default once so existing users get the new default model.
        if (prefs.getString(keyModel(ModelProviders.DEEPSEEK), null)?.trim() == "deepseek-chat") {
            prefs.edit().putString(keyModel(ModelProviders.DEEPSEEK), "deepseek-flash").apply()
        }
    }

    private fun checkInit() {
        if (!::prefs.isInitialized) error("ModelConfigStore is not initialized")
    }

    private fun keyKey(id: String) = "api_key_$id"
    private fun keyModel(id: String) = "model_name_$id"
    private fun keyBaseUrl(id: String) = "base_url_$id"

    fun getApiKey(providerId: String): String {
        checkInit()
        return prefs.getString(keyKey(providerId), "").orEmpty()
    }

    fun getModelName(providerId: String): String {
        checkInit()
        val provider = ModelProviders.find(providerId)
        val saved = prefs.getString(keyModel(providerId), null)
        return if (!saved.isNullOrBlank()) saved else provider?.defaultModel.orEmpty()
    }

    fun getBaseUrl(providerId: String): String {
        checkInit()
        val provider = ModelProviders.find(providerId)
        val saved = prefs.getString(keyBaseUrl(providerId), null)
        return if (!saved.isNullOrBlank()) saved else provider?.defaultBaseUrl.orEmpty()
    }

    fun saveProvider(providerId: String, apiKey: String, modelName: String, baseUrl: String) {
        checkInit()
        prefs.edit()
            .putString(keyKey(providerId), apiKey.trim())
            .putString(keyModel(providerId), modelName.trim())
            .putString(keyBaseUrl(providerId), baseUrl.trim())
            .apply()
    }

    fun isProviderConfigured(providerId: String): Boolean {
        if (ModelProviders.find(providerId) == null) return false
        return getApiKey(providerId).isNotBlank() &&
            getModelName(providerId).isNotBlank() &&
            getBaseUrl(providerId).isNotBlank()
    }

    fun getCurrentProviderId(): String? {
        checkInit()
        val id = prefs.getString(KEY_CURRENT, null)
        return if (id != null && ModelProviders.find(id) != null && isProviderConfigured(id)) id else null
    }

    fun setCurrentProviderId(providerId: String?) {
        checkInit()
        prefs.edit().putString(KEY_CURRENT, providerId.orEmpty()).apply()
    }

    fun getActiveModel(providerId: String? = getCurrentProviderId()): ActiveModel? {
        val provider = ModelProviders.find(providerId) ?: return null
        if (!isProviderConfigured(provider.id)) return null
        return ActiveModel(
            provider = provider,
            apiKey = getApiKey(provider.id),
            modelName = getModelName(provider.id),
            baseUrl = getBaseUrl(provider.id)
        )
    }

    fun currentModelDisplayName(): String {
        val active = getActiveModel() ?: return "未配置"
        return "${active.provider.name} · ${active.modelName}"
    }
}
