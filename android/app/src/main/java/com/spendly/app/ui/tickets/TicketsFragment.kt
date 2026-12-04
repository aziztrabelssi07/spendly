package com.spendly.app.ui.tickets

import com.spendly.app.ui.AppViewModelFactory
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.PickVisualMediaRequest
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
import com.spendly.app.R
import com.spendly.app.databinding.FragmentTicketsBinding
import kotlinx.coroutines.launch
import java.io.File

class TicketsFragment : Fragment() {

    private var _binding: FragmentTicketsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: TicketsViewModel by viewModels { AppViewModelFactory }
    private val adapter = TicketAdapter { ticket ->
        // A draft is a long ticket still being captured: it goes back to its parts
        val destination = if (ticket.extractionStatus == "DRAFT") R.id.ticketPartsFragment else R.id.ticketDetailFragment
        findNavController().navigate(destination, bundleOf("ticketId" to ticket.id))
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
        binding.btnImport.setOnClickListener { startImport() }
        binding.btnLongTicket.setOnClickListener { viewModel.startLongTicket() }
        return binding.root
    }

    private fun startScan() {
        File(requireContext().cacheDir, "scans/current.jpg").delete()
        takePicture.launch(scanUri())
    }

    private fun startImport() {
        pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rvTickets.adapter = adapter
        binding.btnScan.setOnClickListener { startScan() }

        // Coming from the home buttons: start the camera / gallery straight away, only once
        when (arguments?.getString(ARG_ACTION)) {
            ACTION_SCAN -> startScan()
            ACTION_IMPORT -> startImport()
        }
        arguments?.remove(ARG_ACTION)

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

                launch {
                    viewModel.draftOpened.collect { id ->
                        findNavController().navigate(R.id.ticketPartsFragment, bundleOf("ticketId" to id))
                    }
                }

                // Automatically open the ticket after upload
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
        // INVISIBLE (not GONE) so the layout doesn't jump when loading starts
        binding.progress.visibility =
            if (state.loading || state.uploading) View.VISIBLE else View.INVISIBLE
        binding.emptyState.isVisible = !state.loading && state.tickets.isEmpty()
        binding.btnScan.isEnabled = !state.uploading
        binding.btnImport.isEnabled = !state.uploading
        binding.btnLongTicket.isEnabled = !state.uploading
        binding.btnScan.setText(
            if (state.uploading) R.string.tickets_uploading else R.string.tickets_scan
        )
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

    companion object {
        const val ARG_ACTION = "action"
        const val ACTION_SCAN = "scan"
        const val ACTION_IMPORT = "import"
    }
}
