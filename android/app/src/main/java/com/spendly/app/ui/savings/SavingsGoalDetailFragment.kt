package com.spendly.app.ui.savings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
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
import com.spendly.app.data.model.SavingsGoalResponse
import com.spendly.app.databinding.DialogSavingsDepositBinding
import com.spendly.app.databinding.FragmentSavingsGoalDetailBinding
import com.spendly.app.ui.AppViewModelFactory
import com.spendly.app.ui.review.toAmount
import com.spendly.app.ui.tickets.formatAmount
import com.spendly.app.ui.tickets.toDisplay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/** One goal with its full deposit / withdrawal history. Nothing here moves real money. */
class SavingsGoalDetailFragment : Fragment() {

    private var _binding: FragmentSavingsGoalDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SavingsGoalDetailViewModel by viewModels { AppViewModelFactory }
    private val adapter = SavingsMovementAdapter()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSavingsGoalDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rvMovements.adapter = adapter
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnReload.setOnClickListener { viewModel.load() }
        binding.btnDeposit.setOnClickListener { viewModel.state.value.goal?.let { showDepositForm(it) } }
        binding.btnWithdraw.setOnClickListener { viewModel.state.value.goal?.let { showWithdrawForm(it) } }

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

    private fun render(state: SavingsGoalDetailUiState) {
        binding.progress.visibility =
            if (state.loading || state.saving) View.VISIBLE else View.INVISIBLE
        binding.errorState.isVisible = state.failed
        binding.summaryCard.isVisible = state.goal != null
        binding.rvMovements.isVisible = state.movements.isNotEmpty()
        binding.tvHistoryEmpty.isVisible = state.goal != null && state.movements.isEmpty()

        val goal = state.goal ?: return
        adapter.submitList(state.movements)
        bindGoal(goal)

        binding.btnDeposit.isEnabled = !state.saving
        binding.btnWithdraw.isEnabled = !state.saving && state.canWithdraw
    }

    private fun bindGoal(goal: SavingsGoalResponse) {
        val currency = goal.currencyCode
        binding.tvGoalName.text = goal.name
        binding.tvAmounts.text = getString(
            R.string.savings_saved_of,
            formatAmount(goal.savedAmount, currency),
            formatAmount(goal.targetAmount, currency)
        )
        binding.progressBar.progress = goal.percent.roundToInt().coerceIn(0, 100)

        val deadline = goal.deadline
        val monthlyTarget = goal.monthlyTarget
        val showPace = deadline != null && monthlyTarget != null && goal.status != "COMPLETED"
        binding.tvPace.isVisible = showPace
        if (showPace) {
            val date = runCatching { LocalDate.parse(deadline!!).toDisplay() }.getOrDefault(deadline!!)
            binding.tvPace.text = getString(
                R.string.savings_monthly_target,
                formatAmount(monthlyTarget!!, currency),
                date
            )
        }

        val (colorRes, text) = when {
            goal.status == "COMPLETED" ->
                R.color.primary to getString(R.string.savings_completed)
            deadline != null && goal.onTrack == true ->
                R.color.primary to getString(R.string.savings_on_track)
            deadline != null && goal.onTrack == false ->
                R.color.chart_6 to getString(
                    R.string.savings_behind,
                    formatAmount(goal.behindAmount ?: goal.remainingAmount, currency)
                )
            else -> R.color.chart_3 to getString(
                R.string.savings_remaining, formatAmount(goal.remainingAmount, currency)
            )
        }
        val color = ContextCompat.getColor(requireContext(), colorRes)
        binding.progressBar.progressTintList = android.content.res.ColorStateList.valueOf(color)
        binding.tvStatus.text = text
        binding.tvStatus.setTextColor(color)
    }

    private fun showDepositForm(goal: SavingsGoalResponse) {
        showAmountDialog(
            goal = goal,
            titleRes = R.string.savings_deposit_title,
            hintRes = R.string.savings_deposit_amount,
            actionRes = R.string.savings_save_deposit,
            onConfirm = { amount, note -> viewModel.deposit(amount, note) }
        )
    }

    private fun showWithdrawForm(goal: SavingsGoalResponse) {
        showAmountDialog(
            goal = goal,
            titleRes = R.string.savings_withdraw_title,
            hintRes = R.string.savings_withdraw_amount,
            actionRes = R.string.savings_withdraw_action,
            onConfirm = { amount, note -> viewModel.withdraw(amount, note) },
            maxAmount = goal.savedAmount
        )
    }

    private fun showAmountDialog(
        goal: SavingsGoalResponse,
        titleRes: Int,
        hintRes: Int,
        actionRes: Int,
        onConfirm: (amount: java.math.BigDecimal, note: String?) -> Unit,
        maxAmount: java.math.BigDecimal? = null
    ) {
        val form = DialogSavingsDepositBinding.inflate(layoutInflater)
        form.tvDepositGoal.text = goal.name
        form.tilAmount.setHint(hintRes)
        if (maxAmount != null) {
            form.tilAmount.helperText = getString(
                R.string.savings_withdraw_max,
                formatAmount(maxAmount, goal.currencyCode)
            )
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(titleRes)
            .setView(form.root)
            .setPositiveButton(actionRes, null)
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val amount = form.etAmount.text?.toString().orEmpty().toAmount()
                if (amount == null || amount.signum() <= 0) {
                    form.tilAmount.error = getString(R.string.savings_error_amount)
                    return@setOnClickListener
                }
                if (maxAmount != null && amount > maxAmount) {
                    form.tilAmount.error = getString(R.string.savings_error_withdraw)
                    return@setOnClickListener
                }
                onConfirm(amount, form.etNote.text?.toString())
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
