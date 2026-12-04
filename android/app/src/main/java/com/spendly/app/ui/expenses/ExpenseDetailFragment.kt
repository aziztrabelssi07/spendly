package com.spendly.app.ui.expenses

import com.spendly.app.ui.AppViewModelFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.spendly.app.R
import com.spendly.app.data.model.ExpenseResponse
import com.spendly.app.databinding.FragmentExpenseDetailBinding
import com.spendly.app.databinding.ItemExpenseLineBinding
import com.spendly.app.ui.tickets.bindExpenseStatus
import com.spendly.app.ui.tickets.dateText
import com.spendly.app.ui.tickets.formatAmount
import kotlinx.coroutines.launch
import java.math.BigDecimal

/** X-02 details, X-04 edit button, X-05 delete with confirmation. */
class ExpenseDetailFragment : Fragment() {

    private var _binding: FragmentExpenseDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExpenseDetailViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExpenseDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnEdit.setOnClickListener {
            findNavController().navigate(
                R.id.reviewFragment, bundleOf("expenseId" to viewModel.expenseId)
            )
        }
        binding.btnDelete.setOnClickListener { binding.deleteModal.isVisible = true }
        binding.btnCancelDelete.setOnClickListener { binding.deleteModal.isVisible = false }
        binding.btnConfirmDelete.setOnClickListener {
            binding.deleteModal.isVisible = false
            viewModel.delete()
        }
        binding.deleteModal.setOnClickListener { binding.deleteModal.isVisible = false }

        binding.btnZoom.setOnClickListener { binding.zoomModal.isVisible = true }
        binding.tvPartIndicator.setOnClickListener { viewModel.nextPart() }
        binding.btnCloseZoom.setOnClickListener { binding.zoomModal.isVisible = false }
        binding.btnDoneZoom.setOnClickListener { binding.zoomModal.isVisible = false }
        binding.zoomModal.setOnClickListener { binding.zoomModal.isVisible = false }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::render) }
                launch {
                    viewModel.errors.collect {
                        Snackbar.make(binding.root, it.asString(requireContext()), Snackbar.LENGTH_LONG).show()
                    }
                }
                launch {
                    viewModel.deleted.collect { findNavController().popBackStack() }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.load()
    }

    private fun render(state: ExpenseDetailUiState) {
        binding.progress.visibility =
            if (state.loading || state.deleting) View.VISIBLE else View.INVISIBLE
        binding.btnDelete.isEnabled = !state.deleting
        binding.btnEdit.isEnabled = !state.deleting

        binding.tvPartIndicator.isVisible = state.partIds.size > 1
        binding.tvPartIndicator.text =
            getString(R.string.ticket_part_indicator, state.partIndex + 1, state.partIds.size)

        binding.cardImage.isVisible = state.image != null
        binding.ivTicket.setImageBitmap(state.image)
        binding.ivZoomImage.setImageBitmap(state.image)

        bindExpense(state.expense)
    }

    private fun bindExpense(expense: ExpenseResponse?) {
        binding.cardExpense.isVisible = expense != null
        if (expense == null) return

        binding.tvReceiptId.text = getString(R.string.receipt_id_format, expense.id)
        binding.tvCurrencyCode.text = expense.currencyCode.orEmpty()
            .ifEmpty { getString(R.string.common_not_available) }
        binding.tvMerchant.text = expense.merchant ?: getString(R.string.expense_merchant_unknown)
        binding.tvExpenseDate.text = expense.dateText() ?: getString(R.string.expense_date_missing)
        binding.tvExpenseStatus.bindExpenseStatus(expense.status)
        binding.tvCategory.text = expense.categoryName ?: getString(R.string.expense_not_found)
        binding.tvTotal.text = expense.totalAmount
            ?.let { formatAmount(it, expense.currencyCode) } ?: getString(R.string.expense_not_found)
        val tax = expense.taxAmount ?: BigDecimal.ZERO
        binding.tvTax.text = formatAmount(tax, expense.currencyCode)
        binding.tvSubtotal.text = expense.totalAmount
            ?.let { formatAmount(it - tax, expense.currencyCode) }
            ?: getString(R.string.expense_not_found)
        binding.tvTotalSummary.text = binding.tvTotal.text
        binding.tvTip.text = formatAmount(BigDecimal.ZERO, expense.currencyCode)
        binding.tvZoomMerchant.text = expense.merchant ?: getString(R.string.expense_merchant_unknown)
        binding.tvInconsistent.isVisible = expense.inconsistent

        binding.tvLineItemsCount.text = resources.getQuantityString(
            R.plurals.expense_line_items, expense.items.size, expense.items.size
        )
        binding.tvItemsTitle.isVisible = expense.items.isNotEmpty()
        binding.itemsContainer.removeAllViews()
        for (item in expense.items) {
            val row = ItemExpenseLineBinding.inflate(layoutInflater, binding.itemsContainer, false)
            row.tvItemName.text = getString(R.string.expense_item_quantity, item.quantity, item.name)
            row.tvItemPrice.text = item.price
                ?.let { formatAmount(it.multiply(item.quantity.toBigDecimal()), expense.currencyCode) }
                .orEmpty()
            binding.itemsContainer.addView(row.root)
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
