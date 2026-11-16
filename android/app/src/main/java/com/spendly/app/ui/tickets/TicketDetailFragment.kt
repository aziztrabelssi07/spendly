package com.spendly.app.ui.tickets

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
import com.google.android.material.snackbar.Snackbar
import com.spendly.app.databinding.FragmentTicketDetailBinding
import kotlinx.coroutines.launch

class TicketDetailFragment : Fragment() {

    private var _binding: FragmentTicketDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: TicketDetailViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTicketDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnRetry.setOnClickListener { viewModel.retry() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::render) }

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
        val ticket = state.ticket
        val status = ticket?.extractionStatus

        binding.ivTicket.setImageBitmap(state.image)
        binding.tvScanDate.text = ticket?.scanDateText().orEmpty()

        binding.tvStatus.isVisible = ticket != null
        ticket?.let { binding.tvStatus.bindStatus(it) }

        binding.btnRetry.isVisible = status == "FAILED"

        binding.progress.visibility =
            if (state.loading || state.image == null || status == "IN_PROGRESS")
                View.VISIBLE else View.INVISIBLE

        val done = status == "DONE"
        binding.cardOcr.isVisible = done
        binding.tvOcrText.text = if (done) ticket?.ocrText.orEmpty() else ""
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}