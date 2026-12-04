package com.spendly.app.ui.home

import com.spendly.app.ui.AppViewModelFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.spendly.app.R
import com.spendly.app.databinding.FragmentHomeBinding
import com.spendly.app.ui.AppViewModel
import com.spendly.app.ui.SessionState
import com.spendly.app.ui.expenses.ExpenseAdapter
import com.spendly.app.ui.tickets.TicketsFragment
import com.spendly.app.ui.tickets.formatAmount
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val appViewModel: AppViewModel by activityViewModels { AppViewModelFactory }
    private val viewModel: HomeViewModel by viewModels { AppViewModelFactory }

    private val adapter = ExpenseAdapter { expense ->
        findNavController().navigate(R.id.expenseDetailFragment, bundleOf("expenseId" to expense.id))
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rvRecent.adapter = adapter
        binding.logoutButton.setOnClickListener { appViewModel.logout() }
        binding.notificationButton.setOnClickListener {
            Toast.makeText(requireContext(), R.string.home_notifications, Toast.LENGTH_SHORT).show()
        }
        binding.btnPending.setOnClickListener {
            Toast.makeText(requireContext(), R.string.home_pending_empty, Toast.LENGTH_SHORT).show()
        }

        binding.btnBudgets.setOnClickListener { findNavController().navigate(R.id.budgetsFragment) }
        binding.btnSavings.setOnClickListener { findNavController().navigate(R.id.savingsFragment) }
        binding.btnScan.setOnClickListener { openTickets(TicketsFragment.ACTION_SCAN) }
        binding.btnImport.setOnClickListener { openTickets(TicketsFragment.ACTION_IMPORT) }
        binding.btnScanFirst.setOnClickListener { openTickets(TicketsFragment.ACTION_SCAN) }
        binding.btnSeeAll.setOnClickListener { findNavController().navigate(R.id.expensesFragment) }

        val locale = Locale.getDefault()
        val today = LocalDate.now()
        val month = today.format(DateTimeFormatter.ofPattern("LLLL", locale))
            .replaceFirstChar { it.titlecase(locale) }
        binding.tvPulse.text = getString(R.string.home_pulse, month)
        binding.tvHeroMonth.text = getString(R.string.home_month_spending, month)
        binding.tvDaysLeft.text =
            getString(R.string.home_days_left, today.lengthOfMonth() - today.dayOfMonth + 1)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    appViewModel.session.collect { state ->
                        if (state is SessionState.LoggedIn) {
                            binding.welcomeText.text = getString(R.string.welcome, state.session.name)
                        }
                    }
                }
                launch { viewModel.state.collect(::render) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.load()
    }

    /** The scan / import buttons open the Tickets screen and start the camera or the gallery. */
    private fun openTickets(action: String) {
        findNavController().navigate(R.id.ticketsFragment, bundleOf(TicketsFragment.ARG_ACTION to action))
    }

    private fun render(state: HomeUiState) {
        val month = state.month
        val amount = month?.total ?: BigDecimal.ZERO
        val currencyCode = month?.currencyCode

        binding.tvHeroSymbol.text = currencySymbol(currencyCode)
        binding.tvHeroAmount.text = formatAmount(amount, null)
        binding.tvHeroCaption.text = getString(R.string.home_total_caption)

        // ExpenseAdapter now renders either section headers or expense rows.
        adapter.submitList(state.recent.map { ExpenseAdapter.Item.Expense(it) })
        val empty = state.loaded && state.recent.isEmpty()
        binding.emptyCard.isVisible = empty
        binding.rvRecent.isVisible = !empty
        binding.tvTotalCount.text = getString(R.string.home_total_count, state.totalExpenses)
        binding.btnSeeAll.isVisible = state.totalExpenses > 0
    }

    private fun currencySymbol(code: String?): String {
        if (!code.isNullOrBlank()) {
            return try {
                Currency.getInstance(code).symbol
            } catch (e: IllegalArgumentException) {
                code
            }
        }
        return NumberFormat.getCurrencyInstance(Locale.getDefault()).currency?.symbol.orEmpty()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
