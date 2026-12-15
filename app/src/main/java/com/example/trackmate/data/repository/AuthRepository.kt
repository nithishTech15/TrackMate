package com.example.trackmate.data.repository

import com.example.trackmate.data.local.RealmDatabase
import com.example.trackmate.data.local.SessionManager
import com.example.trackmate.data.model.UserAccount
import com.example.trackmate.data.model.UserEntity
import com.example.trackmate.data.model.toDomain
import com.example.trackmate.util.SecurityUtils
import io.realm.kotlin.Realm
import io.realm.kotlin.ext.query
import io.realm.kotlin.query.Sort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

sealed class AuthResult {
    data class Success(val user: UserAccount) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

class AuthRepository(
    private val sessionManager: SessionManager,
    private val realm: Realm = RealmDatabase.getInstance()
) {

    suspend fun signUp(fullName: String, email: String, password: String): AuthResult {
        val cleanName = fullName.trim()
        val cleanEmail = email.trim().lowercase()

        if (cleanName.isBlank()) return AuthResult.Error("Please enter your full name")
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            return AuthResult.Error("Please enter a valid email address")
        }
        if (password.length < 6) {
            return AuthResult.Error("Password must be at least 6 characters")
        }

        val existing = realm.query<UserEntity>("email == $0", cleanEmail).first().find()
        if (existing != null) {
            return AuthResult.Error("An account with this email already exists. Please log in.")
        }

        val now = System.currentTimeMillis()
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword(password, salt)
        val userId = UUID.randomUUID().toString()
        val colorHex = SecurityUtils.pickAvatarColor(cleanEmail)

        val createdAccount = realm.write {
            val entity = copyToRealm(
                UserEntity().apply {
                    id = userId
                    this.fullName = cleanName
                    this.email = cleanEmail
                    this.passwordHash = hash
                    this.passwordSalt = salt
                    this.avatarColorHex = colorHex
                    this.isSignedInOnDevice = true
                    this.createdAt = now
                    this.lastActiveAt = now
                }
            )
            entity.toDomain()
        }

        sessionManager.setActiveUserId(createdAccount.id)
        return AuthResult.Success(createdAccount)
    }

    suspend fun login(email: String, password: String): AuthResult {
        val cleanEmail = email.trim().lowercase()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            return AuthResult.Error("Please enter a valid email address")
        }
        if (password.isBlank()) {
            return AuthResult.Error("Please enter your password")
        }

        val user = realm.query<UserEntity>("email == $0", cleanEmail).first().find()
            ?: return AuthResult.Error("No account found for $cleanEmail")

        if (!SecurityUtils.verifyPassword(password, user.passwordSalt, user.passwordHash)) {
            return AuthResult.Error("Incorrect password")
        }

        val now = System.currentTimeMillis()
        val updated = realm.write {
            val managed = findLatest(user) ?: return@write null
            managed.isSignedInOnDevice = true
            managed.lastActiveAt = now
            managed.toDomain()
        } ?: return AuthResult.Error("Unable to load user profile")

        sessionManager.setActiveUserId(updated.id)
        return AuthResult.Success(updated)
    }

    suspend fun switchUser(userId: String): UserAccount? {
        val target = realm.query<UserEntity>("id == $0", userId).first().find() ?: return null
        val now = System.currentTimeMillis()
        val updated = realm.write {
            val managed = findLatest(target) ?: return@write null
            managed.isSignedInOnDevice = true
            managed.lastActiveAt = now
            managed.toDomain()
        }
        if (updated != null) {
            sessionManager.setActiveUserId(updated.id)
        }
        return updated
    }

    suspend fun signOutAccount(userId: String): UserAccount? {
        realm.write {
            val target = query<UserEntity>("id == $0", userId).first().find()
            if (target != null) {
                target.isSignedInOnDevice = false
            }
        }

        val currentActiveId = sessionManager.getActiveUserId()
        if (currentActiveId == userId) {
            val nextAccount = realm.query<UserEntity>("isSignedInOnDevice == true")
                .sort("lastActiveAt", Sort.DESCENDING)
                .first()
                .find()
                ?.toDomain()
            sessionManager.setActiveUserId(nextAccount?.id)
            return nextAccount
        }

        return getActiveUser()
    }

    fun getActiveUser(): UserAccount? {
        val activeId = sessionManager.getActiveUserId()
        if (!activeId.isNullOrBlank()) {
            val user = realm.query<UserEntity>("id == $0 AND isSignedInOnDevice == true", activeId)
                .first()
                .find()
            if (user != null) return user.toDomain()
        }

        val fallback = realm.query<UserEntity>("isSignedInOnDevice == true")
            .sort("lastActiveAt", Sort.DESCENDING)
            .first()
            .find()
            ?.toDomain()
        sessionManager.setActiveUserId(fallback?.id)
        return fallback
    }

    fun observeSignedInAccounts(): Flow<List<UserAccount>> {
        return realm.query<UserEntity>("isSignedInOnDevice == true")
            .sort("lastActiveAt", Sort.DESCENDING)
            .asFlow()
            .map { results -> results.list.map { it.toDomain() } }
    }
}

