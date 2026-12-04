package com.spendly.app.ui.register

import com.spendly.app.ui.AppViewModelFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.spendly.app.R
import com.spendly.app.databinding.FragmentRegisterBinding
import kotlinx.coroutines.launch

class RegisterFragment : Fragment() {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!

    private val viewModel: RegisterViewModel by viewModels { AppViewModelFactory }
    private var redirectedToLogin = false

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
        binding.confirmPasswordInput.doAfterTextChanged {
            viewModel.onConfirmPasswordChange(it?.toString().orEmpty())
        }
        binding.registerButton.setOnClickListener { viewModel.register() }
        binding.loginLink.setOnClickListener { findNavController().popBackStack() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    render(state)
                    if (state.isRegistered && !redirectedToLogin) {
                        redirectedToLogin = true
                        Toast.makeText(
                            requireContext(),
                            R.string.account_created,
                            Toast.LENGTH_LONG
                        ).show()
                        goToLogin()
                    }
                }
            }
        }
    }

    /** Registration is over: send the user back to the login screen to sign in. */
    private fun goToLogin() {
        val navController = findNavController()
        if (navController.previousBackStackEntry?.destination?.id == R.id.loginFragment) {
            navController.popBackStack()
        } else {
            navController.navigate(
                R.id.loginFragment,
                null,
                navOptions { popUpTo(R.id.registerFragment) { inclusive = true } }
            )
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
                state.password.isNotBlank() &&
                state.confirmPassword.isNotBlank()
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
