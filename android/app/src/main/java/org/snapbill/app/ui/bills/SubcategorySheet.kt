package org.snapbill.app.ui.bills

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.snapbill.app.data.SubCategories
import org.snapbill.app.databinding.ItemSubcategoryBinding
import org.snapbill.app.databinding.SheetSubcategoryBinding
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.installLiquidSheetMotion

class SubcategorySheet : BottomSheetDialogFragment() {

    private var _binding: SheetSubcategoryBinding? = null
    private val binding get() = _binding!!

    private var category: String = "其他"
    private var selected: String = ""
    private var options: List<String> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        category = arguments?.getString(ARG_CATEGORY) ?: "其他"
        selected = arguments?.getString(ARG_SELECTED) ?: ""
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetSubcategoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        options = listOf("") + SubCategories.forCategory(category)
        binding.subcatTitle.text = "${category} · 选择子分类"
        binding.subcatRecycler.layoutManager = GridLayoutManager(requireContext(), 3)
        binding.subcatRecycler.adapter = SubAdapter()
        binding.subcatCancel.setOnClickListener { dismiss() }
        binding.subcatClose.setOnClickListener { dismiss() }
        binding.subcatCancel.installPressScale(0.97f)
    }

    class SubcatHolder(val binding: ItemSubcategoryBinding) :
        RecyclerView.ViewHolder(binding.root)

    private inner class SubAdapter : RecyclerView.Adapter<SubcatHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SubcatHolder {
            val binding = ItemSubcategoryBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
            return SubcatHolder(binding)
        }

        override fun onBindViewHolder(holder: SubcatHolder, position: Int) {
            val value = options[position]
            val isSelected = value == selected
            holder.binding.subcatCell.text =
                if (value.isEmpty()) SubCategories.UNCATEGORIZED else value
            holder.binding.subcatCell.isSelected = isSelected
            holder.binding.subcatCell.setOnClickListener {
                parentFragmentManager.setFragmentResult(
                    REQUEST_KEY,
                    bundleOf(RESULT_KEY to value)
                )
                dismiss()
            }
            holder.binding.subcatCell.installPressScale(0.95f)
        }

        override fun getItemCount(): Int = options.size
    }

    override fun onStart() {
        super.onStart()
        installLiquidSheetMotion(expanded = true)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.subcatRecycler.adapter = null
        _binding = null
    }

    companion object {
        private const val ARG_CATEGORY = "category"
        private const val ARG_SELECTED = "selected"
        const val REQUEST_KEY = "subcategory_request"
        const val RESULT_KEY = "subcategory_result"

        fun newInstance(category: String, selected: String): SubcategorySheet =
            SubcategorySheet().apply {
                arguments = bundleOf(ARG_CATEGORY to category, ARG_SELECTED to selected)
            }
    }
}
