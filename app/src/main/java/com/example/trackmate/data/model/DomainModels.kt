package com.example.trackmate.data.model

data class UserAccount(
    val id: String,
    val fullName: String,
    val email: String,
    val avatarColorHex: String,
    val isSignedInOnDevice: Boolean,
    val createdAt: Long,
    val lastActiveAt: Long
)

data class LocationPoint(
    val id: String,
    val userId: String,
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val address: String,
    val source: String,
    val timestamp: Long
)

fun UserEntity.toDomain(): UserAccount = UserAccount(
    id = id,
    fullName = fullName,
    email = email,
    avatarColorHex = avatarColorHex,
    isSignedInOnDevice = isSignedInOnDevice,
    createdAt = createdAt,
    lastActiveAt = lastActiveAt
)

fun LocationRecordEntity.toDomain(): LocationPoint = LocationPoint(
    id = id,
    userId = userId,
    latitude = latitude,
    longitude = longitude,
    accuracy = accuracy,
    address = address,
    source = source,
    timestamp = timestamp
)

