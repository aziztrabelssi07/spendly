package com.spendly.app.ui.stats

import com.spendly.app.ui.AppViewModelFactory
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.chip.Chip
import com.spendly.app.R
import com.spendly.app.data.model.StatisticsResponse
import com.spendly.app.databinding.FragmentStatisticsBinding
import com.spendly.app.databinding.ItemCategoryStatBinding
import com.spendly.app.ui.tickets.formatAmount
import com.spendly.app.ui.tickets.toDisplay
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Totals per week / month / year and a chart of the spending by category. */
class StatisticsFragment : Fragment() {

    private var _binding: FragmentStatisticsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StatisticsViewModel by viewModels { AppViewModelFactory }

    /** Mirrors the HTML highlightCategory(): tap a slice or legend row to inspect it. */
    private var highlightedCategory: Int? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentStatisticsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            viewModel.selectPeriod(
                when (checkedId) {
                    R.id.btnWeek -> StatsPeriod.WEEK
                    R.id.btnYear -> StatsPeriod.YEAR
                    else -> StatsPeriod.MONTH
                }
            )
        }
        binding.btnPrev.setOnClickListener { viewModel.previous() }
        binding.btnNext.setOnClickListener { viewModel.next() }
        binding.btnReload.setOnClickListener { viewModel.load() }

        // Select the current period without triggering a reload
        binding.toggle.check(
            when (viewModel.state.value.period) {
                StatsPeriod.WEEK -> R.id.btnWeek
                StatsPeriod.YEAR -> R.id.btnYear
                StatsPeriod.MONTH -> R.id.btnMonth
            }
        )

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.load()
    }

    private fun render(state: StatisticsUiState) {
        binding.progress.visibility = if (state.loading) View.VISIBLE else View.INVISIBLE
        binding.groupError.isVisible = state.failed && state.stats == null
        binding.btnNext.isEnabled = state.offset < 0
        binding.btnNext.alpha = if (state.offset < 0) 1f else 0.3f

        val stats = state.stats
        binding.cardCategories.isVisible = stats != null
        if (stats == null) return

        binding.tvRange.text = rangeText(stats)
        binding.tvTotal.text = formatAmount(stats.total, stats.currencyCode)
        binding.tvCurrencyCode.text = stats.currencyCode
        binding.tvCount.text =
            resources.getQuantityString(R.plurals.stats_expense_count, stats.expenseCount.toInt(), stats.expenseCount)
        binding.tvDailyAverage.text = dailyAverage(stats)

        bindCurrencies(stats)
        bindCategories(stats)
    }

    /** One chip per currency, only when the period has more than one (amounts are never mixed). */
    private fun bindCurrencies(stats: StatisticsResponse) {
        val codes = stats.availableCurrencies
        binding.chipsCurrency.isVisible = codes.size > 1
        binding.chipsCurrency.removeAllViews()
        if (codes.size <= 1) return
        for (code in codes) {
            val chip = Chip(requireContext()).apply {
                text = code
                isCheckable = true
                isChecked = code == stats.currencyCode
                setOnClickListener { viewModel.selectCurrency(code) }
            }
            binding.chipsCurrency.addView(chip)
        }
    }

    private fun bindCategories(stats: StatisticsResponse) {
        val empty = stats.categories.isEmpty()
        binding.tvEmpty.isVisible = empty
        binding.chart.isVisible = !empty
        binding.donutCenter.isVisible = !empty
        if (empty) {
            binding.legend.removeAllViews()
            return
        }

        if (highlightedCategory != null && highlightedCategory!! >= stats.categories.size) {
            highlightedCategory = null
        }
        val selected = highlightedCategory?.let { stats.categories[it] }
        binding.tvDonutValue.text = when {
            selected != null -> formatAmount(selected.total, stats.currencyCode)
            else -> stats.categories.size.toString()
        }
        binding.tvDonutMeta.text = when {
            selected != null -> getString(R.string.stats_category_share, selected.name, selected.percent)
            else -> stats.categories.maxByOrNull { it.percent }?.let {
                getString(R.string.stats_top_category, it.name, it.percent)
            }.orEmpty()
        }

        fun toggleHighlight(index: Int) {
            highlightedCategory = if (highlightedCategory == index) null else index
            bindCategories(stats)
        }

        binding.legend.removeAllViews()
        binding.chart.setShares(stats.categories.map { it.percent })
        binding.chart.setHighlight(highlightedCategory)
        binding.chart.onSliceClick = { index -> toggleHighlight(index) }

        stats.categories.forEachIndexed { index, category ->
            val row = ItemCategoryStatBinding.inflate(layoutInflater, binding.legend, false)
            row.root.isClickable = true
            row.root.isFocusable = true
            row.root.setOnClickListener { toggleHighlight(index) }
            row.viewDot.backgroundTintList = ColorStateList.valueOf(binding.chart.colorAt(index))
            row.ivCategoryIcon.setImageResource(categoryIcon(category.code))
            row.tvCategoryName.text = category.name
            row.tvCategoryAmount.text = formatAmount(category.total, stats.currencyCode)
            row.tvCategoryPercent.text = getString(R.string.stats_percent_of_total, category.percent)
            row.progressBar.progress = category.percent.toInt().coerceIn(0, 100)
            binding.legend.addView(row.root)
        }
    }

    private fun categoryIcon(code: String) = when (code.uppercase(Locale.getDefault())) {
        "FOOD", "DINING", "CAFE", "COFFEE", "RESTAURANT" -> R.drawable.ic_restaurant
        "GROCERY", "GROCERIES", "MARKET" -> R.drawable.ic_shopping_cart
        "TRANSPORT", "TRANSPORTATION", "TAXI", "FUEL" -> R.drawable.ic_directions_subway
        "SHOPPING", "RETAIL" -> R.drawable.ic_shopping_bag
        "SUBSCRIPTION", "SUBSCRIPTIONS", "BILLS" -> R.drawable.ic_sync_saved_locally
        else -> R.drawable.ic_receipt_long
    }

    private fun dailyAverage(stats: StatisticsResponse): String {
        val from = LocalDate.parse(stats.from)
        val to = LocalDate.parse(stats.to)
        val days = ChronoUnit.DAYS.between(from, to) + 1
        if (days <= 0) return formatAmount(BigDecimal.ZERO, stats.currencyCode)
        val average = stats.total.divide(BigDecimal.valueOf(days), 2, RoundingMode.HALF_UP)
        return formatAmount(average, stats.currencyCode)
    }

    private fun rangeText(stats: StatisticsResponse): String {
        val from = LocalDate.parse(stats.from)
        val to = LocalDate.parse(stats.to)
        val locale = Locale.getDefault()
        return when (stats.period) {
            "YEAR" -> from.year.toString()
            "MONTH" -> from.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
                .replaceFirstChar { it.titlecase(locale) }
            else -> "${from.toDisplay()} – ${to.toDisplay()}"
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
