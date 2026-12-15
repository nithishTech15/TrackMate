package com.example.trackmate.ui.switcher

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.trackmate.data.local.SessionManager
import com.example.trackmate.data.model.UserAccount
import com.example.trackmate.data.repository.AuthRepository
import com.example.trackmate.databinding.BottomSheetAccountSwitcherBinding
import com.example.trackmate.util.AvatarViewHelper
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.launch

class AccountSwitcherBottomSheet : BottomSheetDialogFragment() {

    interface Listener {
        fun onAccountSwitched(user: UserAccount)
        fun onAddAnotherAccountRequested()
        fun onSignedOutToEmpty()
    }

    private var _binding: BottomSheetAccountSwitcherBinding? = null
    private val binding get() = _binding!!

    private lateinit var authRepository: AuthRepository
    private lateinit var adapter: AccountSwitcherAdapter

    private val listener: Listener?
        get() = activity as? Listener

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetAccountSwitcherBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        authRepository = AuthRepository(SessionManager(requireContext()))

        adapter = AccountSwitcherAdapter(
            onAccountClick = { target ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val switched = authRepository.switchUser(target.id)
                    if (switched != null) {
                        listener?.onAccountSwitched(switched)
                        dismiss()
                    }
                }
            },
            onSignOutClick = { target ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val nextActive = authRepository.signOutAccount(target.id)
                    if (nextActive == null) {
                        dismiss()
                        listener?.onSignedOutToEmpty()
                    } else {
                        bindActiveUser(nextActive)
                    }
                }
            }
        )

        binding.rvOtherAccounts.layoutManager = LinearLayoutManager(requireContext())
        binding.rvOtherAccounts.adapter = adapter

        binding.rowAddAnotherAccount.setOnClickListener {
            dismiss()
            listener?.onAddAnotherAccountRequested()
        }

        val activeUser = authRepository.getActiveUser()
        if (activeUser == null) {
            dismiss()
            listener?.onSignedOutToEmpty()
            return
        }
        bindActiveUser(activeUser)

        binding.btnSignOutActive.setOnClickListener {
            val current = authRepository.getActiveUser() ?: return@setOnClickListener
            viewLifecycleOwner.lifecycleScope.launch {
                val nextActive = authRepository.signOutAccount(current.id)
                dismiss()
                if (nextActive == null) {
                    listener?.onSignedOutToEmpty()
                } else {
                    listener?.onAccountSwitched(nextActive)
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            authRepository.observeSignedInAccounts().collect { accounts ->
                val currentActive = authRepository.getActiveUser()
                if (currentActive != null) {
                    bindActiveUser(currentActive)
                    val others = accounts.filter { it.id != currentActive.id }
                    binding.tvOtherAccountsHeader.isVisible = others.isNotEmpty()
                    binding.rvOtherAccounts.isVisible = others.isNotEmpty()
                    binding.dividerAccounts.isVisible = others.isNotEmpty()
                    adapter.submitList(others)
                }
            }
        }
    }

    private fun bindActiveUser(user: UserAccount) {
        AvatarViewHelper.bindAvatar(binding.tvActiveAvatar, user)
        binding.tvActiveName.text = user.fullName
        binding.tvActiveEmail.text = user.email
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "AccountSwitcherBottomSheet"

        fun newInstance(): AccountSwitcherBottomSheet = AccountSwitcherBottomSheet()
    }
}
