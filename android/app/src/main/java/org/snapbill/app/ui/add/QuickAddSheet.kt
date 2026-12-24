package org.snapbill.app.ui.add

import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.databinding.ItemQuickCategoryBinding
import org.snapbill.app.databinding.SheetQuickAddBinding
import org.snapbill.app.util.TimeUtils
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.color
import org.snapbill.app.util.installPressScale
import org.snapbill.app.util.installLiquidSheetMotion
import org.snapbill.app.util.tint
import org.snapbill.app.ui.widget.LiquidCategoryStripView
import kotlin.math.roundToLong

class QuickAddSheet : BottomSheetDialogFragment() {

    private var _binding: SheetQuickAddBinding? = null
    private val binding get() = _binding!!
    private var selectedCategory = NO_CATEGORY
    private var isSaving = false
    private val categoryTiles = mutableListOf<Pair<String, ItemQuickCategoryBinding>>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetQuickAddBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        selectedCategory = savedInstanceState?.getString(STATE_CATEGORY) ?: NO_CATEGORY
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { target, insets ->
            val bottom = maxOf(
                insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom,
                insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            )
            target.setPadding(
                target.paddingLeft, target.paddingTop, target.paddingRight, dp(10) + bottom
            )
            insets
        }
        binding.closeButton.setOnClickListener { dismiss() }
        listOf(binding.closeButton, binding.saveButton, binding.scanAction, binding.textAction)
            .forEach { it.installPressScale(if (it === binding.closeButton) 0.92f else 0.96f) }
        binding.scanAction.setOnClickListener { openFullAddFlow(image = true) }
        binding.textAction.setOnClickListener { openFullAddFlow(image = false) }
        binding.amountInput.doAfterTextChanged { binding.amountError.visibility = View.GONE }
        binding.noteInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                save()
                true
            } else {
                false
            }
        }
        binding.saveButton.setOnClickListener { save() }
        renderCategories()
    }

    override fun onStart() {
        super.onStart()
        val sheet = dialog as? BottomSheetDialog ?: return
        installLiquidSheetMotion(expanded = true)
        sheet.behavior.isDraggable = !isSaving
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                sheet.window?.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                sheet.window?.setBackgroundBlurRadius(dp(26))
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_CATEGORY, selectedCategory)
    }

    private fun renderCategories() {
        categoryTiles.clear()
        binding.categoryContainer.removeAllViews()
        listOf("餐饮", "交通", "购物", "其他").forEach { category ->
            val tile = ItemQuickCategoryBinding.inflate(
                layoutInflater, binding.categoryContainer, false
            )
            val params = tile.root.layoutParams as? android.widget.LinearLayout.LayoutParams
                ?: android.widget.LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT)
            params.width = 0
            params.weight = 1f
            tile.root.layoutParams = params
            tile.categoryIcon.setImageResource(categoryIcon(category))
            tile.categoryName.text = category
            tile.root.setOnClickListener {
                if (!isSaving) {
                    selectCategory(category, animate = true)
                }
            }
            tile.root.installPressScale(0.94f)
            binding.categoryContainer.addView(tile.root)
            categoryTiles += category to tile
        }
        binding.categoryContainer.setSelectedIndex(
            CATEGORIES.indexOf(selectedCategory).coerceAtLeast(0),
            animate = false
        )
        updateCategoryTiles()
    }

    private fun selectCategory(category: String, animate: Boolean) {
        if (category == selectedCategory) {
            binding.categoryContainer.animateToUnselected()
            return
        }
        selectedCategory = category
        binding.categoryContainer.setSelectedIndex(
            CATEGORIES.indexOf(category).coerceAtLeast(0),
            animate
        )
        updateCategoryTiles()
    }

    private fun updateCategoryTiles() {
        categoryTiles.forEach { (category, tile) ->
            val selected = category == selectedCategory
            tile.root.isSelected = selected
            tile.categoryIcon.tint(if (selected) R.color.theme_blue else R.color.text_secondary)
            tile.categoryName.setTextColor(
                requireContext().color(if (selected) R.color.theme_blue else R.color.text_primary)
            )
        }
    }

    private fun save() {
        if (isSaving) return
        if (selectedCategory == NO_CATEGORY) {
            showAmountError("请选择分类")
            binding.categoryContainer.animateToUnselected()
            return
        }
        binding.amountError.visibility = View.GONE
        val parsed = binding.amountInput.text?.toString()?.trim()?.toDoubleOrNull()
        if (parsed == null || !parsed.isFinite() || parsed <= 0.0) {
            showAmountError("请输入大于 0 的金额")
            return
        }
        val amount = (parsed * 100.0).roundToLong() / 100.0
        if (amount < 0.01) {
            showAmountError("金额至少为 0.01 元")
            return
        }
        if (amount > MAX_AMOUNT) {
            showAmountError("金额过大")
            return
        }
        val draft = Bill(
            amount = amount,
            type = "expense",
            category = selectedCategory,
            note = binding.noteInput.text?.toString()?.trim().orEmpty(),
            source = "manual",
            billTime = TimeUtils.nowBillTime()
        )
        val host = activity as? MainActivity
        setSaving(true)
        lifecycleScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    val id = BillService.addBill(draft)
                    draft.copy(id = id)
                }
                if (host != null && !host.isFinishing && !host.isDestroyed) {
                    dismissAllowingStateLoss()
                    parentFragmentManager.setFragmentResult(MainActivity.KEY_BILLS_CHANGED, Bundle.EMPTY)
                    host.onBillSaved(saved)
                } else {
                    dismissAllowingStateLoss()
                }
            } catch (e: Exception) {
                if (_binding == null) return@launch
                setSaving(false)
                showAmountError("保存失败：${e.message ?: "未知错误"}")
            }
        }
    }

    private fun setSaving(saving: Boolean) {
        isSaving = saving
        binding.saveButton.isEnabled = !saving
        binding.saveButton.text = if (saving) "保存中…" else "保存"
        (dialog as? BottomSheetDialog)?.behavior?.isDraggable = !saving
    }

    private fun showAmountError(message: String) {
        binding.amountError.text = message
        binding.amountError.visibility = View.VISIBLE
        binding.amountInput.requestFocus()
    }

    private fun openFullAddFlow(image: Boolean) {
        if (isSaving) return
        val host = activity as? MainActivity ?: return
        val hostRoot = host.window.decorView
        dismiss()
        hostRoot.post {
            if (image) host.openImageAddBill() else host.openAddBill()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroyView() {
        categoryTiles.clear()
        _binding = null
        super.onDestroyView()
    }

    companion object {
        private const val STATE_CATEGORY = "selected_category"
        private const val NO_CATEGORY = ""
        private val CATEGORIES = listOf("餐饮", "交通", "购物", "其他")
        private const val MAX_AMOUNT = 99_999_999.99
    }
}
