package com.centraltv.launcher

import android.os.Bundle
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import kotlin.concurrent.thread

class FilmesSeriesActivity : AppCompatActivity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var browser: View
    private lateinit var episodesPanel: View
    private lateinit var tipoTabs: RecyclerView
    private lateinit var midiaTabs: RecyclerView
    private lateinit var midiaGrid: RecyclerView
    private lateinit var episodesList: RecyclerView
    private lateinit var status: TextView
    private lateinit var episodePoster: ImageView
    private lateinit var episodeTitle: TextView
    private lateinit var episodeInfo: TextView
    private lateinit var episodeStatus: TextView
    private lateinit var btnBuscar: TextView
    private var todasMidias: List<Midia> = emptyList()
    private var midiasPorTipo: Map<String, List<Midia>> = emptyMap()
    private var midiasPorTipoCategoria: Map<String, Map<String, List<Midia>>> = emptyMap()
    private var serieAtual: Midia? = null
    private var tipoAdapter: CategoriesAdapter? = null
    private var categoriaAdapter: CategoriesAdapter? = null
    private var midiaAdapter: MidiasAdapter? = null
    private var tipoAtual = TIPO_TODOS
    private var categoriaAtual = CATEGORIA_TODAS
    private var tocando = false
    private var okLongoConsumido = false

    private data class Catalogo(
        val todas: List<Midia>,
        val porTipo: Map<String, List<Midia>>,
        val porTipoCategoria: Map<String, Map<String, List<Midia>>>
    )

    private data class Trilha(
        val grupo: TrackGroup,
        val indice: Int,
        val titulo: String
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_midia)

        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        playerView = findViewById(R.id.midiaPlayer)
        browser = findViewById(R.id.midiaBrowser)
        episodesPanel = findViewById(R.id.episodesPanel)
        tipoTabs = findViewById(R.id.tipoTabs)
        midiaTabs = findViewById(R.id.midiaTabs)
        midiaGrid = findViewById(R.id.midiaGrid)
        episodesList = findViewById(R.id.episodesList)
        status = findViewById(R.id.midiaStatus)
        episodePoster = findViewById(R.id.episodePoster)
        episodeTitle = findViewById(R.id.episodeTitle)
        episodeInfo = findViewById(R.id.episodeInfo)
        episodeStatus = findViewById(R.id.episodeStatus)
        btnBuscar = findViewById(R.id.btnBuscarMidia)

        tipoTabs.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        tipoTabs.setHasFixedSize(true)
        tipoTabs.itemAnimator = null
        midiaTabs.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        midiaTabs.setHasFixedSize(true)
        midiaTabs.itemAnimator = null
        midiaGrid.layoutManager = GridLayoutManager(this, 6).apply {
            initialPrefetchItemCount = 18
        }
        midiaGrid.setHasFixedSize(true)
        midiaGrid.itemAnimator = null
        midiaGrid.setItemViewCacheSize(30)
        midiaGrid.isNestedScrollingEnabled = false
        episodesList.layoutManager = GridLayoutManager(this, 6).apply {
            initialPrefetchItemCount = 18
        }
        episodesList.setHasFixedSize(true)
        episodesList.itemAnimator = null
        episodesList.setItemViewCacheSize(30)
        episodesList.isNestedScrollingEnabled = false

        btnBuscar.setOnClickListener { abrirBusca() }

        initPlayer()
        carregarMidias()
    }

    private fun initPlayer() {
        player = ExoPlayer.Builder(this).build().also {
            playerView.player = it
            it.playWhenReady = true
            it.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    Toast.makeText(
                        this@FilmesSeriesActivity,
                        R.string.midia_erro,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            })
        }
    }

    private fun carregarMidias() {
        status.visibility = View.VISIBLE
        status.setText(R.string.midia_carregando)
        thread {
            val result = runCatching {
                val midias = FilmesSeriesLoader.carregar(this) { atual, total, itens ->
                    runOnUiThread {
                        status.text = getString(
                            R.string.midia_carregando_fontes,
                            atual,
                            total,
                            itens
                        )
                    }
                }
                montarCatalogo(midias)
            }
            runOnUiThread {
                result.onSuccess { catalogo ->
                    aplicarCatalogo(catalogo)
                    midiaGrid.requestFocus()
                }.onFailure {
                    status.setText(R.string.midia_erro_lista)
                }
            }
        }
    }

    private fun montarCatalogo(midias: List<Midia>): Catalogo {
        midias.forEach { it.tituloNormalizado }
        val filmes = midias.filter { it.tipo == TipoMidia.FILME }
        val series = midias.filter { it.tipo == TipoMidia.SERIE }
        return Catalogo(
            todas = midias,
            porTipo = mapOf(
                TIPO_TODOS to midias,
                TIPO_FILMES to filmes,
                TIPO_SERIES to series
            ),
            porTipoCategoria = mapOf(
                TIPO_TODOS to midias.groupBy { it.categoria },
                TIPO_FILMES to filmes.groupBy { it.categoria },
                TIPO_SERIES to series.groupBy { it.categoria }
            )
        )
    }

    private fun aplicarCatalogo(catalogo: Catalogo) {
        todasMidias = catalogo.todas
        midiasPorTipo = catalogo.porTipo
        midiasPorTipoCategoria = catalogo.porTipoCategoria

        midiaAdapter = MidiasAdapter { abrirMidia(it) }
        midiaGrid.adapter = midiaAdapter
        tipoAdapter = CategoriesAdapter(TIPOS, selecionarAoFocar = false) { tipo ->
            selecionarTipo(tipo)
            true
        }
        tipoTabs.adapter = tipoAdapter
        categoriaAdapter = CategoriesAdapter(
            listOf(CATEGORIA_TODAS),
            selecionarAoFocar = false
        ) { categoria ->
            filtrarCategoria(categoria)
            true
        }
        midiaTabs.adapter = categoriaAdapter
        selecionarTipo(TIPO_TODOS)
    }

    private fun selecionarTipo(tipo: String) {
        tipoAtual = tipo
        categoriaAtual = CATEGORIA_TODAS
        val ordenadas = midiasPorTipoCategoria[tipo].orEmpty().keys.sortedWith(
            compareBy<String> {
                val pos = MidiaCategorias.ordem.indexOf(it)
                if (pos >= 0) pos else MidiaCategorias.ordem.size
            }.thenBy { it }
        )
        categoriaAdapter?.submitList(listOf(CATEGORIA_TODAS) + ordenadas)
        filtrarCategoria(CATEGORIA_TODAS)
    }

    private fun filtrarCategoria(categoria: String) {
        categoriaAtual = categoria
        val itens = if (categoria == CATEGORIA_TODAS) {
            midiasPorTipo[tipoAtual].orEmpty()
        } else {
            midiasPorTipoCategoria[tipoAtual].orEmpty()[categoria].orEmpty()
        }
        midiaAdapter?.submitList(itens)
        midiaGrid.scrollToPosition(0)
        status.text = getString(R.string.midia_total, itens.size)
    }

    private fun abrirBusca() {
        val input = EditText(this).apply {
            hint = getString(R.string.buscar_midia_hint)
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine()
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.buscar_midia_titulo)
            .setView(input)
            .setPositiveButton(R.string.buscar, null)
            .setNegativeButton(R.string.cancelar, null)
            .create()

        dialog.setOnShowListener {
            input.requestFocus()
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                dialog.dismiss()
                buscarMidias(input.text.toString().trim())
            }
        }
        dialog.show()
    }

    private fun buscarMidias(termo: String) {
        if (termo.isEmpty()) {
            filtrarCategoria(categoriaAtual)
            return
        }
        val chave = M3uParser.normalizar(termo)
        val resultados = todasMidias.filter { it.tituloNormalizado.contains(chave) }
        midiaAdapter?.submitList(resultados)
        midiaGrid.scrollToPosition(0)
        status.text = getString(R.string.busca_midia_resultado, resultados.size)
        midiaGrid.requestFocus()
    }

    private fun abrirMidia(midia: Midia) {
        if (midia.tipo == TipoMidia.FILME) {
            midia.url?.let { tocar(it) }
        } else {
            abrirEpisodios(midia)
        }
    }

    private fun abrirEpisodios(serie: Midia) {
        serieAtual = serie
        browser.visibility = View.INVISIBLE
        episodesPanel.visibility = View.VISIBLE
        episodeTitle.text = serie.titulo
        episodePoster.load(serie.capa) {
            placeholder(R.drawable.ic_movie)
            error(R.drawable.ic_movie)
            crossfade(false)
        }
        atualizarEpisodios(serie)

        if (serie.episodios.isEmpty() && serie.url != null) {
            episodeStatus.visibility = View.VISIBLE
            episodeStatus.setText(R.string.episodios_carregando)
            thread {
                val result = runCatching { FilmesSeriesLoader.resolverEpisodios(serie) }
                runOnUiThread {
                    if (serieAtual != serie) return@runOnUiThread
                    result.onSuccess {
                        serie.episodios = it
                        atualizarEpisodios(serie)
                    }.onFailure {
                        episodeStatus.setText(R.string.episodios_erro)
                    }
                }
            }
        }
    }

    private fun atualizarEpisodios(serie: Midia) {
        episodeInfo.text = getString(
            R.string.episodios_info,
            serie.categoria,
            serie.episodios.size
        )
        episodesList.adapter = EpisodiosAdapter(serie) { tocar(it.url) }
        episodesList.scrollToPosition(0)
        if (serie.episodios.isEmpty()) {
            episodeStatus.visibility = View.VISIBLE
            episodeStatus.setText(R.string.episodios_carregando)
        } else {
            episodeStatus.visibility = View.GONE
            episodesList.requestFocus()
        }
    }

    private fun fecharEpisodios() {
        episodesPanel.visibility = View.GONE
        browser.visibility = View.VISIBLE
        serieAtual = null
        midiaGrid.requestFocus()
    }

    private fun tocar(url: String) {
        player?.apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            play()
        }
        tocando = true
        playerView.visibility = View.VISIBLE
    }

    private fun parar() {
        player?.apply {
            stop()
            clearMediaItems()
        }
        tocando = false
        playerView.visibility = View.GONE
        if (episodesPanel.visibility == View.VISIBLE) {
            episodesList.requestFocus()
        } else {
            midiaGrid.requestFocus()
        }
    }

    private fun abrirOpcoesPlayer() {
        val itens = arrayOf(
            getString(R.string.player_audio),
            getString(R.string.player_legendas),
            getString(R.string.player_velocidade),
            getString(R.string.player_tela)
        )
        AlertDialog.Builder(this)
            .setTitle(R.string.player_opcoes)
            .setItems(itens) { _, pos ->
                when (pos) {
                    0 -> escolherAudio()
                    1 -> escolherLegenda()
                    2 -> escolherVelocidade()
                    3 -> escolherTela()
                }
            }
            .show()
    }

    private fun trilhas(tipo: Int): List<Trilha> {
        val playerAtual = player ?: return emptyList()
        return playerAtual.currentTracks.groups.flatMap { grupo ->
            if (grupo.type != tipo) {
                emptyList()
            } else {
                (0 until grupo.length).mapNotNull { indice ->
                    if (!grupo.isTrackSupported(indice)) {
                        null
                    } else {
                        Trilha(
                            grupo.mediaTrackGroup,
                            indice,
                            descricaoTrilha(
                                grupo.getTrackFormat(indice),
                                grupo.isTrackSelected(indice)
                            )
                        )
                    }
                }
            }
        }
    }

    private fun descricaoTrilha(formato: Format, selecionada: Boolean): String {
        val base = formato.label?.takeIf { it.isNotBlank() }
            ?: formato.language?.takeIf { it.isNotBlank() }
            ?: formato.id?.takeIf { it.isNotBlank() }
            ?: getString(R.string.player_trilha)
        val detalhes = mutableListOf<String>()
        formato.language?.takeIf { it.isNotBlank() && !base.contains(it, true) }
            ?.let { detalhes.add(it) }
        if (formato.channelCount > 0) detalhes.add("${formato.channelCount}ch")
        if (formato.bitrate > 0) detalhes.add("${formato.bitrate / 1000}kbps")
        val titulo = if (detalhes.isEmpty()) base else "$base • ${detalhes.joinToString(" • ")}"
        return if (selecionada) "$titulo • ${getString(R.string.player_atual)}" else titulo
    }

    private fun aplicarTrilha(tipo: Int, trilha: Trilha?) {
        val playerAtual = player ?: return
        val parametros = playerAtual.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(tipo, false)
        if (trilha == null) {
            parametros.clearOverridesOfType(tipo)
        } else {
            parametros.setOverrideForType(
                TrackSelectionOverride(trilha.grupo, listOf(trilha.indice))
            )
        }
        playerAtual.trackSelectionParameters = parametros.build()
    }

    private fun escolherAudio() {
        val trilhas = trilhas(C.TRACK_TYPE_AUDIO)
        if (trilhas.isEmpty()) {
            Toast.makeText(this, R.string.player_sem_audio, Toast.LENGTH_SHORT).show()
            return
        }
        val itens = (listOf(getString(R.string.player_padrao)) + trilhas.map { it.titulo })
            .toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.player_audio)
            .setItems(itens) { _, pos ->
                aplicarTrilha(C.TRACK_TYPE_AUDIO, if (pos == 0) null else trilhas[pos - 1])
            }
            .show()
    }

    private fun escolherLegenda() {
        val trilhas = trilhas(C.TRACK_TYPE_TEXT)
        if (trilhas.isEmpty()) {
            Toast.makeText(this, R.string.player_sem_legendas, Toast.LENGTH_SHORT).show()
            return
        }
        val itens = (listOf(getString(R.string.player_desativadas)) + trilhas.map { it.titulo })
            .toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.player_legendas)
            .setItems(itens) { _, pos ->
                val playerAtual = player ?: return@setItems
                val parametros = playerAtual.trackSelectionParameters.buildUpon()
                if (pos == 0) {
                    parametros.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                } else {
                    val trilha = trilhas[pos - 1]
                    parametros
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setOverrideForType(
                            TrackSelectionOverride(trilha.grupo, listOf(trilha.indice))
                        )
                }
                playerAtual.trackSelectionParameters = parametros.build()
            }
            .show()
    }

    private fun escolherVelocidade() {
        val velocidades = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
        val itens = velocidades.map { "${it}×" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.player_velocidade)
            .setItems(itens) { _, pos -> player?.setPlaybackSpeed(velocidades[pos]) }
            .show()
    }

    private fun escolherTela() {
        val modos = listOf(
            AspectRatioFrameLayout.RESIZE_MODE_FIT,
            AspectRatioFrameLayout.RESIZE_MODE_FILL,
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        )
        val itens = arrayOf(
            getString(R.string.player_ajustar),
            getString(R.string.player_preencher),
            getString(R.string.player_zoom)
        )
        AlertDialog.Builder(this)
            .setTitle(R.string.player_tela)
            .setItems(itens) { _, pos -> playerView.resizeMode = modos[pos] }
            .show()
    }

    private fun ehOk(event: KeyEvent): Boolean =
        event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            event.keyCode == KeyEvent.KEYCODE_ENTER

    private fun okPressionado(event: KeyEvent): Boolean =
        ehOk(event) && (event.isLongPress || event.repeatCount > 0)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP && ehOk(event)) {
            if (okLongoConsumido) {
                okLongoConsumido = false
                return true
            }
            if (playerView.visibility == View.VISIBLE) {
                player?.playWhenReady = player?.playWhenReady != true
                return true
            }
        }
        if (event.action == KeyEvent.ACTION_DOWN && okPressionado(event)) {
            okLongoConsumido = true
            if (playerView.visibility == View.VISIBLE) {
                abrirOpcoesPlayer()
            } else if (episodesPanel.visibility != View.VISIBLE) {
                btnBuscar.requestFocus()
            }
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && ehOk(event) &&
            playerView.visibility == View.VISIBLE
        ) {
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_BACK -> {
                    when {
                        tocando || playerView.visibility == View.VISIBLE -> parar()
                        episodesPanel.visibility == View.VISIBLE -> fecharEpisodios()
                        else -> finish()
                    }
                    return true
                }
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> {
                    if (playerView.visibility == View.VISIBLE) {
                        abrirOpcoesPlayer()
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (playerView.visibility == View.VISIBLE) {
                        player?.seekForward()
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (playerView.visibility == View.VISIBLE) {
                        player?.seekBack()
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    if (playerView.visibility == View.VISIBLE) {
                        player?.playWhenReady = player?.playWhenReady != true
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onStop() {
        super.onStop()
        player?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
        player = null
    }

    private companion object {
        const val TIPO_TODOS = "Todos"
        const val TIPO_FILMES = "Filmes"
        const val TIPO_SERIES = "Séries"
        const val CATEGORIA_TODAS = "Todas"
        val TIPOS = listOf(TIPO_TODOS, TIPO_FILMES, TIPO_SERIES)
    }
}
