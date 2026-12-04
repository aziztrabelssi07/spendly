package com.spendly.app.ui.review

import com.spendly.app.ui.AppViewModelFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.ImageView
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.snackbar.Snackbar
import com.spendly.app.R
import com.spendly.app.databinding.FragmentReviewBinding
import com.spendly.app.databinding.ItemReviewLineBinding
import com.spendly.app.ui.budgets.showAlertDialog
import com.spendly.app.ui.tickets.TicketsFragment
import com.spendly.app.ui.tickets.formatAmount
import com.spendly.app.ui.tickets.toDisplay
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** V-01: the user reviews and corrects the extracted data, then validates it. */
class ReviewFragment : Fragment() {

    private var _binding: FragmentReviewBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ReviewViewModel by viewModels { AppViewModelFactory }

    /** The text boxes are filled once from the draft; after that the user owns them. */
    private var formBound = false

    /** Matches the HTML "Dismiss Notice" action. */
    private var warningDismissed = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentReviewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnSave.setOnClickListener { viewModel.save() }
        binding.btnReload.setOnClickListener { viewModel.load() }
        binding.btnAddItem.setOnClickListener { viewModel.addItem() }

        // Redesign extras: scan preview sheet and retake.
        binding.btnViewScan.setOnClickListener { binding.scanModal.isVisible = true }
        binding.btnDismissWarning.setOnClickListener {
            warningDismissed = true
            binding.tvWarning.isVisible = false
        }
        listOf(binding.btnCloseScan, binding.btnCloseScanX, binding.scanModal).forEach {
            it.setOnClickListener { binding.scanModal.isVisible = false }
        }
        binding.btnReviewRetake.setOnClickListener {
            findNavController().navigate(
                R.id.ticketsFragment,
                bundleOf(TicketsFragment.ARG_ACTION to TicketsFragment.ACTION_SCAN),
                navOptions { popUpTo(R.id.ticketsFragment) { inclusive = true } }
            )
        }

        if (viewModel.editMode) {                       // X-04: same form, different wording
            binding.tvTitle.setText(R.string.edit_title)
            binding.tvSubtitle.setText(R.string.edit_subtitle)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::render) }

                launch {
                    viewModel.errors.collect {
                        Snackbar.make(binding.root, it.asString(requireContext()), Snackbar.LENGTH_LONG).show()
                    }
                }

                launch {
                    viewModel.edited.collect { alerts ->
                        if (alerts.isEmpty()) {
                            findNavController().popBackStack()      // back to the expense details
                        } else {
                            // B-03: the edit pushed a budget over its limit: say so, then go back
                            showAlertDialog(
                                requireContext(), alerts,
                                onViewBudgets = {
                                    findNavController().navigate(
                                        R.id.budgetsFragment, null,
                                        navOptions { popUpTo(R.id.expenseDetailFragment) { inclusive = false } }
                                    )
                                },
                                onClosed = { findNavController().popBackStack() }
                            )
                        }
                    }
                }

                launch {
                    viewModel.saved.collect { saved ->
                        // Leave review + detail behind: Back from the confirmation returns to the list
                        findNavController().navigate(
                            R.id.expenseSavedFragment,
                            bundleOf(
                                "ticketId" to saved.ticketId,
                                "alerts" to com.google.gson.Gson().toJson(saved.alerts)
                            ),
                            navOptions { popUpTo(R.id.ticketsFragment) { inclusive = false } }
                        )
                    }
                }
            }
        }
    }

    private fun render(state: ReviewUiState) {
        val draft = state.draft
        binding.groupForm.isVisible = draft != null
        binding.groupError.isVisible = state.failed
        binding.progress.visibility =
            if (state.loading || state.saving) View.VISIBLE else View.INVISIBLE
        if (draft == null) return

        // The "View Scan" sheet shows the real captured slip when it is available.
        val slip = state.image
        if (slip != null) {
            binding.ivScanImage.setImageBitmap(slip)
            binding.ivScanImage.clearColorFilter()
            binding.ivScanImage.scaleType = ImageView.ScaleType.FIT_CENTER
        } else {
            binding.ivScanImage.setImageResource(R.drawable.ic_receipt_long)
            binding.ivScanImage.setColorFilter(
                ContextCompat.getColor(requireContext(), R.color.text_secondary)
            )
            binding.ivScanImage.scaleType = ImageView.ScaleType.CENTER
        }

        if (!formBound) {
            bindForm(state, draft)
            formBound = true
        } else if (binding.itemsContainer.childCount != draft.items.size) {
            rebuildItems(draft)                         // an item was added or removed
        }

        // V-03 warning, recomputed after every change (until the user dismisses it)
        binding.tvWarning.isVisible = state.inconsistent && !warningDismissed

        // Live calculation matrix shown under the itemized list.
        val currency = draft.currencyCode
        val subtotal = draft.items.fold(BigDecimal.ZERO) { sum, item ->
            sum + (item.price.toAmount() ?: BigDecimal.ZERO)
                .multiply(item.quantityValue().toBigDecimal())
        }
        binding.tvSubtotal.text = formatAmount(subtotal, currency)
        binding.tvTaxSummary.text = formatAmount(draft.tax.toAmount() ?: BigDecimal.ZERO, currency)
        binding.tvTotalSummary.text = formatAmount(draft.total.toAmount() ?: BigDecimal.ZERO, currency)
        binding.tvCurrencySummary.text = currency.orEmpty()
            .ifEmpty { getString(R.string.common_not_available) }
        binding.tvReceiptId.text = state.expenseId?.let {
            getString(R.string.receipt_id_format, it)
        } ?: getString(R.string.common_not_available)

        val required = listOf(
            draft.merchant.isNotBlank(),
            draft.date != null,
            draft.total.toAmount() != null
        )
        val captured = required.count { it }
        binding.tvFieldsProgress.text = getString(
            R.string.review_fields_captured, captured, required.size
        )
        binding.tvCompletion.text = getString(
            R.string.review_complete_percent, captured * 100 / required.size
        )
        binding.tvItemsCount.text = resources.getQuantityString(
            R.plurals.review_item_count, draft.items.size, draft.items.size
        )

        // V-02: after a refused save, show what is missing
        binding.tilDate.error =
            if (state.showErrors && state.missingDate) getString(R.string.review_error_date_required) else null
        binding.tilTotal.error =
            if (state.showErrors && state.missingTotal) getString(R.string.review_error_total_required) else null

        binding.btnSave.isEnabled = !state.saving
        binding.btnSave.setText(
            when {
                state.saving -> R.string.review_saving
                viewModel.editMode -> R.string.edit_save
                else -> R.string.review_save
            }
        )
    }

    private fun bindForm(state: ReviewUiState, draft: ReviewDraft) {
        // 1. fill the boxes BEFORE attaching the listeners, so filling does not count as an edit
        binding.etMerchant.setText(draft.merchant)
        binding.etDate.setText(draft.date?.toDisplay().orEmpty())
        binding.etTax.setText(draft.tax)
        binding.etTotal.setText(draft.total)

        binding.etMerchant.doAfterTextChanged { text ->
            viewModel.updateDraft { it.copy(merchant = text?.toString().orEmpty()) }
        }
        binding.etTax.doAfterTextChanged { text ->
            viewModel.updateDraft { it.copy(tax = text?.toString().orEmpty()) }
        }
        binding.etTotal.doAfterTextChanged { text ->
            viewModel.updateDraft { it.copy(total = text?.toString().orEmpty()) }
        }

        // 2. date: a calendar dialog (typing dates is error-prone)
        val openPicker = { pickDate(viewModel.state.value.draft?.date) }
        binding.etDate.setOnClickListener { openPicker() }
        binding.tilDate.setEndIconOnClickListener { openPicker() }

        // 3. dropdowns: the user sees names, we store codes
        val categories = state.categories
        binding.actCategory.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, categories.map { it.name })
        )
        binding.actCategory.setText(
            categories.firstOrNull { it.code == draft.categoryCode }?.name.orEmpty(), false
        )
        binding.actCategory.setOnItemClickListener { _, _, position, _ ->
            viewModel.updateDraft { it.copy(categoryCode = categories[position].code) }
        }

        val currencies = state.currencies
        val labels = currencies.map { "${it.code} – ${it.name}" }
        binding.actCurrency.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, labels)
        )
        val currentIndex = currencies.indexOfFirst { it.code == draft.currencyCode }
        binding.actCurrency.setText(
            if (currentIndex >= 0) labels[currentIndex] else draft.currencyCode.orEmpty(), false
        )
        binding.actCurrency.setOnItemClickListener { _, _, position, _ ->
            viewModel.updateDraft { it.copy(currencyCode = currencies[position].code) }
        }

        // 4. item rows
        rebuildItems(draft)
    }

    private fun rebuildItems(draft: ReviewDraft) {
        binding.itemsContainer.removeAllViews()
        draft.items.forEachIndexed { index, item ->
            val row = ItemReviewLineBinding.inflate(layoutInflater, binding.itemsContainer, false)
            // All rows share the same view ids: do not let Android restore one row's text into another
            row.etItemName.isSaveEnabled = false
            row.etItemQty.isSaveEnabled = false
            row.etItemPrice.isSaveEnabled = false

            row.etItemName.setText(item.name)
            row.etItemQty.setText(item.quantity)
            row.etItemPrice.setText(item.price)

            row.etItemName.doAfterTextChanged { text ->
                viewModel.updateItem(index) { it.copy(name = text?.toString().orEmpty()) }
            }
            row.etItemQty.doAfterTextChanged { text ->
                viewModel.updateItem(index) { it.copy(quantity = text?.toString().orEmpty()) }
            }
            row.etItemPrice.doAfterTextChanged { text ->
                viewModel.updateItem(index) { it.copy(price = text?.toString().orEmpty()) }
            }
            row.btnRemoveItem.setOnClickListener { viewModel.removeItem(index) }
            binding.itemsContainer.addView(row.root)
        }
    }

    private fun pickDate(current: LocalDate?) {
        // The date picker works in UTC milliseconds
        val selection = (current ?: LocalDate.now())
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val picker = MaterialDatePicker.Builder.datePicker().setSelection(selection).build()
        picker.addOnPositiveButtonClickListener { millis ->
            val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
            _binding?.etDate?.setText(date.toDisplay())
            viewModel.updateDraft { it.copy(date = date) }
        }
        picker.show(childFragmentManager, "date")
    }

    override fun onDestroyView() {
        formBound = false
        _binding = null
        super.onDestroyView()
    }
}
