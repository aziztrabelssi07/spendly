package com.spendly.app.ui.savings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.spendly.app.R
import com.spendly.app.databinding.DialogSavingsDepositBinding
import com.spendly.app.databinding.DialogSavingsGoalFormBinding
import com.spendly.app.databinding.FragmentSavingsBinding
import com.spendly.app.data.model.SavingsGoalResponse
import com.spendly.app.ui.AppViewModelFactory
import com.spendly.app.ui.review.toAmount
import com.spendly.app.ui.tickets.formatAmount
import com.spendly.app.ui.tickets.toDisplay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs

/** Manual savings goals. This screen tracks savings in the app; it never moves real money. */
class SavingsFragment : Fragment() {

    private var _binding: FragmentSavingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SavingsViewModel by viewModels { AppViewModelFactory }
    private val adapter = SavingsAdapter(
        onOpen = { openDetail(it) },
        onDeposit = { showDepositForm(it) },
        onEdit = { showGoalForm(it) },
        onDelete = { confirmDelete(it) }
    )

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSavingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rvSavings.adapter = adapter
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnAdd.setOnClickListener { showGoalForm() }
        binding.btnAddFirst.setOnClickListener { showGoalForm() }
        binding.btnReload.setOnClickListener { viewModel.load() }
        binding.btnSaveSuggestion.setOnClickListener { viewModel.depositSuggestion() }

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

    private fun render(state: SavingsUiState) {
        adapter.submitList(state.goals)
        binding.progress.visibility = if (state.loading || state.saving) View.VISIBLE else View.INVISIBLE

        binding.errorState.isVisible = state.failed
        binding.emptyState.isVisible = !state.loading && !state.failed && state.goals.isEmpty()
        binding.rvSavings.isVisible = state.goals.isNotEmpty()

        renderRate(state)
        renderSuggestion(state)
    }

    private fun renderRate(state: SavingsUiState) {
        val rate = state.rate
        if (rate == null
            || (rate.spentThisMonth.signum() <= 0 && rate.savedThisMonth.signum() <= 0)
        ) {
            binding.rateCard.isVisible = false
            return
        }
        binding.rateCard.isVisible = true

        val code = rate.currencyCode
        binding.tvRate.text = if (rate.spentThisMonth.signum() <= 0) {
            getString(R.string.savings_rate_no_spending)
        } else {
            getString(R.string.savings_rate_body, rate.percent)
        }
        binding.tvRateAmounts.text = getString(
            R.string.savings_rate_amounts,
            formatAmount(rate.savedThisMonth, code),
            formatAmount(rate.spentThisMonth, code)
        )

        val change = rate.percent - rate.previousPercent
        val (textRes, colorRes) = when {
            change > 0 -> R.string.savings_rate_trend_up to R.color.primary
            change < 0 -> R.string.savings_rate_trend_down to R.color.chart_6
            else -> R.string.savings_rate_trend_same to R.color.text_secondary
        }
        binding.tvRateTrend.text = getString(textRes, abs(change))
        binding.tvRateTrend.setTextColor(ContextCompat.getColor(requireContext(), colorRes))
    }

    private fun renderSuggestion(state: SavingsUiState) {
        val suggestion = state.suggestion
        val canSuggest = suggestion.amount.signum() > 0 && state.goals.isNotEmpty()
        binding.suggestionCard.isVisible = canSuggest
        if (canSuggest) {
            val code = suggestion.currencyCode
            binding.tvSuggestion.text = getString(
                R.string.savings_suggestion,
                formatAmount(suggestion.leftoverAmount, code),
                formatAmount(suggestion.amount, code)
            )
            binding.tvSuggestionHint.text = getString(R.string.savings_suggestion_hint, suggestion.percent)
            binding.btnSaveSuggestion.isEnabled = !state.saving
        }
    }

    private fun openDetail(goal: SavingsGoalResponse) {
        findNavController().navigate(
            R.id.savingsGoalDetailFragment,
            bundleOf("goalId" to goal.id)
        )
    }

    /** Creates a goal when [goal] is null, otherwise renames it or changes its target and deadline. */
    private fun showGoalForm(goal: SavingsGoalResponse? = null) {
        val form = DialogSavingsGoalFormBinding.inflate(layoutInflater)
        var selectedDeadline = goal?.deadline?.let(LocalDate::parse)

        if (goal != null) {
            form.etName.setText(goal.name)
            form.etTarget.setText(goal.targetAmount.stripTrailingZeros().toPlainString())
            form.etDeadline.setText(selectedDeadline?.toDisplay())
        }

        form.etDeadline.setOnClickListener {
            pickDeadline(selectedDeadline) { picked ->
                selectedDeadline = picked
                form.etDeadline.setText(picked.toDisplay())
                form.tilDeadline.error = null
            }
        }
        // The end icon clears an optional deadline.
        form.tilDeadline.setEndIconOnClickListener {
            selectedDeadline = null
            form.etDeadline.setText("")
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (goal == null) R.string.savings_create_title else R.string.savings_edit_title)
            .setView(form.root)
            .setPositiveButton(
                if (goal == null) R.string.savings_save_goal else R.string.savings_save_changes,
                null
            )
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val name = form.etName.text?.toString().orEmpty().trim()
                if (name.isEmpty()) {
                    form.tilName.error = getString(R.string.savings_error_name)
                    return@setOnClickListener
                }
                val target = form.etTarget.text?.toString().orEmpty().toAmount()
                if (target == null || target.signum() <= 0) {
                    form.tilTarget.error = getString(R.string.savings_error_amount)
                    return@setOnClickListener
                }
                val deadline = selectedDeadline?.toString()
                if (goal == null) viewModel.create(name, target, deadline)
                else viewModel.update(goal.id, name, target, deadline)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun showDepositForm(goal: SavingsGoalResponse) {
        val form = DialogSavingsDepositBinding.inflate(layoutInflater)
        form.tvDepositGoal.text = goal.name
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.savings_deposit_title)
            .setView(form.root)
            .setPositiveButton(R.string.savings_save_deposit, null)
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val amount = form.etAmount.text?.toString().orEmpty().toAmount()
                if (amount == null || amount.signum() <= 0) {
                    form.tilAmount.error = getString(R.string.savings_error_amount)
                    return@setOnClickListener
                }
                viewModel.deposit(goal.id, amount, form.etNote.text?.toString())
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun confirmDelete(goal: SavingsGoalResponse) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.savings_delete)
            .setMessage(R.string.savings_delete_confirm)
            .setPositiveButton(R.string.savings_delete) { _, _ -> viewModel.delete(goal.id) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** The picker works in UTC milliseconds, so every conversion stays in UTC. */
    private fun pickDeadline(current: LocalDate?, onPicked: (LocalDate) -> Unit) {
        val selection = (current ?: LocalDate.now())
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val picker = MaterialDatePicker.Builder.datePicker().setSelection(selection).build()
        picker.addOnPositiveButtonClickListener { millis ->
            onPicked(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
        }
        picker.show(childFragmentManager, "savings-deadline")
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
