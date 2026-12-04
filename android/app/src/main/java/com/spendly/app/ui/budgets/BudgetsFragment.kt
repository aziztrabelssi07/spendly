package com.spendly.app.ui.budgets

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.spendly.app.R
import com.spendly.app.databinding.DialogBudgetFormBinding
import com.spendly.app.databinding.FragmentBudgetsBinding
import com.spendly.app.ui.AppViewModelFactory
import com.spendly.app.ui.review.toAmount
import kotlinx.coroutines.launch

/** B-01 (add a budget) and B-02 (how much of each is used). */
class BudgetsFragment : Fragment() {

    private var _binding: FragmentBudgetsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: BudgetsViewModel by viewModels { AppViewModelFactory }
    private val adapter = BudgetAdapter()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBudgetsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rvBudgets.adapter = adapter
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnAdd.setOnClickListener { showForm() }
        binding.btnAddFirst.setOnClickListener { showForm() }
        binding.btnReload.setOnClickListener { viewModel.load() }
        binding.cardSavings.setOnClickListener { findNavController().navigate(R.id.savingsFragment) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::render) }
                launch {
                    viewModel.messages.collect {
                        Snackbar.make(binding.root, it.asString(requireContext()), Snackbar.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.load()
    }

    private fun render(state: BudgetsUiState) {
        adapter.submitList(state.budgets)
        binding.progress.visibility = if (state.loading || state.saving) View.VISIBLE else View.INVISIBLE
        binding.errorState.isVisible = state.failed
        binding.emptyState.isVisible = !state.loading && !state.failed && state.budgets.isEmpty()
        binding.rvBudgets.isVisible = state.budgets.isNotEmpty()
    }

    /** B-01: category, period and limit. A wrong amount keeps the form open with a message. */
    private fun showForm() {
        val categories = viewModel.state.value.categories
        if (categories.isEmpty()) {                       // still loading, or it failed: try again
            viewModel.load()
            return
        }
        val form = DialogBudgetFormBinding.inflate(layoutInflater)
        form.categoryDropdown.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, categories.map { it.name })
        )
        var selected = 0
        form.categoryDropdown.setText(categories[0].name, false)
        form.categoryDropdown.setOnItemClickListener { _, _, position, _ -> selected = position }
        form.togglePeriod.check(R.id.btnMonthly)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.budget_add_title)
            .setView(form.root)
            .setPositiveButton(R.string.budget_save, null)    // set below: it must not close on a mistake
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val amount = form.etThreshold.text?.toString().orEmpty().toAmount()
                if (amount == null || amount.signum() <= 0) {
                    form.tilThreshold.error = getString(R.string.budget_error_amount)
                    return@setOnClickListener
                }
                val period = when (form.togglePeriod.checkedButtonId) {
                    R.id.btnWeekly -> "WEEKLY"
                    R.id.btnYearly -> "YEARLY"
                    else -> "MONTHLY"
                }
                viewModel.create(categories[selected].code, period, amount)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
