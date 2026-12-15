package com.example.trackmate.data.model

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.Index
import io.realm.kotlin.types.annotations.PrimaryKey

class UserEntity : RealmObject {
    @PrimaryKey
    var id: String = ""
    var fullName: String = ""

    @Index
    var email: String = ""
    var passwordHash: String = ""
    var passwordSalt: String = ""
    var avatarColorHex: String = "#1A73E8"
    var isSignedInOnDevice: Boolean = true
    var createdAt: Long = 0L
    var lastActiveAt: Long = 0L
}

