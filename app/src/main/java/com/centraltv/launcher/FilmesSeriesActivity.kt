package com.centraltv.launcher

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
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
    private lateinit var midiaTabs: RecyclerView
    private lateinit var midiaGrid: RecyclerView
    private lateinit var episodesList: RecyclerView
    private lateinit var status: TextView
    private lateinit var episodePoster: ImageView
    private lateinit var episodeTitle: TextView
    private lateinit var episodeInfo: TextView
    private lateinit var episodeStatus: TextView
    private var todasMidias: List<Midia> = emptyList()
    private var midiasPorCategoria: Map<String, List<Midia>> = emptyMap()
    private var serieAtual: Midia? = null
    private var tocando = false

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
        midiaTabs = findViewById(R.id.midiaTabs)
        midiaGrid = findViewById(R.id.midiaGrid)
        episodesList = findViewById(R.id.episodesList)
        status = findViewById(R.id.midiaStatus)
        episodePoster = findViewById(R.id.episodePoster)
        episodeTitle = findViewById(R.id.episodeTitle)
        episodeInfo = findViewById(R.id.episodeInfo)
        episodeStatus = findViewById(R.id.episodeStatus)

        midiaTabs.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        midiaTabs.setHasFixedSize(true)
        midiaTabs.itemAnimator = null
        midiaGrid.layoutManager = GridLayoutManager(this, 6)
        midiaGrid.itemAnimator = null
        midiaGrid.setItemViewCacheSize(30)
        episodesList.layoutManager = GridLayoutManager(this, 6)
        episodesList.itemAnimator = null
        episodesList.setItemViewCacheSize(30)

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
                FilmesSeriesLoader.carregar(this) { atual, total, itens ->
                    runOnUiThread {
                        status.text = getString(
                            R.string.midia_carregando_fontes,
                            atual,
                            total,
                            itens
                        )
                    }
                }
            }
            runOnUiThread {
                result.onSuccess { midias ->
                    todasMidias = midias
                    montarCategorias()
                    status.text = getString(R.string.midia_total, midias.size)
                    midiaGrid.requestFocus()
                }.onFailure {
                    status.setText(R.string.midia_erro_lista)
                }
            }
        }
    }

    private fun montarCategorias() {
        midiasPorCategoria = todasMidias.groupBy { it.categoria }
        val ordenadas = midiasPorCategoria.keys.sortedWith(
            compareBy<String> {
                val pos = MidiaCategorias.ordem.indexOf(it)
                if (pos >= 0) pos else MidiaCategorias.ordem.size
            }.thenBy { it }
        )
        val abas = listOf("Todos", "Filmes", "Séries") + ordenadas
        midiaTabs.adapter = CategoriesAdapter(abas) { categoria ->
            filtrarCategoria(categoria)
            true
        }
        filtrarCategoria("Todos")
    }

    private fun filtrarCategoria(categoria: String) {
        val itens = when (categoria) {
            "Todos" -> todasMidias
            "Filmes" -> todasMidias.filter { it.tipo == TipoMidia.FILME }
            "Séries" -> todasMidias.filter { it.tipo == TipoMidia.SERIE }
            else -> midiasPorCategoria[categoria].orEmpty()
        }
        midiaGrid.adapter = MidiasAdapter(itens) { abrirMidia(it) }
        midiaGrid.scrollToPosition(0)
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

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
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
}
