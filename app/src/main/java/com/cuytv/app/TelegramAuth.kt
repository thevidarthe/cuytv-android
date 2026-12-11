package com.cuytv.app

import android.content.Context
import android.content.SharedPreferences
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

class TelegramAuth(private val context: Context) {

    private companion object {
        const val PREFS_NAME = "cuytv_telegram"
        const val KEY_PENDING_CODES = "pending_codes"
        const val KEY_LINKED_TELEGRAM_ID = "linked_telegram_id"
        const val KEY_LINKED_USERNAME = "linked_telegram_username"
        const val CODE_LENGTH = 8
        const val CODE_TTL_MINUTES = 10
        private val random = SecureRandom()
    }

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Genera un código de verificación para vincular una cuenta de Telegram */
    fun generateVerificationCode(telegramId: String, telegramUsername: String?): String {
        val code = generateRandomCode()
        val now: Long = System.currentTimeMillis()
        val expiresAt: Long = now + TimeUnit.MINUTES.toMillis(CODE_TTL_MINUTES.toLong())

        val link = TelegramLink(
            code = code,
            telegramId = telegramId,
            telegramUsername = telegramUsername,
            createdAt = now,
            expiresAt = expiresAt,
            used = false
        )

        savePendingCode(link)
        return code
    }

    /** Verifica un código de vinculación de Telegram y devuelve el TelegramLink si es válido */
    fun verifyCode(code: String): TelegramLink? {
        val links = loadPendingCodes()
        val now: Long = System.currentTimeMillis()
        val validLink = links.find { it.code == code && !it.used && it.expiresAt > now }
        if (validLink != null) {
            markCodeUsed(code)
            return validLink
        }
        return null
    }

    /** Guarda el TelegramId vinculado en preferencias locales */
    fun saveLinkedTelegram(telegramId: String, username: String?) {
        prefs.edit()
            .putString(KEY_LINKED_TELEGRAM_ID, telegramId)
            .putString(KEY_LINKED_USERNAME, username)
            .apply()
    }

    /** Obtiene el TelegramId vinculado, si existe */
    fun getLinkedTelegramId(): String? = prefs.getString(KEY_LINKED_TELEGRAM_ID, null)

    fun getLinkedTelegramUsername(): String? = prefs.getString(KEY_LINKED_USERNAME, null)

    fun isTelegramLinked(): Boolean = getLinkedTelegramId() != null

    fun clearLinkedTelegram() {
        prefs.edit().remove(KEY_LINKED_TELEGRAM_ID).remove(KEY_LINKED_USERNAME).apply()
    }

    private fun generateRandomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..CODE_LENGTH).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    private fun savePendingCode(link: TelegramLink) {
        val links = loadPendingCodes() + link
        savePendingCodesList(links)
    }

    private fun loadPendingCodes(): List<TelegramLink> {
        val json: String = prefs.getString(KEY_PENDING_CODES, "[]") ?: "[]"
        return try {
            val array = org.json.JSONArray(json)
            val result = mutableListOf<TelegramLink>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val code = obj.getString("code")
                val telegramId = obj.getString("telegramId")
                val username: String? = if (obj.isNull("telegramUsername")) null else obj.getString("telegramUsername")
                val createdAt: Long = obj.getLong("createdAt")
                val expiresAt: Long = obj.getLong("expiresAt")
                val used: Boolean = obj.getBoolean("used")
                result.add(TelegramLink(code, telegramId, username, createdAt, expiresAt, used))
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun markCodeUsed(code: String) {
        val links = loadPendingCodes().map { link ->
            if (link.code == code) link.copy(used = true) else link
        }
        savePendingCodesList(links)
    }

    private fun savePendingCodesList(links: List<TelegramLink>) {
        val jsonArray = org.json.JSONArray()
        for (link in links) {
            val obj = org.json.JSONObject()
            obj.put("code", link.code)
            obj.put("telegramId", link.telegramId)
            obj.put("telegramUsername", link.telegramUsername.orEmpty())
            obj.put("createdAt", link.createdAt)
            obj.put("expiresAt", link.expiresAt)
            obj.put("used", link.used)
            jsonArray.put(obj)
        }
        prefs.edit().putString(KEY_PENDING_CODES, jsonArray.toString()).apply()
    }

    /** Limpia códigos expirados */
    fun cleanupExpiredCodes() {
        val now: Long = System.currentTimeMillis()
        val links = loadPendingCodes().filter { it.expiresAt > now && !it.used }
        savePendingCodesList(links)
    }
}
