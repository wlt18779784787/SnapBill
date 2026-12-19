package org.snapbill.app.ui.settings

import android.os.Bundle
import android.view.View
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
import org.snapbill.app.util.color
import org.snapbill.app.util.showSnackbar

class ProviderConfigFragment : Fragment(R.layout.fragment_provider_config) {

    private var _binding: FragmentProviderConfigBinding? = null
    private val binding get() = _binding!!

    private lateinit var provider: ModelProvider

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

        binding.providerTitle.text = if (provider.isCustom) "自定义模型" else provider.name
        binding.apiKeyInput.setText(ModelConfigStore.getApiKey(provider.id))
        binding.modelNameInput.setText(ModelConfigStore.getModelName(provider.id))
        binding.baseUrlInput.setText(ModelConfigStore.getBaseUrl(provider.id))

        binding.modelNameLayout.helperText = if (provider.isCustom) {
            "填写该接口支持的模型名"
        } else {
            "默认：${provider.defaultModel}（可修改）"
        }
        binding.baseUrlLayout.helperText = if (provider.isCustom) {
            "OpenAI 兼容地址，例如 https://api.openai.com/v1"
        } else {
            "默认：${provider.defaultBaseUrl}（可修改）"
        }
        if (!provider.supportsVision) {
            binding.apiKeyLayout.helperText = "该服务商不支持图片记账，仅可用于文字记账"
        }

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnSave.setOnClickListener { save() }
        binding.btnTest.setOnClickListener { testConnection() }
    }

    private fun clearErrors() {
        binding.apiKeyLayout.error = null
        binding.modelNameLayout.error = null
        binding.baseUrlLayout.error = null
    }

    /** Returns field values if valid, otherwise shows inline errors and returns null. */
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
            valid = false
        }
        if (baseUrl.isBlank()) {
            binding.baseUrlLayout.error = "请填写接口地址"
            valid = false
        } else if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            binding.baseUrlLayout.error = "接口地址需以 http:// 或 https:// 开头"
            valid = false
        }
        return if (valid) Triple(apiKey, modelName, baseUrl) else null
    }

    private fun save() {
        val (apiKey, modelName, baseUrl) = readValidated() ?: return
        ModelConfigStore.saveProvider(provider.id, apiKey, modelName, baseUrl)
        if (ModelConfigStore.getCurrentProviderId() == null &&
            ModelConfigStore.isProviderConfigured(provider.id)
        ) {
            ModelConfigStore.setCurrentProviderId(provider.id)
        }
        showSnackbar(binding.root, "已保存")
    }

    private fun testConnection() {
        val (apiKey, modelName, baseUrl) = readValidated() ?: return
        val active = ActiveModel(
            provider = provider,
            apiKey = apiKey,
            modelName = modelName,
            baseUrl = baseUrl,
            supportsVision = provider.supportsVision
        )
        binding.btnTest.isEnabled = false
        binding.btnTest.text = "测试中…"
        binding.testResultText.visibility = View.GONE
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { LlmService.testConnection(active) }
            }
            if (_binding == null) return@launch
            result.onSuccess {
                showTestResult("连接成功", true)
            }.onFailure {
                showTestResult(it.message ?: "连接失败", false)
            }
            binding.btnTest.isEnabled = true
            binding.btnTest.text = "测试连接"
        }
    }

    private fun showTestResult(message: String, success: Boolean) {
        binding.testResultText.text = message
        binding.testResultText.setTextColor(
            requireContext().color(if (success) R.color.theme_blue else R.color.danger)
        )
        binding.testResultText.visibility = View.VISIBLE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_PROVIDER_ID = "provider_id"

        fun newInstance(providerId: String): ProviderConfigFragment =
            ProviderConfigFragment().apply {
                arguments = bundleOf(ARG_PROVIDER_ID to providerId)
            }
    }
}
