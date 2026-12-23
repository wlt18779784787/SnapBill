package org.snapbill.app.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import org.snapbill.app.R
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
        binding.cancel.setOnClickListener { dismiss() }
        ModelProviders.ALL.forEachIndexed { index, provider ->
            val tile = ItemAddModelTileBinding.inflate(layoutInflater, binding.tileContainer, false)
            tile.divider.visibility = if (index == 0) View.GONE else View.VISIBLE
            tile.tileBadge.text = ModelSettingsFragment.providerBadge(provider)
            tile.tileName.text = provider.name
            tile.tileSub.text = if (ModelConfigStore.isProviderConfigured(provider.id)) "已配置" else ""
            tile.providerRow.setOnClickListener {
                parentFragmentManager.setFragmentResult(REQUEST_KEY, bundleOf(RESULT_KEY to provider.id))
                dismiss()
            }
            binding.tileContainer.addView(tile.root)
        }
    }

    override fun onStart() {
        super.onStart()
        val sheet = dialog as? BottomSheetDialog ?: return
        sheet.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.backgroundTintList = requireContext().getColorStateList(R.color.page_bg)
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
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
