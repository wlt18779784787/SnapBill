package org.snapbill.app.ui.bills

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.snapbill.app.R
import org.snapbill.app.data.Categories
import org.snapbill.app.databinding.ItemCategoryBinding
import org.snapbill.app.databinding.SheetCategoryBinding
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.color
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.installLiquidSheetMotion
import org.snapbill.app.util.tint

class CategorySheet : BottomSheetDialogFragment() {

    private var _binding: SheetCategoryBinding? = null
    private val binding get() = _binding!!

    private var selectedCategory: String = "其他"
    private lateinit var adapter: CategoryAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedCategory = arguments?.getString(ARG_SELECTED) ?: "其他"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetCategoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = CategoryAdapter(selectedCategory) { category ->
            parentFragmentManager.setFragmentResult(
                REQUEST_KEY,
                bundleOf(RESULT_KEY to category)
            )
            dismiss()
        }
        binding.categoryRecycler.layoutManager = GridLayoutManager(requireContext(), 3)
        binding.categoryRecycler.adapter = adapter
        binding.cancelText.setOnClickListener { dismiss() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.categoryRecycler.adapter = null
        _binding = null
    }

    override fun onStart() {
        super.onStart()
        installLiquidSheetMotion(expanded = true)
    }

    private class CategoryAdapter(
        private var selected: String,
        private val onClick: (String) -> Unit
    ) : RecyclerView.Adapter<CategoryAdapter.Holder>() {

        class Holder(val binding: ItemCategoryBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val binding = ItemCategoryBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
            return Holder(binding)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val category = Categories.ALL[position]
            val isSelected = category == selected
            val context = holder.itemView.context
            val density = context.resources.displayMetrics.density
            val width = (context.resources.displayMetrics.widthPixels - dp(context, 48)) / 3
            holder.itemView.layoutParams = holder.itemView.layoutParams.apply {
                this.width = width
                height = dp(context, 86)
            }
            holder.binding.root.isSelected = isSelected
            holder.binding.catIcon.setImageResource(categoryIcon(category))
            holder.binding.catIcon.tint(
                if (isSelected) R.color.theme_blue else R.color.text_secondary
            )
            holder.binding.catName.text = category
            holder.binding.catName.setTextColor(
                context.color(if (isSelected) R.color.theme_blue else R.color.text_primary)
            )
            holder.binding.root.setOnClickListener {
                if (selected != category) {
                    selected = category
                    @Suppress("NotifyDataSetChanged")
                    notifyDataSetChanged()
                }
                onClick(category)
            }
            holder.binding.root.installPressScale(0.94f)
        }

        override fun getItemCount(): Int = Categories.ALL.size

        private fun dp(context: android.content.Context, value: Int): Int =
            (value * context.resources.displayMetrics.density + 0.5f).toInt()
    }

    companion object {
        private const val ARG_SELECTED = "selected"
        const val REQUEST_KEY = "category_request"
        const val RESULT_KEY = "category_result"

        fun newInstance(selected: String): CategorySheet = CategorySheet().apply {
            arguments = bundleOf(ARG_SELECTED to selected)
        }
    }
}
