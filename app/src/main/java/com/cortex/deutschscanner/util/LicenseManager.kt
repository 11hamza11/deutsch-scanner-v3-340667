package com.cortex.deutschscanner.util

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import java.security.MessageDigest

object LicenseManager {
    const val TRIAL_MODE_ENABLED: Boolean = true
    const val TELEGRAM_HANDLE: String = "cortex_team"
    const val LICENSE_SALT: String = "CORTEX_DS_PRO_2026"

    @SuppressLint("HardwareIds")
    fun getDeviceId(context: Context): String {
        val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "CORTEX01"
        val hash = sha256("DS_DEV:$raw").take(8)
        return "DS-${hash.substring(0, 4)}-${hash.substring(4, 8)}"
    }

    fun expectedKeyFor(deviceId: String): String {
        val h = sha256("${deviceId.trim().uppercase()}:$LICENSE_SALT").take(12)
        return "CX-${h.substring(0, 4)}-${h.substring(4, 8)}-${h.substring(8, 12)}"
    }

    fun isProUnlocked(context: Context): Boolean {
        if (!TRIAL_MODE_ENABLED) return true
        val prefs = PrefsManager(context)
        val saved = prefs.activationCode.trim().uppercase()
        if (saved.isEmpty()) return false
        return saved == expectedKeyFor(getDeviceId(context))
    }

    fun tryActivate(context: Context, inputKey: String): Boolean {
        val clean = inputKey.trim().uppercase()
        if (clean == expectedKeyFor(getDeviceId(context))) {
            PrefsManager(context).activationCode = clean
            return true
        }
        return false
    }

    fun openTelegram(context: Context) {
        val handle = TELEGRAM_HANDLE.removePrefix("@").trim().ifEmpty { "cortex_team" }
        val devId = getDeviceId(context)
        val msg = Uri.encode("Hello, I want to activate Deutsch Scanner PRO. Device ID: $devId")
        val url = "https://t.me/$handle?text=$msg"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun sha256(input: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02X".format(it) }
    }
}
