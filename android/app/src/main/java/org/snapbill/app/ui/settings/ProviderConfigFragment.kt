package org.snapbill.app.ui.settings

import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snapbill.app.R
import org.snapbill.app.data.ActiveModel
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.ModelProvider
import org.snapbill.app.data.ModelProviders
import org.snapbill.app.databinding.FragmentProviderConfigBinding
import org.snapbill.app.service.LlmService
import org.snapbill.app.util.showSnackbar
import org.snapbill.app.util.tint

class ProviderConfigFragment : Fragment(R.layout.fragment_provider_config) {

    private var _binding: FragmentProviderConfigBinding? = null
    private val binding get() = _binding!!

    private lateinit var provider: ModelProvider
    private var selectAfterSave = false
    private var advancedExpanded = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentProviderConfigBinding.bind(view)

        val providerId = arguments?.getString(ARG_PROVIDER_ID).orEmpty()
        val found = ModelProviders.find(providerId)
        if (found == null) {
            parentFragmentManager.popBackStack()
            return
        }
        provider = found
        selectAfterSave = arguments?.getBoolean(ARG_SELECT_AFTER_SAVE, false) ?: false
        advancedExpanded = savedInstanceState?.getBoolean(STATE_ADVANCED, provider.isCustom)
            ?: provider.isCustom

        val alreadyConfigured = ModelConfigStore.isProviderConfigured(provider.id)
        binding.providerTitle.text = if (provider.isCustom) "自定义模型" else provider.name
        binding.providerBadgeText.text = ModelSettingsFragment.providerBadge(provider)
        binding.providerIntro.text = if (provider.isCustom) {
            "连接 OpenAI 兼容服务"
        } else {
            "配置 ${provider.name}"
        }
        binding.providerEndpointHint.text =
            if (provider.isCustom) "自定义接口地址与模型名" else provider.defaultBaseUrl

        binding.apiKeyInput.setText(ModelConfigStore.getApiKey(provider.id))
        binding.modelNameInput.setText(ModelConfigStore.getModelName(provider.id))
        binding.baseUrlInput.setText(ModelConfigStore.getBaseUrl(provider.id))

        binding.apiKeyLayout.helperText = if (alreadyConfigured) {
            "已保存在本机，可直接替换"
        } else {
            "填写服务商控制台生成的 API Key"
        }
        binding.modelNameLayout.helperText = if (provider.isCustom) {
            "填写该接口支持的模型名"
        } else {
            "推荐：${provider.defaultModel}，可修改"
        }
        binding.baseUrlLayout.helperText = if (provider.isCustom) {
            "例如：https://api.openai.com/v1"
        } else {
            "推荐：${provider.defaultBaseUrl}"
        }

        val willSelectOnSave = selectAfterSave || !alreadyConfigured ||
            ModelConfigStore.getCurrentProviderId() == null
        binding.btnSave.text = if (willSelectOnSave) "保存并设为当前" else "保存"

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnSave.setOnClickListener { save() }
        binding.rowTest.setOnClickListener { testConnection() }
        binding.rowAdvanced.visibility =
            if (provider.isCustom) View.GONE else View.VISIBLE
        binding.rowAdvanced.setOnClickListener {
            setAdvancedExpanded(!advancedExpanded, animate = true)
        }
        setAdvancedExpanded(advancedExpanded, animate = false)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_ADVANCED, advancedExpanded)
    }

    private fun setAdvancedExpanded(expanded: Boolean, animate: Boolean = true) {
        advancedExpanded = expanded
        binding.advancedContainer.visibility = if (expanded) View.VISIBLE else View.GONE
        binding.advancedChevron.animate().cancel()
        if (animate) {
            binding.advancedChevron.animate()
                .rotation(if (expanded) 180f else 0f)
                .setDuration(160)
                .start()
        } else {
            binding.advancedChevron.rotation = if (expanded) 180f else 0f
        }
    }

    private fun clearErrors() {
        binding.apiKeyLayout.error = null
        binding.modelNameLayout.error = null
        binding.baseUrlLayout.error = null
    }

    private fun readValidated(): Triple<String, String, String>? {
        clearErrors()
        val apiKey = binding.apiKeyInput.text?.toString()?.trim().orEmpty()
        val modelName = binding.modelNameInput.text?.toString()?.trim().orEmpty()
        val baseUrl = binding.baseUrlInput.text?.toString()?.trim().orEmpty()
        var valid = true
        if (apiKey.isBlank()) {
            binding.apiKeyLayout.error = "请填写 API Key"
            valid = false
        }
        if (modelName.isBlank()) {
            binding.modelNameLayout.error = "请填写模型名"
            if (!advancedExpanded && !provider.isCustom) {
                setAdvancedExpanded(true)
            }
            valid = false
        }
        if (baseUrl.isBlank()) {
            binding.baseUrlLayout.error = "请填写接口地址"
            if (!provider.isCustom) setAdvancedExpanded(true)
            valid = false
        } else if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            binding.baseUrlLayout.error = "接口地址需以 http:// 或 https:// 开头"
            if (!provider.isCustom) setAdvancedExpanded(true)
            valid = false
        }
        return if (valid) Triple(apiKey, modelName, baseUrl) else null
    }

    private fun save() {
        val (apiKey, modelName, baseUrl) = readValidated() ?: return
        val wasConfigured = ModelConfigStore.isProviderConfigured(provider.id)
        ModelConfigStore.saveProvider(provider.id, apiKey, modelName, baseUrl)
        val shouldSelect = selectAfterSave || !wasConfigured ||
            ModelConfigStore.getCurrentProviderId() == null
        if (shouldSelect) {
            ModelConfigStore.setCurrentProviderId(provider.id)
        }
        binding.btnSave.text = if (shouldSelect) "已保存并设为当前" else "保存"
        showSnackbar(
            binding.root,
            if (shouldSelect) "已保存，并设为当前模型" else "配置已保存"
        )
    }

    private fun testConnection() {
        val (apiKey, modelName, baseUrl) = readValidated() ?: return
        val active = ActiveModel(
            provider = provider,
            apiKey = apiKey,
            modelName = modelName,
            baseUrl = baseUrl
        )
        binding.rowTest.isEnabled = false
        binding.testProgress.visibility = View.VISIBLE
        binding.testResultIcon.visibility = View.GONE
        binding.testResultText.apply {
            text = "正在测试…"
            setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { LlmService.testConnection(active) }
            }
            if (_binding == null) return@launch
            binding.rowTest.isEnabled = true
            binding.testProgress.visibility = View.GONE
            result.onSuccess {
                showTestResult("连接正常", true)
            }.onFailure {
                showTestResult(it.message?.take(80) ?: "连接失败", false)
            }
        }
    }

    private fun showTestResult(message: String, success: Boolean) {
        val color = ContextCompat.getColor(
            requireContext(),
            if (success) R.color.theme_blue else R.color.danger
        )
        binding.testResultIcon.apply {
            visibility = View.VISIBLE
            setImageResource(if (success) R.drawable.ic_check else R.drawable.ic_close)
            tint(if (success) R.color.theme_blue else R.color.danger)
        }
        binding.testResultText.apply {
            text = message
            setTextColor(color)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_PROVIDER_ID = "provider_id"
        private const val ARG_SELECT_AFTER_SAVE = "select_after_save"
        private const val STATE_ADVANCED = "advanced_expanded"

        fun newInstance(providerId: String, selectAfterSave: Boolean = false): ProviderConfigFragment =
            ProviderConfigFragment().apply {
                arguments = bundleOf(
                    ARG_PROVIDER_ID to providerId,
                    ARG_SELECT_AFTER_SAVE to selectAfterSave
                )
            }
    }
}
