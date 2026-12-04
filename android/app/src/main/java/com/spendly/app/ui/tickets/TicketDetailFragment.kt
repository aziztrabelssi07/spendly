package com.spendly.app.ui.tickets

import com.spendly.app.ui.AppViewModelFactory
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
import androidx.navigation.navOptions
import com.google.android.material.snackbar.Snackbar
import com.spendly.app.R
import com.spendly.app.data.model.ExpenseResponse
import com.spendly.app.databinding.FragmentTicketDetailBinding
import com.spendly.app.databinding.ItemExpenseLineBinding
import kotlinx.coroutines.launch

class TicketDetailFragment : Fragment() {

    private var _binding: FragmentTicketDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: TicketDetailViewModel by viewModels { AppViewModelFactory }

    /** Last emitted state, kept so the demo state tabs can re-render immediately. */
    private var lastState: TicketDetailUiState? = null

    /** null means "follow the real scan status"; a value previews another HTML state. */
    private var previewStatus: String? = null

    /** The draft redirect must happen once, not on every state that arrives before the screen is gone. */
    private var redirected = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTicketDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnRetry.setOnClickListener {
            previewStatus = null
            viewModel.retry()
        }

        // The HTML screen is a sprint demo: the tabs preview each extraction state.
        listOf(
            binding.tabProgress to "IN_PROGRESS",
            binding.tabDone to "DONE",
            binding.tabFailed to "FAILED"
        ).forEach { (tab, status) ->
            tab.setOnClickListener {
                previewStatus = status
                lastState?.let(::render)
            }
        }

        binding.ivTicket.setOnClickListener { binding.ticketImageModal.isVisible = true }
        binding.btnCloseTicketImage.setOnClickListener {
            binding.ticketImageModal.isVisible = false
        }
        binding.ticketImageModal.setOnClickListener {
            binding.ticketImageModal.isVisible = false
        }

        // Retake: back to the Scan screen, which opens the camera straight away
        binding.btnRetake.setOnClickListener {
            findNavController().navigate(
                R.id.ticketsFragment,
                bundleOf(TicketsFragment.ARG_ACTION to TicketsFragment.ACTION_SCAN),
                navOptions { popUpTo(R.id.ticketsFragment) { inclusive = true } }
            )
        }

        // Single dynamic CTA, as in the HTML: Extracting… / Review & Save / Retry Scan.
        binding.btnReview.setOnClickListener {
            val status = previewStatus ?: lastState?.ticket?.extractionStatus
            if (status == "FAILED") {
                previewStatus = null
                viewModel.retry()
            } else {
                // V-01: open the review screen for this ticket's expense
                findNavController().navigate(
                    R.id.reviewFragment,
                    bundleOf("ticketId" to requireArguments().getLong("ticketId"))
                )
            }
        }

        // "Enter Manually": the server gives a failed ticket an empty expense, then the same form opens.
        binding.btnEnterManual.setOnClickListener { viewModel.enterManually() }

        // S-03: the next part of a long ticket
        binding.tvPartIndicator.setOnClickListener { viewModel.nextPart() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::render) }

                launch {
                    viewModel.manualReady.collect {
                        findNavController().navigate(
                            R.id.reviewFragment,
                            bundleOf("ticketId" to requireArguments().getLong("ticketId"))
                        )
                    }
                }

                launch {
                    viewModel.errors.collect {
                        Snackbar.make(
                            binding.root,
                            it.asString(requireContext()),
                            Snackbar.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.startPolling()
    }

    override fun onStop() {
        viewModel.stopPolling()
        super.onStop()
    }

    private fun render(state: TicketDetailUiState) {
        lastState = state
        val ticket = state.ticket
        val status = previewStatus ?: ticket?.extractionStatus

        // A draft is still being captured: its place is the parts screen
        if (ticket?.extractionStatus == "DRAFT") {
            if (redirected) return
            redirected = true
            findNavController().navigate(
                R.id.ticketPartsFragment,
                bundleOf("ticketId" to ticket.id),
                navOptions { popUpTo(R.id.ticketDetailFragment) { inclusive = true } }
            )
            return
        }

        // S-03: "Part 2/3 ›" on a long ticket
        val partCount = ticket?.parts?.size ?: 0
        binding.tvPartIndicator.isVisible = partCount > 1
        binding.tvPartIndicator.text = getString(R.string.ticket_part_indicator, state.partIndex + 1, partCount)

        // E-07: a temporary AI outage is not the user's fault and a retry will probably work
        val unavailable = status == "FAILED" && previewStatus == null && ticket?.failureReason == "AI_UNAVAILABLE"
        binding.tvFailedTitle.setText(if (unavailable) R.string.scan_unavailable_title else R.string.scan_failed_title)
        binding.tvFailedBody.setText(if (unavailable) R.string.scan_unavailable_body else R.string.scan_failed_body)
        binding.btnRetake.isVisible = !unavailable

        binding.ivTicket.setImageBitmap(state.image)
        binding.ivFullTicket.setImageBitmap(state.image)
        binding.tvScanDate.text = ticket?.scanDateText().orEmpty()

        // Hide the real status pill while the demo tabs preview a different state.
        binding.tvStatus.isVisible = ticket != null && previewStatus == null
        ticket?.let { binding.tvStatus.bindStatus(it) }

        // One CTA replaces the two fixed buttons from the original layout.
        binding.btnRetry.isVisible = false
        binding.btnReview.isVisible = true
        binding.btnReview.isEnabled = status != null && status != "IN_PROGRESS"
        binding.btnReview.setText(
            when (status) {
                "DONE" -> R.string.scan_cta_review
                "FAILED" -> if (unavailable) R.string.scan_cta_retry_analysis else R.string.scan_cta_retry
                else -> R.string.scan_cta_extracting
            }
        )
        binding.btnReview.setIconResource(
            when (status) {
                "DONE" -> R.drawable.ic_task_alt
                "FAILED" -> R.drawable.ic_replay
                else -> R.drawable.ic_hourglass_top
            }
        )

        // Status block: extracting / done / failed (header title follows it)
        val inProgress = status == null || status == "IN_PROGRESS"
        binding.groupProgress.isVisible = inProgress
        binding.groupDone.isVisible = status == "DONE"
        binding.groupFailed.isVisible = status == "FAILED"

        // The receipt scan bar and the three demo-style tabs follow the real status.
        binding.scanBar.isVisible = inProgress
        binding.scanGlow.isVisible = inProgress
        listOf(
            binding.tabProgress to inProgress,
            binding.tabDone to (status == "DONE"),
            binding.tabFailed to (status == "FAILED")
        ).forEach { (tab, active) ->
            tab.setBackgroundResource(
                if (active) R.drawable.bg_tab_active else R.drawable.bg_tab_inactive
            )
            tab.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    when {
                        !active -> R.color.text_secondary
                        status == "FAILED" -> R.color.danger
                        else -> R.color.primary
                    }
                )
            )
        }

        binding.tvHeaderTitle.setText(
            when (status) {
                "DONE" -> R.string.scan_title_done
                "FAILED" -> R.string.scan_title_failed
                else -> R.string.scan_title_progress
            }
        )

        binding.progress.visibility =
            if (state.loading || state.image == null || status == "IN_PROGRESS")
                View.VISIBLE else View.INVISIBLE

        val done = status == "DONE"
        val ocrText = if (done) ticket?.ocrText.orEmpty() else ""
        binding.cardOcr.isVisible = ocrText.isNotEmpty()
        binding.tvOcrText.text = ocrText

        bindExpense(state.expense)
    }

    private fun bindExpense(expense: ExpenseResponse?) {
        binding.cardExpense.isVisible = expense != null
        if (expense == null) return

        val pending = expense.status == "PENDING"

        binding.tvMerchant.text = expense.merchant ?: getString(R.string.expense_merchant_unknown)
        binding.tvExpenseDate.text = expense.dateText() ?: getString(R.string.expense_date_missing)
        binding.tvExpenseStatus.bindExpenseStatus(expense.status)       // V-04: Pending / Validated
        binding.tvCategory.text = expense.categoryName ?: getString(R.string.expense_not_found)
        binding.tvTotal.text = expense.totalAmount
            ?.let { formatAmount(it, expense.currencyCode) } ?: getString(R.string.expense_not_found)
        binding.tvTax.text = expense.taxAmount
            ?.let { formatAmount(it, expense.currencyCode) } ?: getString(R.string.expense_not_found)

        // V-03 warning and V-01 button: only while the expense is still pending
        binding.tvInconsistent.isVisible = pending && expense.inconsistent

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
