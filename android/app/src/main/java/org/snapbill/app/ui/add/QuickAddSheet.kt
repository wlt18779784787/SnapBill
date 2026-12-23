package org.snapbill.app.ui.add

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetBehavior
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
import org.snapbill.app.util.tint
import kotlin.math.roundToLong

class QuickAddSheet : BottomSheetDialogFragment() {

    private var _binding: SheetQuickAddBinding? = null
    private val binding get() = _binding!!

    private var selectedCategory = "餐饮"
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
        selectedCategory = savedInstanceState?.getString(STATE_CATEGORY) ?: "餐饮"
        binding.root.minimumHeight = (resources.displayMetrics.heightPixels * 0.56f).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { target, insets ->
            val bottom = maxOf(
                insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom,
                insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            )
            target.setPadding(
                target.paddingLeft,
                target.paddingTop,
                target.paddingRight,
                dp(18) + bottom
            )
            insets
        }

        binding.closeButton.setOnClickListener { dismiss() }
        installPressScale(binding.saveButton)
        installPressScale(binding.scanAction, binding.textAction)

        binding.scanAction.setOnClickListener {
            openFullAddFlow(image = true)
        }
        binding.textAction.setOnClickListener {
            openFullAddFlow(image = false)
        }
        binding.amountInput.doAfterTextChanged {
            binding.amountError.visibility = View.GONE
        }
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
        val bottomSheet = sheet.findViewById<View>(
            com.google.android.material.R.id.design_bottom_sheet
        ) ?: return
        bottomSheet.setBackgroundColor(Color.TRANSPARENT)
        sheet.behavior.apply {
            isFitToContents = false
            halfExpandedRatio = 0.68f
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_HALF_EXPANDED
            isDraggable = !isSaving
        }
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
        val quickCategories = listOf("餐饮", "交通", "购物", "其他")
        categoryTiles.clear()
        binding.categoryContainer.removeAllViews()
        quickCategories.forEach { category ->
            val tile = ItemQuickCategoryBinding.inflate(
                layoutInflater, binding.categoryContainer, false
            )
            val params = tile.root.layoutParams as? ViewGroup.LayoutParams
                ?: ViewGroup.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT)
            params.width = 0
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT
            if (params is android.widget.LinearLayout.LayoutParams) params.weight = 1f
            tile.root.layoutParams = params
            tile.categoryIcon.setImageResource(categoryIcon(category))
            tile.categoryName.text = category
            tile.root.setOnClickListener {
                if (isSaving) return@setOnClickListener
                selectedCategory = category
                updateCategoryTiles()
            }
            binding.categoryContainer.addView(tile.root)
            categoryTiles.add(category to tile)
        }
        updateCategoryTiles()
    }

    private fun updateCategoryTiles() {
        val context = requireContext()
        categoryTiles.forEach { (category, tile) ->
            val selected = category == selectedCategory
            tile.root.isSelected = selected
            tile.categoryIcon.tint(if (selected) R.color.white else R.color.text_secondary)
            tile.categoryName.setTextColor(
                context.color(if (selected) R.color.white else R.color.text_primary)
            )
        }
    }

    private fun save() {
        if (isSaving) return
        binding.amountError.visibility = View.GONE
        val raw = binding.amountInput.text?.toString()?.trim().orEmpty()
        val parsed = raw.toDoubleOrNull()
        if (parsed == null || !parsed.isFinite() || parsed <= 0.0) {
            showAmountError("请输入大于 0 的金额")
            return
        }
        if (parsed > MAX_AMOUNT) {
            showAmountError("金额过大")
            return
        }
        val amount = (parsed * 100.0).roundToLong() / 100.0
        if (amount < 0.01) {
            showAmountError("金额至少为 0.01 元")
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

    private fun installPressScale(vararg views: View) {
        views.forEach { view ->
            view.setOnTouchListener { target, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN ->
                        target.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        target.animate().scaleX(1f).scaleY(1f).setDuration(150).start()
                }
                false
            }
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onDestroyView() {
        categoryTiles.clear()
        _binding = null
        super.onDestroyView()
    }

    companion object {
        private const val STATE_CATEGORY = "selected_category"
        private const val MAX_AMOUNT = 99_999_999.99
    }
}
