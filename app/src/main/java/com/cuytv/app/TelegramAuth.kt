package com.cuytv.app

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.net.URL
import java.net.HttpURLConnection
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

internal class TelegramAuth(private val context: Context) {
    private val prefs = context.getSharedPreferences("cuytv_link_v2", Context.MODE_PRIVATE)
    private val key by lazy {
        val der = context.assets.open("telegram-public.der").use { it.readBytes() }
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(der))
    }

    private fun signedClaims(value: String, kind: String): JSONObject {
        require(value.length in 10..4096)
        val parts = value.trim().split(".")
        require(parts.size == 2)
        val data = Base64.decode(parts[0], Base64.URL_SAFE or Base64.NO_WRAP)
        val signature = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP)
        require(Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(data)
            verify(signature)
        })
        return JSONObject(String(data, Charsets.UTF_8)).also {
            require(it.getString("kind") == kind && it.getString("aud") == "com.cuytv.app")
        }
    }

    fun challenge(): String {
        val now = System.currentTimeMillis()
        val previous = prefs.getString("challenge", null)
        if (previous != null && prefs.getLong("expires", 0) > now) return previous
        val bytes = ByteArray(24).also(SecureRandom()::nextBytes)
        val nonce = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        prefs.edit().putString("challenge", nonce).putLong("expires", now + 600_000).apply()
        return nonce
    }

    fun botUsername(): String {
        val connection = URL("https://raw.githubusercontent.com/thevidarthe/cuytv-android/main/telegram-bot/activation.txt").openConnection() as HttpURLConnection
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        connection.instanceFollowRedirects = false
        return try {
            require(connection.responseCode == 200)
            val config = connection.inputStream.bufferedReader().use { it.readLine() }
            signedClaims(config, "bot").getString("username").also { require(it.matches(Regex("[A-Za-z0-9_]{5,32}"))) }
        } finally { connection.disconnect() }
    }

    fun verify(value: String): Pair<String, String?> {
        val claims = signedClaims(value, "link")
        val now = System.currentTimeMillis()
        require(prefs.getLong("expires", 0) > now && prefs.getString("challenge", null) == claims.getString("nonce"))
        require(claims.getLong("expires") in (now + 1)..(now + 605_000))
        val id = claims.getString("id").also { require(it.matches(Regex("[1-9][0-9]{0,18}"))) }
        val username = claims.optString("username").takeIf { it.matches(Regex("[A-Za-z0-9_]{1,32}")) }
        clear()
        return id to username
    }

    fun clear() { prefs.edit().clear().apply() }
}

