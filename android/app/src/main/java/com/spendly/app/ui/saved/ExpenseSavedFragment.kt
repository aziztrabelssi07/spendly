package com.spendly.app.ui.saved

import com.spendly.app.ui.AppViewModelFactory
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
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.spendly.app.R
import com.spendly.app.data.model.ExpenseResponse
import com.spendly.app.databinding.FragmentExpenseSavedBinding
import com.spendly.app.ui.budgets.showAlerts
import com.spendly.app.ui.tickets.dateText
import com.spendly.app.ui.tickets.formatAmount
import kotlinx.coroutines.launch

/** Confirmation after validation, with a shortcut to the expense history. */
class ExpenseSavedFragment : Fragment() {

    private var _binding: FragmentExpenseSavedBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExpenseSavedViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExpenseSavedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnScanAnother.setOnClickListener { goTo(R.id.ticketsFragment) }
        binding.btnViewExpenses.setOnClickListener { goTo(R.id.expensesFragment) }
        binding.btnHome.setOnClickListener { goTo(R.id.homeFragment) }

        // B-03: budgets this expense brought close to (or over) their limit
        binding.alertsContainer.isVisible = viewModel.alerts.isNotEmpty()
        binding.alertsContainer.showAlerts(viewModel.alerts)
        binding.btnViewBudgets.isVisible = viewModel.alerts.isNotEmpty()
        binding.btnViewBudgets.setOnClickListener { goTo(R.id.budgetsFragment) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.expense.collect(::render)
            }
        }
    }

    private fun goTo(destinationId: Int) {
        findNavController().navigate(destinationId, null, navOptions {
            launchSingleTop = true
            popUpTo(R.id.homeFragment) { inclusive = false }
        })
    }

    private fun render(expense: ExpenseResponse?) {
        binding.cardSummary.isVisible = expense != null
        if (expense == null) return
        binding.tvSavedMerchant.text = expense.merchant ?: getString(R.string.expense_merchant_unknown)
        binding.tvSavedDate.text = expense.dateText() ?: getString(R.string.expense_date_missing)
        binding.tvSavedCategory.text = expense.categoryName.orEmpty()
        binding.tvSavedTotal.text = expense.totalAmount
            ?.let { formatAmount(it, expense.currencyCode) } ?: getString(R.string.expense_not_found)
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
