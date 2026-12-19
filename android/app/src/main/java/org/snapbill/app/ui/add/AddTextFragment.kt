package org.snapbill.app.ui.add

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snapbill.app.MainActivity
import org.snapbill.app.R
import org.snapbill.app.data.ActiveModel
import org.snapbill.app.data.Bill
import org.snapbill.app.data.BillService
import org.snapbill.app.data.ModelConfigStore
import org.snapbill.app.databinding.FragmentAddTextBinding
import org.snapbill.app.service.LlmService
import org.snapbill.app.ui.settings.ModelSettingsFragment
import org.snapbill.app.util.billResultText
import org.snapbill.app.util.showSnackbar

class AddTextFragment : Fragment(R.layout.fragment_add_text) {

    private var _binding: FragmentAddTextBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAddTextBinding.bind(view)

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnGoSettings.setOnClickListener {
            (activity as? MainActivity)?.openDetail(ModelSettingsFragment())
        }
        binding.btnParse.setOnClickListener { parseAndSave() }
    }

    override fun onResume() {
        super.onResume()
        updateModelState()
    }

    private fun updateModelState() {
        val active = ModelConfigStore.getActiveModel()
        binding.currentModelHint.text = "当前模型：${active?.let { "${it.provider.name} · ${it.modelName}" } ?: "未配置"}"
        if (active == null) {
            binding.modelPromptCard.visibility = View.VISIBLE
            binding.btnParse.isEnabled = false
        } else {
            binding.modelPromptCard.visibility = View.GONE
            binding.btnParse.isEnabled = true
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.loadingRow.visibility = if (loading) View.VISIBLE else View.GONE
        binding.btnParse.isEnabled = !loading && ModelConfigStore.getActiveModel() != null
        binding.btnParse.text = if (loading) "正在识别…" else "解析并保存"
    }

    private fun parseAndSave() {
        val text = binding.textInput.text?.toString()?.trim().orEmpty()
        binding.errorText.visibility = View.GONE
        if (text.isBlank()) {
            binding.errorText.text = "请先输入记账内容"
            binding.errorText.visibility = View.VISIBLE
            return
        }
        val active = ModelConfigStore.getActiveModel()
        if (active == null) {
            updateModelState()
            return
        }

        binding.resultCard.visibility = View.GONE
        setLoading(true)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val bill = withContext(Dispatchers.IO) {
                    val parsed = LlmService.parseText(active, text)
                    val draft = Bill(
                        amount = parsed.amount,
                        type = parsed.type,
                        category = parsed.category,
                        merchant = parsed.merchant,
                        note = parsed.note,
                        source = "text",
                        rawText = text,
                        billTime = parsed.billTime
                    )
                    val id = BillService.addBill(draft)
                    draft.copy(id = id)
                }
                if (_binding == null) return@launch
                binding.resultCard.visibility = View.VISIBLE
                binding.resultText.text = billResultText(bill)
                binding.textInput.setText("")
                showSnackbar(binding.root, "已保存")
            } catch (e: Exception) {
                if (_binding == null) return@launch
                binding.errorText.text = e.message ?: "识别失败，请重试"
                binding.errorText.visibility = View.VISIBLE
            } finally {
                if (_binding != null) setLoading(false)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
