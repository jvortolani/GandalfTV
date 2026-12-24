package com.centraltv.launcher

import android.content.Context
import java.net.URLEncoder

// Preferências do servidor de sinal local:
// - "Servidor ligado": este aparelho retransmite o sinal e o próprio
//   player também passa pelo relay, então quem assistir o mesmo canal
//   divide a mesma conexão com o provedor.
// - "Assistir via servidor": aponta para o IP de outro aparelho que
//   está retransmitindo (ex.: a TV Box).
object RelayConfig {
    private const val PREFS = "relay"
    private const val KEY_SERVIDOR = "servidor_on"
    private const val KEY_IP = "relay_ip"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun servidorOn(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SERVIDOR, false)

    fun setServidorOn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_SERVIDOR, on).apply()
    }

    fun ip(context: Context): String =
        prefs(context).getString(KEY_IP, "").orEmpty()

    fun setIp(context: Context, ip: String) {
        prefs(context).edit().putString(KEY_IP, ip.trim()).apply()
    }

    // URL que o player deve usar para o canal. Só .ts passa pelo
    // relay — .m3u8 tem URLs relativas de segmento que o proxy
    // não sabe reescrever.
    fun urlParaTocar(context: Context, url: String): String {
        val host = when {
            ip(context).isNotEmpty() -> ip(context)
            servidorOn(context) -> "127.0.0.1"
            else -> return url
        }
        if (!url.endsWith(".ts", ignoreCase = true)) return url
        return "http://$host:${RelayServer.PORTA}/c?u=" +
            URLEncoder.encode(url, "UTF-8")
    }
}
