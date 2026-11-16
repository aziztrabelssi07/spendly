package com.spendly.app

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import com.google.android.material.transition.MaterialFadeThrough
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
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout() or
                        WindowInsetsCompat.Type.ime()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val navHost = supportFragmentManager.findFragmentById(R.id.navHost) as NavHostFragment
        val navController = navHost.navController

        // Go to a screen and remove every older screen from the back stack
        fun goTo(destinationId: Int) {
            navController.navigate(
                destinationId,
                null,
                navOptions { popUpTo(navController.graph.id) { inclusive = true } }
            )
        }

        // ---- Bottom navigation (only on the main screens) ----
        val topLevel = setOf(R.id.homeFragment, R.id.ticketsFragment)

        binding.bottomNav.setOnItemSelectedListener { item ->
            if (navController.currentDestination?.id != item.itemId) {
                navController.navigate(item.itemId, null, navOptions {
                    launchSingleTop = true
                    popUpTo(R.id.homeFragment) { inclusive = false }
                })
            }
            true
        }
        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.bottomNav.isVisible = destination.id in topLevel
            binding.bottomNav.menu.findItem(destination.id)?.isChecked = true
        }

        // ---- Fade-through transition for every screen ----
        navHost.childFragmentManager.registerFragmentLifecycleCallbacks(
            object : FragmentManager.FragmentLifecycleCallbacks() {
                override fun onFragmentPreCreated(
                    fm: FragmentManager, f: Fragment, savedInstanceState: Bundle?
                ) {
                    f.enterTransition = MaterialFadeThrough()
                    f.exitTransition = MaterialFadeThrough()
                    f.reenterTransition = MaterialFadeThrough()
                    f.returnTransition = MaterialFadeThrough()
                }
            }, false
        )

        // ---- Routing from the stored session ----
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appViewModel.session.collect { state ->
                    val current = navController.currentDestination?.id
                    val inSetup = current == R.id.onboardingFragment ||
                            current == R.id.languageFragment
                    val inAuth = current == R.id.loginFragment ||
                            current == R.id.registerFragment

                    when (state) {
                        SessionState.Loading -> Unit

                        is SessionState.LoggedIn -> {
                            if (state.session.onboardingCompleted) {
                                // Only leave login/register/setup. Never pull the user
                                // out of Tickets or a ticket detail.
                                if (inAuth || inSetup) goTo(R.id.homeFragment)
                            } else {
                                // Setup not done: both setup pages are allowed
                                if (!inSetup) goTo(R.id.onboardingFragment)
                            }
                        }

                        SessionState.LoggedOut -> {
                            // Logged out: anywhere except login/register goes to login
                            if (!inAuth) goTo(R.id.loginFragment)
                        }
                    }
                }
            }
        }
    }
}