
package com.spendly.app.ui.tickets

import com.spendly.app.R
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.spendly.app.databinding.FragmentTicketsBinding
import kotlinx.coroutines.launch
import java.io.File


class TicketsFragment : Fragment() {

    private var _binding: FragmentTicketsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: TicketsViewModel by viewModels()
    private val adapter = TicketAdapter { ticket ->
        findNavController().navigate(R.id.ticketDetailFragment, bundleOf("ticketId" to ticket.id))
    }

    private val takePicture =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
            if (saved) viewModel.upload(scanUri())
        }

    private val pickImage =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) viewModel.upload(uri)
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTicketsBinding.inflate(inflater, container, false)
        binding.btnImport.setOnClickListener {
            pickImage.launch(
                androidx.activity.result.PickVisualMediaRequest(
                    ActivityResultContracts.PickVisualMedia.ImageOnly
                )
            )
        }
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rvTickets.adapter = adapter
        binding.btnScan.setOnClickListener {
            File(requireContext().cacheDir, "scans/current.jpg").delete()
            takePicture.launch(scanUri())
        }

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

                // ADDED: automatically open the ticket after upload
                launch {
                    viewModel.opened.collect { id ->
                        findNavController().navigate(
                            R.id.ticketDetailFragment,
                            bundleOf("ticketId" to id)
                        )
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

    private fun render(state: TicketsUiState) {
        adapter.submitList(state.tickets)
        binding.progress.isVisible = state.loading || state.uploading
        binding.tvEmpty.isVisible = !state.loading && state.tickets.isEmpty()
        binding.btnScan.isEnabled = !state.uploading
        binding.btnImport.isEnabled = !state.uploading
    }

    /** Same file every time: no state to lose if Android kills us while the camera is open. */
    private fun scanUri(): Uri {
        val dir = File(requireContext().cacheDir, "scans").apply { mkdirs() }
        return FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            File(dir, "current.jpg")
        )
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
