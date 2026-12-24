package org.snapbill.app.ui.settings

import android.os.Bundle
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import kotlinx.coroutines.Job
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
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.showSnackbar

class ProviderConfigFragment : Fragment(R.layout.fragment_provider_config) {

    private var _binding: FragmentProviderConfigBinding? = null
    private val binding get() = _binding!!

    private lateinit var provider: ModelProvider
    private var selectAfterSave = false
    private var testJob: Job? = null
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
        advancedExpanded = savedInstanceState?.getBoolean(STATE_ADVANCED, true) ?: true

        val alreadyConfigured = ModelConfigStore.isProviderConfigured(provider.id)
        binding.providerTitle.text = "${provider.name} 配置"
        binding.configHelp.text = if (provider.isCustom) {
            "填写兼容 OpenAI 的接口地址和模型名。"
        } else {
            "在 ${provider.name} 控制台获取 API Key。"
        }

        binding.apiKeyInput.setText(ModelConfigStore.getApiKey(provider.id))
        binding.modelNameInput.setText(ModelConfigStore.getModelName(provider.id))
        binding.baseUrlInput.setText(ModelConfigStore.getBaseUrl(provider.id))

        binding.toggleKey.setOnClickListener {
            val field = binding.apiKeyInput
            val reveal = field.transformationMethod != null
            val cursor = field.selectionEnd
            field.transformationMethod = if (reveal) null else PasswordTransformationMethod.getInstance()
            field.setSelection(cursor.coerceIn(0, field.length()))
            binding.toggleKey.text = if (reveal) "隐藏" else "显示"
        }
        binding.toggleKey.installPressScale(0.94f)
        listOf(
            binding.apiKeyInput to binding.apiKeyError,
            binding.modelNameInput to binding.modelNameError,
            binding.baseUrlInput to binding.baseUrlError
        ).forEach { (field, error) ->
            field.doAfterTextChanged {
                error.visibility = View.GONE
                testJob?.cancel()
                binding.rowTest.isEnabled = true
                binding.testResultText.text = "尚未测试"
                renderTestState("idle", "尚未测试")
            }
        }

        val willSelectOnSave = selectAfterSave || !alreadyConfigured
        binding.btnSave.text = if (willSelectOnSave) "保存并设为当前" else "保存配置"

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnSave.setOnClickListener { save() }
        binding.rowTest.setOnClickListener { testConnection() }
        binding.btnTestBottom.setOnClickListener { testConnection() }
        binding.btnSave.installPressScale()
        binding.btnTestBottom.installPressScale()
        binding.rowTest.installPressScale(0.98f)
        binding.rowAdvanced.installPressScale(0.98f)
        binding.apiKeyInput.installPressScale(0.99f)
        binding.rowAdvanced.visibility = View.GONE
        binding.rowAdvanced.setOnClickListener {
            setAdvancedExpanded(!advancedExpanded, animate = true)
        }
        setAdvancedExpanded(advancedExpanded, animate = false)
        renderTestState("idle", "尚未测试")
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

    private fun TextView.showError(message: String) {
        text = message
        visibility = View.VISIBLE
    }

    private fun readValidated(): Triple<String, String, String>? {
        val apiKey = binding.apiKeyInput.text?.toString()?.trim().orEmpty()
        val modelName = binding.modelNameInput.text?.toString()?.trim().orEmpty()
        val baseUrl = binding.baseUrlInput.text?.toString()?.trim().orEmpty()
        var valid = true
        if (apiKey.isBlank()) {
            binding.apiKeyError.showError("请填写 API Key")
            valid = false
        }
        if (modelName.isBlank()) {
            binding.modelNameError.showError("请填写模型名")
            valid = false
        }
        if (baseUrl.isBlank()) {
            binding.baseUrlError.showError("请填写接口地址")
            if (!provider.isCustom) setAdvancedExpanded(true)
            valid = false
        } else if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            binding.baseUrlError.showError("接口地址需以 http:// 或 https:// 开头")
            if (!provider.isCustom) setAdvancedExpanded(true)
            valid = false
        }
        return if (valid) Triple(apiKey, modelName, baseUrl) else null
    }

    private fun save() {
        val (apiKey, modelName, baseUrl) = readValidated() ?: return
        val wasConfigured = ModelConfigStore.isProviderConfigured(provider.id)
        ModelConfigStore.saveProvider(provider.id, apiKey, modelName, baseUrl)
        val shouldSelect = selectAfterSave || !wasConfigured
        if (shouldSelect) {
            ModelConfigStore.setCurrentProviderId(provider.id)
        }
        parentFragmentManager.popBackStack()
        showSnackbar(requireActivity().findViewById(R.id.root), if (shouldSelect) "已设为当前模型" else "配置已保存")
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
        renderTestState("testing", "验证接口地址、模型名与 API Key。")
        testJob = viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { LlmService.testConnection(active) }
            }
            if (_binding == null) return@launch
            binding.rowTest.isEnabled = true
            result.onSuccess {
                renderTestState(
                    "ok",
                    "${provider.name} · ${binding.modelNameInput.text?.toString()?.trim().orEmpty()}"
                )
            }.onFailure {
                renderTestState("error", it.message?.take(90) ?: "请检查 API Key 与接口地址")
            }
        }
    }

    private fun renderTestState(state: String, detail: String) {
        val context = requireContext()
        val title: String
        val icon: String
        val titleColor: Int
        val tileDrawable: Int
        when (state) {
            "testing" -> {
                title = "正在测试连接…"
                icon = "↻"
                titleColor = R.color.theme_blue
                tileDrawable = R.drawable.bg_connection_testing
            }
            "ok" -> {
                title = "连接正常"
                icon = "✓"
                titleColor = R.color.mint
                tileDrawable = R.drawable.bg_connection_ok
            }
            "error" -> {
                title = "连接失败"
                icon = "!"
                titleColor = R.color.coral
                tileDrawable = R.drawable.bg_connection_error
            }
            else -> {
                title = "测试连接"
                icon = "↻"
                titleColor = R.color.text_secondary
                tileDrawable = R.drawable.bg_card_press
            }
        }
        binding.rowTest.setBackgroundResource(tileDrawable)
        binding.testIconText.text = icon
        binding.testIconText.setTextColor(ContextCompat.getColor(context, titleColor))
        binding.testIconText.background = null
        binding.testResultText.text = if (state == "idle") detail else "$title\n$detail"
        binding.testResultText.setTextColor(
            ContextCompat.getColor(
                context,
                if (state == "error") R.color.coral else R.color.text_secondary
            )
        )
    }

    override fun onDestroyView() {
        testJob = null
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
