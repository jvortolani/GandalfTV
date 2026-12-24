package com.centraltv.launcher

import android.content.Context
import androidx.media3.ui.AspectRatioFrameLayout

object PlayerPrefs {

    private const val PREFS = "player_prefs"

    private const val KEY_AUDIO = "audio_pref"
    private const val KEY_LEGENDA = "legenda_pref"
    private const val KEY_VELOCIDADE = "velocidade_pref"
    private const val KEY_PROPORCAO = "proporcao_pref"
    private const val KEY_PERGUNTAR = "perguntar_trilhas"
    private const val KEY_LEG_TAMANHO = "legenda_tamanho"
    private const val KEY_LEG_COR = "legenda_cor"
    private const val KEY_LEG_FUNDO = "legenda_fundo"
    private const val KEY_LEG_POSICAO = "legenda_posicao"

    const val AUTO = "auto"
    const val POR = "por"
    const val ENG = "eng"
    const val SPA = "spa"
    const val OFF = "off"

    const val TAM_PEQUENA = 0
    const val TAM_MEDIA = 1
    const val TAM_GRANDE = 2

    const val COR_BRANCA = 0
    const val COR_AMARELA = 1

    const val FUNDO_TRANSPARENTE = 0
    const val FUNDO_FAIXA = 1

    const val POS_BAIXO = 0
    const val POS_MEDIO = 1
    const val POS_ALTO = 2

    val IDIOMAS_AUDIO = listOf(AUTO, POR, ENG, SPA)
    val IDIOMAS_LEGENDA = listOf(AUTO, POR, ENG, SPA, OFF)
    val VELOCIDADES = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
    val PROPORCOES = listOf(
        AspectRatioFrameLayout.RESIZE_MODE_FIT,
        AspectRatioFrameLayout.RESIZE_MODE_FILL,
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    )

    fun audio(ctx: Context): String = get(ctx, KEY_AUDIO, AUTO)
    fun setAudio(ctx: Context, v: String) = set(ctx, KEY_AUDIO, v)

    fun legenda(ctx: Context): String = get(ctx, KEY_LEGENDA, AUTO)
    fun setLegenda(ctx: Context, v: String) = set(ctx, KEY_LEGENDA, v)

    fun velocidade(ctx: Context): Float =
        prefs(ctx).getFloat(KEY_VELOCIDADE, 1f)

    fun setVelocidade(ctx: Context, v: Float) =
        prefs(ctx).edit().putFloat(KEY_VELOCIDADE, v).apply()

    fun proporcao(ctx: Context): Int =
        prefs(ctx).getInt(KEY_PROPORCAO, AspectRatioFrameLayout.RESIZE_MODE_FIT)

    fun setProporcao(ctx: Context, v: Int) =
        prefs(ctx).edit().putInt(KEY_PROPORCAO, v).apply()

    fun perguntarTrilhas(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_PERGUNTAR, true)

    fun setPerguntarTrilhas(ctx: Context, v: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_PERGUNTAR, v).apply()

    fun legendaTamanho(ctx: Context): Int =
        prefs(ctx).getInt(KEY_LEG_TAMANHO, TAM_MEDIA)

    fun setLegendaTamanho(ctx: Context, v: Int) =
        prefs(ctx).edit().putInt(KEY_LEG_TAMANHO, v).apply()

    fun legendaCor(ctx: Context): Int =
        prefs(ctx).getInt(KEY_LEG_COR, COR_BRANCA)

    fun setLegendaCor(ctx: Context, v: Int) =
        prefs(ctx).edit().putInt(KEY_LEG_COR, v).apply()

    fun legendaFundo(ctx: Context): Int =
        prefs(ctx).getInt(KEY_LEG_FUNDO, FUNDO_TRANSPARENTE)

    fun setLegendaFundo(ctx: Context, v: Int) =
        prefs(ctx).edit().putInt(KEY_LEG_FUNDO, v).apply()

    fun legendaPosicao(ctx: Context): Int =
        prefs(ctx).getInt(KEY_LEG_POSICAO, POS_BAIXO)

    fun setLegendaPosicao(ctx: Context, v: Int) =
        prefs(ctx).edit().putInt(KEY_LEG_POSICAO, v).apply()

    fun descricaoIdioma(ctx: Context, valor: String): String =
        when (valor) {
            AUTO -> ctx.getString(R.string.pref_automatico)
            POR -> ctx.getString(R.string.pref_portugues)
            ENG -> ctx.getString(R.string.pref_ingles)
            SPA -> ctx.getString(R.string.pref_espanhol)
            OFF -> ctx.getString(R.string.player_desativadas)
            else -> ctx.getString(R.string.pref_automatico)
        }

    private fun get(ctx: Context, key: String, padrao: String): String =
        prefs(ctx).getString(key, padrao) ?: padrao

    private fun set(ctx: Context, key: String, v: String) =
        prefs(ctx).edit().putString(key, v).apply()

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
