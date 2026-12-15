package com.example.trackmate.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.trackmate.MainActivity
import com.example.trackmate.R
import com.example.trackmate.data.local.SessionManager
import com.example.trackmate.data.repository.AuthRepository
import com.example.trackmate.data.repository.AuthResult
import com.example.trackmate.databinding.ActivityAuthBinding
import com.example.trackmate.ui.switcher.AccountSwitcherAdapter
import kotlinx.coroutines.launch

class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private lateinit var sessionManager: SessionManager
    private lateinit var authRepository: AuthRepository
    private var isSignupMode = false
    private var isAddAccountMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        sessionManager = SessionManager(this)
        authRepository = AuthRepository(sessionManager)
        isAddAccountMode = intent.getBooleanExtra(EXTRA_ADD_ACCOUNT_MODE, false)

        if (!isAddAccountMode && authRepository.getActiveUser() != null) {
            navigateToMain()
            return
        }

        setupUi()
        observeDeviceAccounts()
    }

    private fun setupUi() {
        binding.topBarAddAccount.isVisible = isAddAccountMode
        binding.btnBack.setOnClickListener { finish() }

        binding.toggleAuthMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            isSignupMode = checkedId == R.id.btnModeSignup
            updateAuthModeUi()
        }

        binding.btnSubmit.setOnClickListener {
            submitAuth()
        }

        updateAuthModeUi()
    }

    private fun updateAuthModeUi() {
        binding.tilFullName.isVisible = isSignupMode
        binding.tilConfirmPassword.isVisible = isSignupMode
        binding.btnSubmit.setText(if (isSignupMode) R.string.signup else R.string.login)
        binding.tvError.isVisible = false
    }

    private fun submitAuth() {
        val fullName = binding.etFullName.text?.toString().orEmpty()
        val email = binding.etEmail.text?.toString().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()
        val confirmPassword = binding.etConfirmPassword.text?.toString().orEmpty()

        if (isSignupMode && password != confirmPassword) {
            showError("Passwords do not match")
            return
        }

        binding.btnSubmit.isEnabled = false
        binding.tvError.isVisible = false

        lifecycleScope.launch {
            val result = if (isSignupMode) {
                authRepository.signUp(fullName, email, password)
            } else {
                authRepository.login(email, password)
            }

            binding.btnSubmit.isEnabled = true
            when (result) {
                is AuthResult.Success -> onAuthSuccess()
                is AuthResult.Error -> showError(result.message)
            }
        }
    }

    private fun observeDeviceAccounts() {
        if (isAddAccountMode) return
        val adapter = AccountSwitcherAdapter(
            onAccountClick = { account ->
                lifecycleScope.launch {
                    authRepository.switchUser(account.id)
                    onAuthSuccess()
                }
            },
            onSignOutClick = null
        )
        binding.rvQuickAccounts.layoutManager = LinearLayoutManager(this)
        binding.rvQuickAccounts.adapter = adapter

        lifecycleScope.launch {
            authRepository.observeSignedInAccounts().collect { accounts ->
                binding.cardQuickAccounts.isVisible = accounts.isNotEmpty()
                adapter.submitList(accounts)
            }
        }
    }

    private fun showError(message: String) {
        binding.tvError.text = message
        binding.tvError.visibility = View.VISIBLE
    }

    private fun onAuthSuccess() {
        if (isAddAccountMode) {
            setResult(RESULT_OK)
            finish()
        } else {
            navigateToMain()
        }
    }

    private fun navigateToMain() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }

    companion object {
        private const val EXTRA_ADD_ACCOUNT_MODE = "extra_add_account_mode"

        fun createIntent(context: Context, addAccountMode: Boolean = false): Intent {
            return Intent(context, AuthActivity::class.java).apply {
                putExtra(EXTRA_ADD_ACCOUNT_MODE, addAccountMode)
            }
        }
    }
}

