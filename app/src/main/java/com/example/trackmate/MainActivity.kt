package com.example.trackmate

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.trackmate.data.model.UserAccount
import com.example.trackmate.databinding.ActivityMainBinding
import com.example.trackmate.ui.auth.AuthActivity
import com.example.trackmate.ui.history.LocationHistoryFragment
import com.example.trackmate.ui.main.MainUiEvent
import com.example.trackmate.ui.main.MainViewModel
import com.example.trackmate.ui.map.LocationMapFragment
import com.example.trackmate.ui.switcher.AccountSwitcherBottomSheet
import com.example.trackmate.util.AvatarViewHelper
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity(), AccountSwitcherBottomSheet.Listener {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()

    private lateinit var historyFragment: LocationHistoryFragment
    private lateinit var mapFragment: LocationMapFragment

    private val addAccountLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            viewModel.loadActiveUser()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()
        setupFragments(savedInstanceState)
        setupUi()
        observeViewModel()
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.topHeaderBar.updatePadding(top = systemBars.top + dpToPx(12))
            view.updatePadding(left = systemBars.left, right = systemBars.right)
            insets
        }
    }

    private fun setupFragments(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) {
            historyFragment = LocationHistoryFragment.newInstance()
            mapFragment = LocationMapFragment.newInstance()

            supportFragmentManager.beginTransaction()
                .add(R.id.fragmentContainer, mapFragment, TAG_MAP)
                .hide(mapFragment)
                .add(R.id.fragmentContainer, historyFragment, TAG_HISTORY)
                .commit()
        } else {
            historyFragment = supportFragmentManager.findFragmentByTag(TAG_HISTORY)
                as? LocationHistoryFragment ?: LocationHistoryFragment.newInstance()
            mapFragment = supportFragmentManager.findFragmentByTag(TAG_MAP)
                as? LocationMapFragment ?: LocationMapFragment.newInstance()
        }
    }

    private fun setupUi() {
        binding.tvUserAvatar.setOnClickListener {
            AccountSwitcherBottomSheet.newInstance()
                .show(supportFragmentManager, AccountSwitcherBottomSheet.TAG)
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_history -> {
                    showHistoryTab()
                    true
                }
                R.id.nav_map -> {
                    showMapTab()
                    true
                }
                else -> false
            }
        }
    }

    private fun showHistoryTab() {
        supportFragmentManager.beginTransaction()
            .hide(mapFragment)
            .show(historyFragment)
            .commit()
    }

    private fun showMapTab() {
        supportFragmentManager.beginTransaction()
            .hide(historyFragment)
            .show(mapFragment)
            .commit()
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.activeUser.collect { user ->
                        if (user != null) {
                            AvatarViewHelper.bindAvatar(binding.tvUserAvatar, user)
                            binding.tvActiveUserSubtitle.text = "${user.fullName} • ${user.email}"
                            viewModel.ensurePeriodicTrackingScheduledIfPermitted()
                        }
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is MainUiEvent.ShowMessage -> {
                                Toast.makeText(this@MainActivity, event.message, Toast.LENGTH_SHORT)
                                    .show()
                            }
                            is MainUiEvent.OpenLocationOnMap -> {
                                binding.bottomNav.selectedItemId = R.id.nav_map
                                showMapTab()
                                mapFragment.focusOnLocation(event.point)
                            }
                            MainUiEvent.NavigateToAuth -> {
                                navigateToAuthClean()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onAccountSwitched(user: UserAccount) {
        viewModel.onAccountSwitched(user)
    }

    override fun onAddAnotherAccountRequested() {
        addAccountLauncher.launch(AuthActivity.createIntent(this, addAccountMode = true))
    }

    override fun onSignedOutToEmpty() {
        navigateToAuthClean()
    }

    private fun navigateToAuthClean() {
        val intent = AuthActivity.createIntent(this, addAccountMode = false).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    companion object {
        private const val TAG_HISTORY = "tab_history"
        private const val TAG_MAP = "tab_map"
    }
}
