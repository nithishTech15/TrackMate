package com.example.trackmate.util

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.TextView
import com.example.trackmate.data.model.UserAccount

object AvatarViewHelper {
    fun bindAvatar(textView: TextView, user: UserAccount) {
        textView.text = SecurityUtils.getInitials(user.fullName, user.email)
        val colorInt = runCatching { Color.parseColor(user.avatarColorHex) }
            .getOrDefault(Color.parseColor("#1A73E8"))
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(colorInt)
        }
        textView.background = bg
    }
}

