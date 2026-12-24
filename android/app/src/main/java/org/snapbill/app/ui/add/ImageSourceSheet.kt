package org.snapbill.app.ui.add

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.snapbill.app.databinding.SheetImageSourceBinding
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.installLiquidSheetMotion

class ImageSourceSheet : BottomSheetDialogFragment() {

    private var _binding: SheetImageSourceBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetImageSourceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.actionCamera.setOnClickListener { select("camera") }
        binding.actionGallery.setOnClickListener { select("gallery") }
        binding.actionCancel.setOnClickListener { dismiss() }
        listOf(binding.actionCamera, binding.actionGallery, binding.actionCancel)
            .forEach { it.installPressScale(0.97f) }
    }

    private fun select(source: String) {
        parentFragmentManager.setFragmentResult(REQUEST_KEY, bundleOf(RESULT_KEY to source))
        dismiss()
    }

    override fun onStart() {
        super.onStart()
        installLiquidSheetMotion(expanded = true)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val REQUEST_KEY = "image_source_request"
        const val RESULT_KEY = "image_source_result"
    }
}
