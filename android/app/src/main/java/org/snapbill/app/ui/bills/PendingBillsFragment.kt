package org.snapbill.app.ui.bills

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import com.google.android.material.snackbar.Snackbar
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.PendingBill
import org.snapbill.app.data.PendingBillService
import org.snapbill.app.databinding.FragmentPendingBillsBinding
import org.snapbill.app.databinding.ItemPendingBillBinding
import org.snapbill.app.service.PaymentEventStore
import org.snapbill.app.ui.confirmAction
import org.snapbill.app.util.categoryIcon
import org.snapbill.app.util.formatMoney
import org.snapbill.app.util.installPressScale

class PendingBillsFragment : Fragment(R.layout.fragment_pending_bills) {
    private var _binding: FragmentPendingBillsBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPendingBillsBinding.bind(view)
        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.emptyBackButton.setOnClickListener {
            (activity as? MainActivity)?.selectTab(0)
        }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) refresh()
    }

    private fun refresh() {
        val pending = PendingBillService.getAll()
        binding.pendingScroll.visibility = if (pending.isEmpty()) View.GONE else View.VISIBLE
        binding.emptyState.visibility = if (pending.isEmpty()) View.VISIBLE else View.GONE
        binding.pendingSubtitle.text = "${pending.size} 笔来自支付通知或页面识别"
        binding.pendingContainer.removeAllViews()
        pending.forEach { item ->
            val row = ItemPendingBillBinding.inflate(layoutInflater, binding.pendingContainer, false)
            row.rowIcon.setImageResource(categoryIcon(item.category))
            row.rowTitle.text = item.merchant.ifBlank { item.sourceApp.ifBlank { item.category } }
            row.rowSubtitle.text = listOf(
                item.sourceApp.ifBlank { item.sourceKind },
                item.paymentMethod,
                item.billTime.takeLast(5)
            ).filter { it.isNotBlank() }.joinToString(" · ")
            row.rowAmount.text = formatMoney(item.amount)
            row.rowCategoryPill.text = item.category
            row.rowConfidencePill.text = "识别置信度 ${confidence(item)}%"
            row.btnIgnore.installPressScale()
            row.btnConfirm.installPressScale()
            row.root.setOnClickListener {
                (activity as? MainActivity)?.openDetail(PendingBillEditFragment.newInstance(item.id))
            }
            row.btnIgnore.setOnClickListener {
                confirmIgnore(item)
            }
            row.btnConfirm.setOnClickListener {
                val saved = runCatching { PendingBillService.confirm(item.id) }.getOrNull()
                if (saved != null) {
                    (activity as? MainActivity)?.onBillSaved(saved)
                }
                refresh()
            }
            binding.pendingContainer.addView(row.root)
        }
    }

    private fun confidence(item: PendingBill): Int {
        var value = 72
        if (item.amount > 0.0) value += 8
        if (item.merchant.isNotBlank()) value += 6
        if (item.category.isNotBlank()) value += 4
        if (item.sourceKind == org.snapbill.app.data.PaymentSourceKind.ACCESSIBILITY) value += 4
        if (item.updatedAt.isNotBlank()) value += 2
        return value.coerceIn(72, 98)
    }

    private fun ignoreWithUndo(item: PendingBill) {
        if (!PendingBillService.delete(item.id)) {
            showMessage("忽略失败，请重试")
            return
        }
        refresh()
        val root = requireActivity().findViewById<View>(R.id.root)
        Snackbar.make(root, "已忽略这笔待确认账单", Snackbar.LENGTH_LONG)
            .setAction("撤销") {
                runCatching {
                    PendingBillService.add(item.copy(id = 0L))
                    PaymentEventStore.markOutcomeByPending(item.id, "pending", null)
                }.onSuccess { refresh() }
                    .onFailure { showMessage("恢复失败") }
            }
            .show()
    }

    private fun confirmIgnore(item: PendingBill) {
        confirmAction(
            title = "忽略这条待确认账单？",
            message = "忽略后不会写入账本，也不会再出现在待确认列表。",
            action = "忽略"
        ) {
            ignoreWithUndo(item)
        }
    }

    private fun showMessage(message: String) {
        Snackbar.make(requireActivity().findViewById(R.id.root), message, Snackbar.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
