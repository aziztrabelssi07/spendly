
package com.spendly.app.ui.tickets

import com.spendly.app.databinding.FragmentTicketDetailBinding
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

        binding.btnRetry.setOnClickListener {
            viewModel.retry()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.state.collect(::render)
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
        state.ticket?.let {
            binding.tvStatus.setText(it.statusLabel())
        }

        binding.btnRetry.isVisible =
            state.ticket?.extractionStatus == "FAILED"

        binding.progress.isVisible =
            state.loading ||
                    state.image == null ||
                    state.ticket?.extractionStatus == "IN_PROGRESS"

        binding.ivTicket.setImageBitmap(state.image)

        binding.tvScanDate.text =
            state.ticket?.scanDateText().orEmpty()

        val done = state.ticket?.extractionStatus == "DONE"

        binding.tvOcrTitle.isVisible = done
        binding.tvOcrText.text =
            if (done) state.ticket?.ocrText.orEmpty() else ""
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
