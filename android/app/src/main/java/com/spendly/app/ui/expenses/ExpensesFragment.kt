package com.spendly.app.ui.expenses

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.spendly.app.R
import com.spendly.app.data.model.ExpenseFilter
import com.spendly.app.data.model.ExpenseSummaryResponse
import com.spendly.app.databinding.DialogAmountFilterBinding
import com.spendly.app.databinding.FragmentExpensesBinding
import com.spendly.app.ui.AppViewModelFactory
import com.spendly.app.ui.review.toAmount
import com.spendly.app.ui.review.toInput
import com.spendly.app.ui.tickets.formatAmount
import com.spendly.app.ui.tickets.toDisplay
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Locale

/** X-01: the user's validated expenses, newest first. X-03: search and filter them. */
class ExpensesFragment : Fragment() {

    private var _binding: FragmentExpensesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExpensesViewModel by viewModels { AppViewModelFactory }
    private val adapter = ExpenseAdapter { expense ->
        findNavController().navigate(R.id.expenseDetailFragment, bundleOf("expenseId" to expense.id))
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExpensesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rvExpenses.adapter = adapter
        binding.btnReload.setOnClickListener { viewModel.load() }

        // The box is filled from the saved filter first, so coming back does not reset the search
        binding.etSearch.setText(viewModel.state.value.filter.query)
        binding.etSearch.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }

        binding.filterAll.setOnClickListener { viewModel.setPeriod(null, null) }
        binding.filterMonth.setOnClickListener {
            val month = YearMonth.now()
            viewModel.setPeriod(month.atDay(1), month.atEndOfMonth())
        }
        binding.filterDates.setOnClickListener { pickDates() }
        binding.filterCategory.setOnClickListener { pickCategory() }
        binding.filterAmount.setOnClickListener { pickAmount() }
        binding.tvClearFilters.setOnClickListener {
            binding.etSearch.setText("")
            viewModel.clearFilters()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    private fun render(state: ExpensesUiState) {
        val filter = state.filter
        binding.progress.visibility = if (state.loading) View.VISIBLE else View.INVISIBLE
        binding.errorState.isVisible = state.failed
        binding.tvMonthTotal.text = state.month
            ?.let { formatAmount(it.total, it.currencyCode) } ?: getString(R.string.common_not_available)

        val empty = !state.loading && !state.failed && state.expenses.isEmpty()
        binding.emptyState.isVisible = empty
        binding.tvEmptyText.setText(if (filter.isActive) R.string.expenses_no_match else R.string.expenses_empty)
        binding.rvExpenses.isVisible = state.expenses.isNotEmpty()
        adapter.submitList(grouped(state.expenses))

        bindFilterPills(state)
    }

    // ---- filters ----

    private fun bindFilterPills(state: ExpensesUiState) {
        val filter = state.filter
        val month = YearMonth.now()
        val isMonth = filter.from == month.atDay(1) && filter.to == month.atEndOfMonth()
        val customDates = filter.hasPeriod && !isMonth

        setPill(binding.filterAll, !filter.hasPeriod)
        setPill(binding.filterMonth, isMonth)
        setPill(binding.filterDates, customDates)
        setPill(binding.filterCategory, filter.categoryCode != null)
        setPill(binding.filterAmount, filter.hasAmount)

        binding.filterDates.text = if (customDates) {
            listOfNotNull(filter.from?.toDisplay(), filter.to?.toDisplay()).joinToString(" – ")
        } else {
            getString(R.string.expenses_filter_dates)
        }
        binding.filterCategory.text = state.categories.firstOrNull { it.code == filter.categoryCode }?.name
            ?: getString(R.string.expenses_filter_category)
        binding.filterAmount.text = amountLabel(filter)
        binding.tvClearFilters.isVisible = filter.isActive
    }

    private fun amountLabel(filter: ExpenseFilter): String {
        val min = filter.minAmount
        val max = filter.maxAmount
        return when {
            min != null && max != null -> "${min.toInput()} – ${max.toInput()}"
            min != null -> getString(R.string.filter_amount_from, min.toInput())
            max != null -> getString(R.string.filter_amount_to, max.toInput())
            else -> getString(R.string.expenses_filter_amount)
        }
    }

    private fun setPill(pill: android.widget.TextView, active: Boolean) {
        pill.setBackgroundResource(if (active) R.drawable.bg_pill_primary_fixed else R.drawable.bg_pill_surface)
        pill.setTextColor(
            ContextCompat.getColor(requireContext(), if (active) R.color.on_primary_fixed else R.color.text_secondary)
        )
    }

    /** One range picker: the first and the last day, both included. */
    private fun pickDates() {
        val filter = viewModel.state.value.filter
        val builder = MaterialDatePicker.Builder.dateRangePicker()
        if (filter.from != null && filter.to != null) {
            builder.setSelection(androidx.core.util.Pair(toMillis(filter.from), toMillis(filter.to)))
        }
        val picker = builder.build()
        picker.addOnPositiveButtonClickListener { range ->
            viewModel.setPeriod(fromMillis(range.first), fromMillis(range.second))
        }
        picker.show(childFragmentManager, "dates")
    }

    private fun toMillis(date: LocalDate): Long = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun fromMillis(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    private fun pickCategory() {
        val state = viewModel.state.value
        val categories = state.categories
        if (categories.isEmpty()) {                       // not loaded yet: load, then the user taps again
            viewModel.load()
            return
        }
        val names = (listOf(getString(R.string.filter_category_all)) + categories.map { it.name }).toTypedArray()
        val checked = categories.indexOfFirst { it.code == state.filter.categoryCode } + 1   // 0 = all
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.filter_category_title)
            .setSingleChoiceItems(names, checked) { dialog, which ->
                viewModel.setCategory(if (which == 0) null else categories[which - 1].code)
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun pickAmount() {
        val filter = viewModel.state.value.filter
        val form = DialogAmountFilterBinding.inflate(layoutInflater)
        form.etMin.setText(filter.minAmount?.toInput().orEmpty())
        form.etMax.setText(filter.maxAmount?.toInput().orEmpty())

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.filter_amount_title)
            .setView(form.root)
            .setPositiveButton(R.string.filter_apply, null)     // set below: a wrong range keeps it open
            .setNeutralButton(R.string.filter_clear) { _, _ -> viewModel.setAmount(null, null) }
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val min = form.etMin.text?.toString().orEmpty().toAmount()
                val max = form.etMax.text?.toString().orEmpty().toAmount()
                if (min != null && max != null && min > max) {
                    form.tilMax.error = getString(R.string.filter_amount_error)
                    return@setOnClickListener
                }
                viewModel.setAmount(min, max)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    // ---- list ----

    /** Builds the Today / Yesterday / Earlier sections from the expense dates. */
    private fun grouped(expenses: List<ExpenseSummaryResponse>): List<ExpenseAdapter.Item> {
        val sections = linkedMapOf<String, MutableList<ExpenseSummaryResponse>>()
        for (expense in expenses.sortedByDescending { it.date.orEmpty() }) {
            val title = sectionTitle(expense.date)
            sections.getOrPut(title) { mutableListOf() }.add(expense)
        }
        val items = mutableListOf<ExpenseAdapter.Item>()
        sections.forEach { (title, list) ->
            val currency = list.firstOrNull()?.currencyCode ?: defaultCurrencyCode()
            val total = list.fold(BigDecimal.ZERO) { acc, expense ->
                acc + (expense.totalAmount ?: BigDecimal.ZERO)
            }
            items += ExpenseAdapter.Item.Section(
                title = title,
                date = list.firstOrNull()?.date?.let { runCatching { LocalDate.parse(it).toDisplay() }.getOrNull() }
                    .orEmpty(),
                total = formatAmount(total, currency)
            )
            list.forEach { items += ExpenseAdapter.Item.Expense(it) }
        }
        return items
    }

    private fun sectionTitle(date: String?): String {
        val parsed = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: return getString(R.string.expenses_section_earlier)
        val today = LocalDate.now()
        return when (parsed) {
            today -> getString(R.string.expenses_section_today)
            today.minusDays(1) -> getString(R.string.expenses_section_yesterday)
            else -> if (parsed.isAfter(today.minusDays(7))) {
                getString(R.string.expenses_section_earlier_week)
            } else {
                getString(R.string.expenses_section_earlier)
            }
        }
    }

    private fun defaultCurrencyCode(): String =
        NumberFormat.getCurrencyInstance(Locale.getDefault()).currency?.currencyCode.orEmpty()

    override fun onStart() {
        super.onStart()
        viewModel.load()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
