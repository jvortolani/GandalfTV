package com.centraltv.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Fonte(
    val id: String,
    val nome: String,
    val url: String,
    val ativa: Boolean
)

object FonteStore {

    private const val PREFS = "gandalf_tv"
    private const val KEY_FONTES = "fontes"
    private const val KEY_FONTES_VERSION = "fontes_version"
    private const val FONTES_VERSION = 6
    const val RAMYS_TODOS_ID = "ramys-todos-canais"
    const val CANAIS_A_ID = "ramys-canais-a"
    const val CANAIS_B_ID = "ramys-canais-b"
    const val DEFAULT_URL = "https://github.com/jvortolani/GandalfTV"
    private const val IPTV_ORG_BR =
        "https://iptv-org.github.io/iptv/countries/br.m3u"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun listar(ctx: Context): List<Fonte> {
        val json = prefs(ctx).getString(KEY_FONTES, null) ?: return defaultFontes(ctx)
        val fontes = mutableListOf<Fonte>()
        runCatching {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                fontes.add(
                    Fonte(
                        o.getString("id"),
                        o.getString("nome"),
                        o.getString("url"),
                        o.getBoolean("ativa")
                    )
                )
            }
        }
        if (fontes.isEmpty()) return defaultFontes(ctx)
        if (prefs(ctx).getInt(KEY_FONTES_VERSION, 0) < FONTES_VERSION) {
            return migrarFontes(ctx, fontes)
        }
        return fontes
    }

    // A lista mesclada usa todos os painéis; as fontes A/B expõem um
    // painel só cada — útil para dar uma conta diferente a cada
    // aparelho quando o provedor limita conexões simultâneas.
    private fun fontesRepositorio() = listOf(
        Fonte(RAMYS_TODOS_ID, "GandalfTV — Todos os canais", DEFAULT_URL, true),
        Fonte(CANAIS_A_ID, "GandalfTV — Canais (provedor 1)", DEFAULT_URL, false),
        Fonte(CANAIS_B_ID, "GandalfTV — Canais (provedor 2)", DEFAULT_URL, false)
    )

    private fun migrarFontes(ctx: Context, fontes: List<Fonte>): List<Fonte> {
        val idsPadrao = fontesRepositorio().map { it.id }.toSet() +
            setOf("padrao", "ramys-so-canais", "ramys-so-canais-alt")
        val personalizadas = fontes
            .filterNot { it.id in idsPadrao }
            .map {
                if (it.nome.equals("gandalf", ignoreCase = true)) {
                    it.copy(url = IPTV_ORG_BR, ativa = false)
                } else {
                    it.copy(ativa = false)
                }
            }
        val migradas = fontesRepositorio() + personalizadas
        salvar(ctx, migradas)
        return migradas
    }

    private fun defaultFontes(ctx: Context): List<Fonte> {
        val fontes = fontesRepositorio()
        salvar(ctx, fontes)
        return fontes
    }

    fun salvar(ctx: Context, fontes: List<Fonte>) {
        val arr = JSONArray()
        fontes.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("nome", it.nome)
                    .put("url", it.url)
                    .put("ativa", it.ativa)
            )
        }
        prefs(ctx).edit()
            .putString(KEY_FONTES, arr.toString())
            .putInt(KEY_FONTES_VERSION, FONTES_VERSION)
            .apply()
    }

    fun adicionar(ctx: Context, nome: String, url: String) {
        val fontes = listar(ctx).toMutableList()
        fontes.add(Fonte(System.currentTimeMillis().toString(), nome, url, false))
        salvar(ctx, fontes)
    }

    fun ativar(ctx: Context, id: String) {
        salvar(ctx, listar(ctx).map { it.copy(ativa = it.id == id) })
    }

    fun remover(ctx: Context, id: String) {
        val fontes = listar(ctx).filter { it.id != id }
        if (fontes.none { it.ativa } && fontes.isNotEmpty()) {
            salvar(ctx, fontes.mapIndexed { i, f -> f.copy(ativa = i == 0) })
        } else {
            salvar(ctx, fontes)
        }
    }

    fun fonteAtiva(ctx: Context): Fonte = listar(ctx).first { it.ativa }
}
