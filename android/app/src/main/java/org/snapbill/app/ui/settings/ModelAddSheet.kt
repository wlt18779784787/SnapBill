package org.snapbill.app.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.os.bundleOf
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.data.ModelProviders
import org.snapbill.app.databinding.ItemAddModelTileBinding
import org.snapbill.app.databinding.SheetAddModelBinding

class ModelAddSheet : BottomSheetDialogFragment() {

    private var _binding: SheetAddModelBinding? = null
    private val binding get() = _binding!!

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
        val providers = ModelProviders.ALL
        val gap = (10 * resources.displayMetrics.density).toInt()
        val rows = (providers.size + 1) / 2
        for (rowIndex in 0 until rows) {
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = if (rowIndex == rows - 1) 0 else gap }
            }
            for (col in 0 until 2) {
                val index = rowIndex * 2 + col
                if (index < providers.size) {
                    val provider = providers[index]
                    val tile = ItemAddModelTileBinding.inflate(layoutInflater, row, false)
                    val configured = ModelConfigStore.isProviderConfigured(provider.id)
                    tile.tileBadge.text = ModelSettingsFragment.providerBadge(provider)
                    tile.tileName.text = provider.name
                    tile.tileSub.text = when {
                        configured -> "已配置 · 点击编辑"
                        provider.isCustom -> "自定义接口"
                        else -> "填写 API Key"
                    }
                    (tile.root.layoutParams as? LinearLayout.LayoutParams)?.let {
                        it.marginStart = if (col == 0) 0 else gap
                    }
                    tile.root.setOnClickListener {
                        parentFragmentManager.setFragmentResult(
                            REQUEST_KEY,
                            bundleOf(RESULT_KEY to provider.id)
                        )
                        dismiss()
                    }
                    row.addView(tile.root)
                } else {
                    row.addView(View(requireContext()), LinearLayout.LayoutParams(0, 1, 1f))
                }
            }
            binding.tileContainer.addView(row)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val REQUEST_KEY = "model_add_request"
        const val RESULT_KEY = "model_add_provider"
    }
}
