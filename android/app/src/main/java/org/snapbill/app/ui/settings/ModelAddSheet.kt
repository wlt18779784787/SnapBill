package org.snapbill.app.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import androidx.core.os.bundleOf
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.snapbill.app.R
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.ModelProvider
import org.snapbill.app.data.ModelProviders
import org.snapbill.app.databinding.ItemAddModelTileBinding
import org.snapbill.app.databinding.SheetAddModelBinding
import org.snapbill.app.util.installPressScale

class ModelAddSheet : BottomSheetDialogFragment() {

    private var _binding: SheetAddModelBinding? = null
    private val binding get() = _binding!!
    private var selectedProvider: ModelProvider = ModelProviders.ALL[1]
    private val tabs = mutableListOf<Pair<ModelProvider, ItemAddModelTileBinding>>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetAddModelBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.cancel.setOnClickListener { dismiss() }
        selectedProvider = ModelProviders.find(savedInstanceState?.getString(STATE_PROVIDER)) ?: selectedProvider
        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnConfirm.setOnClickListener {
            parentFragmentManager.setFragmentResult(
                REQUEST_KEY,
                bundleOf(RESULT_KEY to selectedProvider.id)
            )
            dismiss()
        }
        binding.cancel.installPressScale(0.94f)
        binding.btnCancel.installPressScale()
        binding.btnConfirm.installPressScale()
        renderTabs()
        renderSelection()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_PROVIDER, selectedProvider.id)
    }

    private fun renderTabs() {
        binding.tileContainer.removeAllViews()
        tabs.clear()
        ModelProviders.ALL.forEach { provider ->
            val tile = ItemAddModelTileBinding.inflate(layoutInflater, binding.tileContainer, false)
            ModelSettingsFragment.styleProviderBadge(tile.tileBadge, provider)
            tile.tileName.text = provider.name
            val params = tile.root.layoutParams as? GridLayout.LayoutParams
                ?: GridLayout.LayoutParams()
            params.columnSpec = GridLayout.spec(0, 1f)
            params.width = 0
            tile.root.layoutParams = params
            tile.root.setOnClickListener {
                selectedProvider = provider
                renderTabs()
                renderSelection()
            }
            tile.root.installPressScale(0.96f)
            binding.tileContainer.addView(tile.root)
            tabs += provider to tile
        }
        updateTabSelection()
    }

    private fun updateTabSelection() {
        tabs.forEach { (provider, tile) ->
            tile.root.isSelected = provider.id == selectedProvider.id
            tile.tileName.setTextColor(
                requireContext().getColor(
                    if (provider.id == selectedProvider.id) R.color.theme_blue
                    else R.color.text_secondary
                )
            )
        }
    }

    private fun renderSelection() {
        updateTabSelection()
        ModelSettingsFragment.styleProviderBadge(binding.previewBadge, selectedProvider)
        binding.previewName.text = selectedProvider.name
        val configured = ModelConfigStore.isProviderConfigured(selectedProvider.id)
        binding.previewModel.text = buildString {
            append(
                if (configured) ModelConfigStore.getModelName(selectedProvider.id)
                else selectedProvider.defaultModel.ifBlank { "OpenAI 兼容" }
            )
            append(" · ")
            append(if (selectedProvider.supportsVision) "支持图片识别" else "仅支持文字")
        }
        binding.previewCapability.text = if (selectedProvider.supportsVision) "可看图" else "文字"
        binding.btnConfirm.text = if (configured) "切换为当前" else "添加模型"
    }

    override fun onStart() {
        super.onStart()
        val sheet = dialog as? BottomSheetDialog ?: return
        sheet.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
    }

    override fun onDestroyView() {
        super.onDestroyView()
        tabs.clear()
        _binding = null
    }

    companion object {
        const val REQUEST_KEY = "model_add_request"
        const val RESULT_KEY = "model_add_provider"
        private const val STATE_PROVIDER = "selected_provider"
    }
}
