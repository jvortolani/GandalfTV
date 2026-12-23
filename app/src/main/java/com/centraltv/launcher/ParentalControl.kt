package com.centraltv.launcher

import android.content.Context
import java.security.MessageDigest

object ParentalControl {

    private const val PREFS = "parental_control"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val DEFAULT_PIN = "0000"

    fun pinCorreto(ctx: Context, pin: String): Boolean {
        val salvo = prefs(ctx).getString(KEY_PIN_HASH, null) ?: hash(DEFAULT_PIN)
        return salvo == hash(pin)
    }

    fun pinValido(pin: String): Boolean =
        pin.length == 4 && pin.all { it.isDigit() }

    fun alterarPin(ctx: Context, novoPin: String) {
        prefs(ctx).edit().putString(KEY_PIN_HASH, hash(novoPin)).apply()
    }

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun hash(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest("centraltv-parental:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
