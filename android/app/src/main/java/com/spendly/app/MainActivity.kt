package com.spendly.app

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import com.spendly.app.databinding.ActivityMainBinding
import com.spendly.app.ui.AppViewModel
import com.spendly.app.ui.SessionState
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val appViewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val navHost = supportFragmentManager.findFragmentById(R.id.navHost) as NavHostFragment
        val navController = navHost.navController

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appViewModel.session.collect { state ->
                    val current = navController.currentDestination?.id
                    when (state) {
                        SessionState.Loading -> Unit

                        is SessionState.LoggedIn -> {
                            if (current != R.id.homeFragment) {
                                navController.navigate(
                                    R.id.homeFragment,
                                    null,
                                    navOptions { popUpTo(R.id.loginFragment) { inclusive = true } }
                                )
                            }
                        }

                        SessionState.LoggedOut -> {
                            if (current == R.id.homeFragment) {
                                navController.navigate(
                                    R.id.loginFragment,
                                    null,
                                    navOptions { popUpTo(R.id.homeFragment) { inclusive = true } }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}