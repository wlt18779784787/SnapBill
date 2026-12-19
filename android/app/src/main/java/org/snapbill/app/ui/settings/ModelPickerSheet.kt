package org.snapbill.app.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.ModelProvider
import org.snapbill.app.data.ModelProviders
import org.snapbill.app.databinding.ItemModelOptionBinding
import org.snapbill.app.databinding.SheetModelPickerBinding

class ModelPickerSheet : BottomSheetDialogFragment() {

    private var _binding: SheetModelPickerBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetModelPickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val currentId = ModelConfigStore.getCurrentProviderId()
        binding.modelOptionsContainer.removeAllViews()

        ModelProviders.ALL.forEach { provider ->
            val item = ItemModelOptionBinding.inflate(
                layoutInflater, binding.modelOptionsContainer, false
            )
            val configured = ModelConfigStore.isProviderConfigured(provider.id)
            item.optionTitle.text = provider.name
            item.optionSubtitle.text = when {
                configured && provider.id == currentId ->
                    "当前使用 · ${ModelConfigStore.getModelName(provider.id)}"
                configured ->
                    "已配置 · ${ModelConfigStore.getModelName(provider.id)}"
                provider.isCustom ->
                    "未配置，点击填写接口地址、模型名和 API Key"
                else ->
                    "未配置，点击去填写 API Key"
            }
            item.optionCheck.visibility = if (provider.id == currentId) View.VISIBLE else View.GONE
            item.optionRow.setOnClickListener { onProviderClicked(provider) }
            binding.modelOptionsContainer.addView(item.root)
        }

        val noneItem = ItemModelOptionBinding.inflate(
            layoutInflater, binding.modelOptionsContainer, false
        )
        noneItem.optionTitle.text = "不使用模型"
        noneItem.optionSubtitle.text = "关闭识别功能，文字和图片记账将不可用"
        noneItem.optionCheck.visibility = if (currentId == null) View.VISIBLE else View.GONE
        noneItem.optionRow.setOnClickListener {
            ModelConfigStore.setCurrentProviderId(null)
            notifyChanged()
            dismiss()
        }
        binding.modelOptionsContainer.addView(noneItem.root)

        binding.pickerCancel.setOnClickListener { dismiss() }
    }

    private fun onProviderClicked(provider: ModelProvider) {
        if (ModelConfigStore.isProviderConfigured(provider.id)) {
            ModelConfigStore.setCurrentProviderId(provider.id)
            notifyChanged()
        } else {
            parentFragmentManager.setFragmentResult(
                REQUEST_KEY,
                bundleOf(RESULT_ACTION to "configure", RESULT_PROVIDER to provider.id)
            )
        }
        dismiss()
    }

    private fun notifyChanged() {
        parentFragmentManager.setFragmentResult(
            REQUEST_KEY,
            bundleOf(RESULT_ACTION to "changed")
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val REQUEST_KEY = "model_picker_request"
        const val RESULT_ACTION = "action"
        const val RESULT_PROVIDER = "provider_id"
    }
}
