package com.spendly.app.ui.home

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.spendly.app.R
import com.spendly.app.databinding.FragmentHomeBinding
import com.spendly.app.ui.AppViewModel
import com.spendly.app.ui.SessionState
import com.spendly.app.ui.ticket.TicketViewModel
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val appViewModel: AppViewModel by activityViewModels()
    private val ticketViewModel: TicketViewModel by viewModels()

    // Lanceur pour ouvrir la galerie du téléphone et récupérer l'image
    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { imageUri ->
            // Envoi de l'image au backend via le ViewModel
            ticketViewModel.uploadTicket(requireContext(), imageUri)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 1. Bouton de déconnexion existant
        binding.logoutButton.setOnClickListener { appViewModel.logout() }

        // 2. Bouton pour lancer le scan de ticket (nécessite un bouton id: btnScanTicket dans le XML)
        binding.btnScanTicket.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        // 3. Observation de la session utilisateur (existant)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                appViewModel.session.collect { state ->
                    if (state is SessionState.LoggedIn) {
                        binding.welcomeText.text =
                            getString(R.string.welcome, state.session.name)
                    }
                }
            }
        }

        // 4. Observer le résultat de l'upload et de l'OCR
        ticketViewModel.ticketResult.observe(viewLifecycleOwner) { ticket ->
            ticket?.let {
                binding.tvResult.text = """
                    Ticket scanné avec succès !
                    Fichier : ${it.originalFilename}
                    Statut : ${it.extractionStatus}
                    
                    Texte extrait :
                    ${it.extractedText ?: "Aucun texte"}
                """.trimIndent()
            }
        }

        // 5. Observer les erreurs éventuelles
        ticketViewModel.errorMessage.observe(viewLifecycleOwner) { error ->
            error?.let {
                Toast.makeText(requireContext(), it, Toast.LENGTH_LONG).show()
            }
        }

        // 6. Gérer l'état de chargement
        ticketViewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.btnScanTicket.isEnabled = !isLoading
            if (isLoading) {
                binding.tvResult.text = "Envoi et analyse du ticket en cours..."
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}