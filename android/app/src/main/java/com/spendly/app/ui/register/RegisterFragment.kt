package com.spendly.app.ui.register

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.spendly.app.R
import com.spendly.app.databinding.FragmentRegisterBinding
import kotlinx.coroutines.launch

class RegisterFragment : Fragment() {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!

    private val viewModel: RegisterViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.nameInput.doAfterTextChanged {
            viewModel.onNameChange(it?.toString().orEmpty())
        }
        binding.emailInput.doAfterTextChanged {
            viewModel.onEmailChange(it?.toString().orEmpty())
        }
        binding.passwordInput.doAfterTextChanged {
            viewModel.onPasswordChange(it?.toString().orEmpty())
        }
        binding.registerButton.setOnClickListener { viewModel.register() }
        binding.loginLink.setOnClickListener { findNavController().popBackStack() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state -> render(state) }
            }
        }
    }

    private fun render(state: RegisterUiState) {
        binding.errorText.text = state.errorMessage?.asString(requireContext()).orEmpty()
        binding.errorText.visibility =
            if (state.errorMessage == null) View.GONE else View.VISIBLE

        binding.successText.visibility =
            if (state.isRegistered) View.VISIBLE else View.GONE

        val canSubmit = !state.isLoading &&
                state.name.isNotBlank() &&
                state.email.isNotBlank() &&
                state.password.isNotBlank()
        binding.registerButton.isEnabled = canSubmit
        binding.registerButton.text = getString(
            if (state.isLoading) R.string.registering else R.string.register_button
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}