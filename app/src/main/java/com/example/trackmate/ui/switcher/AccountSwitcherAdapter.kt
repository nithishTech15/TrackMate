package com.example.trackmate.ui.switcher

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.trackmate.data.model.UserAccount
import com.example.trackmate.databinding.ItemSwitcherAccountBinding
import com.example.trackmate.util.AvatarViewHelper

class AccountSwitcherAdapter(
    private val onAccountClick: (UserAccount) -> Unit,
    private val onSignOutClick: ((UserAccount) -> Unit)? = null
) : ListAdapter<UserAccount, AccountSwitcherAdapter.AccountViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AccountViewHolder {
        val binding = ItemSwitcherAccountBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return AccountViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AccountViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class AccountViewHolder(
        private val binding: ItemSwitcherAccountBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(account: UserAccount) {
            AvatarViewHelper.bindAvatar(binding.tvAvatar, account)
            binding.tvName.text = account.fullName
            binding.tvEmail.text = account.email

            binding.root.setOnClickListener { onAccountClick(account) }

            if (onSignOutClick != null) {
                binding.btnRemoveAccount.isVisible = true
                binding.btnRemoveAccount.setOnClickListener { onSignOutClick.invoke(account) }
            } else {
                binding.btnRemoveAccount.isVisible = false
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<UserAccount>() {
        override fun areItemsTheSame(oldItem: UserAccount, newItem: UserAccount): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: UserAccount, newItem: UserAccount): Boolean =
            oldItem == newItem
    }
}

