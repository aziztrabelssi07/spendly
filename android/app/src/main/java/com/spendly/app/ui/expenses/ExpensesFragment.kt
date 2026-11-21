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
import com.spendly.app.R
import com.spendly.app.data.model.ExpenseSummaryResponse
import com.spendly.app.databinding.FragmentExpensesBinding
import com.spendly.app.ui.tickets.formatAmount
import com.spendly.app.ui.tickets.toDisplay
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/** X-01: the user's validated expenses, newest first. */
class ExpensesFragment : Fragment() {

    private var _binding: FragmentExpensesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExpensesViewModel by viewModels()
    private val adapter = ExpenseAdapter { expense ->
        findNavController().navigate(R.id.expenseDetailFragment, bundleOf("expenseId" to expense.id))
    }

    /** The full list from the server; the search box filters it on the phone. */
    private var allExpenses: List<ExpenseSummaryResponse> = emptyList()
    private var failed = false
    private var loading = true

    private enum class Filter { ALL, MONTH, TAX, RECEIPT }
    private var activeFilter = Filter.ALL

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExpensesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rvExpenses.adapter = adapter
        binding.btnReload.setOnClickListener { viewModel.load() }
        binding.etSearch.doAfterTextChanged { showFiltered() }

        binding.filterAll.setOnClickListener { selectFilter(Filter.ALL) }
        binding.filterMonth.setOnClickListener { selectFilter(Filter.MONTH) }
        // The API has no tax/receipt flags: these two mirror the HTML's active styling.
        binding.filterTax.setOnClickListener { selectFilter(Filter.TAX) }
        binding.filterReceipt.setOnClickListener { selectFilter(Filter.RECEIPT) }
        updateFilterStyles()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    loading = state.loading
                    failed = state.failed
                    allExpenses = state.expenses
                    binding.progress.visibility =
                        if (state.loading) View.VISIBLE else View.INVISIBLE
                    binding.errorState.isVisible = state.failed
                    updateMonthTotal()
                    showFiltered()
                }
            }
        }
    }

    private fun selectFilter(filter: Filter) {
        activeFilter = filter
        updateFilterStyles()
        showFiltered()
    }

    private fun updateFilterStyles() {
        val pills = mapOf(
            Filter.ALL to binding.filterAll,
            Filter.MONTH to binding.filterMonth,
            Filter.TAX to binding.filterTax,
            Filter.RECEIPT to binding.filterReceipt
        )
        pills.forEach { (filter, pill) ->
            val active = filter == activeFilter
            pill.setBackgroundResource(
                if (active) R.drawable.bg_pill_primary_fixed else R.drawable.bg_pill_surface
            )
            pill.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (active) R.color.on_primary_fixed else R.color.text_secondary
                )
            )
        }
    }

    /** Keeps expenses whose merchant or category contains the search text. */
    private fun showFiltered() {
        val query = _binding?.etSearch?.text?.toString().orEmpty().trim()
        var shown = if (query.isEmpty()) allExpenses else allExpenses.filter {
            it.merchant.orEmpty().contains(query, ignoreCase = true) ||
                    it.categoryName.orEmpty().contains(query, ignoreCase = true) ||
                    it.totalAmount.toString().contains(query, ignoreCase = true)
        }
        if (activeFilter == Filter.MONTH) {
            val currentMonth = YearMonth.now()
            shown = shown.filter { expense ->
                expense.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?.let { YearMonth.from(it) == currentMonth } == true
            }
        }
        binding.emptyState.isVisible =
            !loading && !failed && shown.isEmpty()
        binding.rvExpenses.isVisible = shown.isNotEmpty()
        adapter.submitList(grouped(shown))
    }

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

    private fun updateMonthTotal() {
        val currentMonth = YearMonth.now()
        val inMonth = allExpenses.filter { expense ->
            val date = expense.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            date != null && YearMonth.from(date) == currentMonth
        }
        val currency = inMonth.firstOrNull()?.currencyCode
            ?: allExpenses.firstOrNull()?.currencyCode ?: defaultCurrencyCode()
        val total = inMonth.fold(BigDecimal.ZERO) { acc, expense ->
            acc + (expense.totalAmount ?: BigDecimal.ZERO)
        }
        binding.tvMonthTotal.text = formatAmount(total, currency)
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
