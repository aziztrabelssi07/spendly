package com.spendly.app.ui.tickets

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
import androidx.navigation.navOptions
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.spendly.app.R
import com.spendly.app.databinding.FragmentTicketPartsBinding
import com.spendly.app.ui.AppViewModelFactory
import kotlinx.coroutines.launch
import java.io.File

/** S-03: capture a long ticket part by part. S-04: confirm that all parts are captured. */
class TicketPartsFragment : Fragment() {

    private var _binding: FragmentTicketPartsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: TicketPartsViewModel by viewModels { AppViewModelFactory }

    private val adapter = TicketPartAdapter(
        onUp = { viewModel.moveUp(it) },
        onDown = { viewModel.moveDown(it) },
        onDelete = { viewModel.delete(it) }
    )

    private val takePicture =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
            if (saved) viewModel.addParts(listOf(partUri()))
        }

    private val pickImages =
        registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PARTS)) { uris ->
            viewModel.addParts(uris)
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTicketPartsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rvParts.adapter = adapter
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnCamera.setOnClickListener {
            File(requireContext().cacheDir, "scans/part.jpg").delete()
            takePicture.launch(partUri())
        }
        binding.btnGallery.setOnClickListener {
            pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.btnConfirm.setOnClickListener { askConfirmation() }
        binding.btnDiscard.setOnClickListener { askDiscard() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::render) }
                launch {
                    viewModel.messages.collect {
                        Snackbar.make(binding.root, it.asString(requireContext()), Snackbar.LENGTH_LONG).show()
                    }
                }
                launch {
                    viewModel.confirmed.collect {
                        // The parts screen is done: Back from the ticket returns to the list
                        findNavController().navigate(
                            R.id.ticketDetailFragment,
                            bundleOf("ticketId" to viewModel.ticketId),
                            navOptions { popUpTo(R.id.ticketPartsFragment) { inclusive = true } }
                        )
                    }
                }
                launch { viewModel.discarded.collect { findNavController().popBackStack() } }
            }
        }
    }

    private fun render(state: TicketPartsUiState) {
        val parts = state.ticket?.parts.orEmpty().sortedBy { it.order }
        adapter.submitList(parts.mapIndexed { index, part ->
            PartRow(part.id, part.order, index, parts.size, state.thumbs[part.id])
        })
        binding.progress.visibility = if (state.loading || state.busy) View.VISIBLE else View.INVISIBLE
        binding.tvEmpty.isVisible = !state.loading && parts.isEmpty()

        val full = parts.size >= MAX_PARTS
        binding.btnCamera.isEnabled = !state.busy && !full
        binding.btnGallery.isEnabled = !state.busy && !full
        binding.btnConfirm.isEnabled = !state.busy && parts.isNotEmpty()
        binding.btnDiscard.isEnabled = !state.busy
        binding.btnConfirm.setText(if (state.busy) R.string.parts_uploading else R.string.parts_confirm)
    }

    /** S-04: an incomplete ticket must never be analysed, so the user has to say it is complete. */
    private fun askConfirmation() {
        val count = viewModel.state.value.partCount
        if (count == 0) return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.parts_confirm_title)
            .setMessage(getString(R.string.parts_confirm_message, count))
            .setPositiveButton(R.string.parts_confirm_yes) { _, _ -> viewModel.confirm() }
            .setNegativeButton(R.string.parts_confirm_no, null)
            .show()
    }

    private fun askDiscard() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.parts_discard_title)
            .setMessage(R.string.parts_discard_message)
            .setPositiveButton(R.string.parts_discard) { _, _ -> viewModel.discard() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Same file every time: no state to lose if Android kills us while the camera is open. */
    private fun partUri(): Uri {
        val dir = File(requireContext().cacheDir, "scans").apply { mkdirs() }
        return FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            File(dir, "part.jpg")
        )
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
