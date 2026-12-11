package com.cuytv.app

data class User(
    val id: String,
    val email: String?,
    val name: String?,
    val identityType: String, // "anonymous", "telegram", "email"
    val telegramId: String?,
    val telegramUsername: String?,
    val avatarUrl: String?,
    val createdAt: Long,
    val lastSeenAt: Long,
    val isActive: Boolean
)

data class UserSession(
    val token: String,
    val userId: String,
    val expiresAt: Long,
    val refreshToken: String?,
    val refreshExpiresAt: Long?
)

data class TelegramLink(
    val code: String,
    val telegramId: String,
    val telegramUsername: String?,
    val createdAt: Long,
    val expiresAt: Long,
    val used: Boolean
)
