package com.ajoshua.recipeexplorer

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.isVisible
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.ajoshua.recipeexplorer.core.ui.TabHost
import com.ajoshua.recipeexplorer.databinding.ActivityMainBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : AppCompatActivity(), TabHost {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
        val navController = navHost.navController
        // Nested graph per tab: each tab keeps its own back stack.
        binding.bottomNav.setupWithNavController(navController)
        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.bottomNav.isVisible = destination.id in TOP_LEVEL
        }
        showBookmarkBadge()
    }

    private fun showBookmarkBadge() {
        val badge = binding.bottomNav.getOrCreateBadge(R.id.bookmarks_graph).apply {
            backgroundColor = ContextCompat.getColor(this@MainActivity, R.color.grape_badge)
            badgeTextColor = ContextCompat.getColor(this@MainActivity, R.color.white)
            maxCharacterCount = 3
            setContentDescriptionQuantityStringsResource(R.plurals.bookmarks_badge)
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.bookmarkCount.collect { count ->
                    badge.number = count
                    badge.isVisible = count > 0
                }
            }
        }
    }

    override val snackbarAnchor get() = binding.bottomNav

    override fun openTab(graphId: Int) {
        binding.bottomNav.selectedItemId = graphId
    }

    override fun searchAllRecipes(query: String) {
        viewModel.requestSearch(query)
        openTab(R.id.recipes_graph)
    }

    private companion object {
        val TOP_LEVEL = setOf(R.id.recipesFragment, R.id.bookmarksFragment, R.id.completedFragment)
    }
}
