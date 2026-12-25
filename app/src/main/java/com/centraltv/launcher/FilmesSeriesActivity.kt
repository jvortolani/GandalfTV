package com.centraltv.launcher

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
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
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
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
    private lateinit var detailsPanel: View
    private lateinit var detailsBackdrop: ImageView
    private lateinit var detailsPoster: ImageView
    private lateinit var detailsTitle: TextView
    private lateinit var detailsMeta: TextView
    private lateinit var detailsSinopse: TextView
    private lateinit var detailsDiretor: TextView
    private lateinit var detailsElenco: TextView
    private lateinit var btnDetAssistir: TextView
    private lateinit var btnDetAudio: TextView
    private lateinit var btnDetLegenda: TextView
    private lateinit var btnDetVoltar: TextView
    private var todasMidias: List<Midia> = emptyList()
    private var midiasPorTipo: Map<String, List<Midia>> = emptyMap()
    private var midiasPorTipoCategoria: Map<String, Map<String, List<Midia>>> = emptyMap()
    private var serieAtual: Midia? = null
    private var midiaDetalhes: Midia? = null
    private var tipoAdapter: CategoriesAdapter? = null
    private var categoriaAdapter: CategoriesAdapter? = null
    private var midiaAdapter: MidiasAdapter? = null
    private var tipoAtual = TIPO_TODOS
    private var categoriaAtual = CATEGORIA_TODAS
    private var tocando = false
    private var preparando = false
    private var retornarDetalhes = false
    private var voltarEpisodioParaDetalhes = false
    private var okLongoConsumido = false
    private var tentativasMidia = 0
    private var dialogoTrilhas: AlertDialog? = null

    private data class Catalogo(
        val todas: List<Midia>,
        val porTipo: Map<String, List<Midia>>,
        val porTipoCategoria: Map<String, Map<String, List<Midia>>>
    )

    private data class Trilha(
        val grupo: TrackGroup,
        val indice: Int,
        val titulo: String,
        val selecionada: Boolean
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_midia)

        // Sem toque no controle durante o filme, a TV abriria a
        // proteção de tela; a flag a mantém acordada nesta Activity.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
        detailsPanel = findViewById(R.id.detailsPanel)
        detailsBackdrop = findViewById(R.id.detailsBackdrop)
        detailsPoster = findViewById(R.id.detailsPoster)
        detailsTitle = findViewById(R.id.detailsTitle)
        detailsMeta = findViewById(R.id.detailsMeta)
        detailsSinopse = findViewById(R.id.detailsSinopse)
        detailsDiretor = findViewById(R.id.detailsDiretor)
        detailsElenco = findViewById(R.id.detailsElenco)
        btnDetAssistir = findViewById(R.id.btnDetAssistir)
        btnDetAudio = findViewById(R.id.btnDetAudio)
        btnDetLegenda = findViewById(R.id.btnDetLegenda)
        btnDetVoltar = findViewById(R.id.btnDetVoltar)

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
        btnDetAssistir.setOnClickListener { confirmarAssistir() }
        btnDetAudio.setOnClickListener { escolherPrefAudio() }
        btnDetLegenda.setOnClickListener { escolherPrefLegenda() }
        btnDetVoltar.setOnClickListener { fecharDetalhes() }

        initPlayer()
        aplicarPreferencias()
        carregarMidias()
    }

    private fun initPlayer() {
        player = PlayerSetup.criar(this).also {
            playerView.player = it
            it.addListener(object : Player.Listener {
                override fun onTracksChanged(tracks: Tracks) {
                    if (preparando && !tracks.isEmpty) {
                        preparando = false
                        confirmarTrilhas()
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) tentativasMidia = 0
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (tentativasMidia < 2) {
                        tentativasMidia++
                        playerView.postDelayed(
                            { player?.prepare() },
                            1500L * tentativasMidia
                        )
                    } else {
                        tentativasMidia = 0
                        Toast.makeText(
                            this@FilmesSeriesActivity,
                            R.string.midia_erro,
                            Toast.LENGTH_SHORT
                        ).show()
                        if (preparando) cancelarPreparacao() else if (tocando) parar()
                    }
                }
            })
        }
    }

    private fun aplicarPreferencias() {
        val audio = PlayerPrefs.audio(this)
        val legenda = PlayerPrefs.legenda(this)
        player?.let { playerAtual ->
            playerAtual.trackSelectionParameters = playerAtual.trackSelectionParameters
                .buildUpon()
                .setPreferredAudioLanguage(
                    if (audio == PlayerPrefs.AUTO) null else audio
                )
                .apply {
                    when (legenda) {
                        PlayerPrefs.OFF -> setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        PlayerPrefs.AUTO -> {
                            setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            setPreferredTextLanguage(null)
                        }
                        else -> {
                            setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            setPreferredTextLanguage(legenda)
                        }
                    }
                }
                .build()
        }
        player?.setPlaybackSpeed(PlayerPrefs.velocidade(this))
        playerView.resizeMode = PlayerPrefs.proporcao(this)
        aplicarEstiloLegenda()
    }

    private fun aplicarEstiloLegenda() {
        val sub = playerView.subtitleView ?: return
        val tamanho = when (PlayerPrefs.legendaTamanho(this)) {
            PlayerPrefs.TAM_PEQUENA -> 0.042f
            PlayerPrefs.TAM_GRANDE -> 0.075f
            else -> 0.055f
        }
        val cor = if (PlayerPrefs.legendaCor(this) == PlayerPrefs.COR_AMARELA) {
            Color.YELLOW
        } else {
            Color.WHITE
        }
        val fundo = if (PlayerPrefs.legendaFundo(this) == PlayerPrefs.FUNDO_FAIXA) {
            0x99000000.toInt()
        } else {
            Color.TRANSPARENT
        }
        val posicao = when (PlayerPrefs.legendaPosicao(this)) {
            PlayerPrefs.POS_MEDIO -> 0.10f
            PlayerPrefs.POS_ALTO -> 0.18f
            else -> 0.02f
        }
        sub.setApplyEmbeddedStyles(false)
        sub.setApplyEmbeddedFontSizes(false)
        sub.setFractionalTextSize(tamanho)
        sub.setStyle(
            CaptionStyleCompat(
                cor,
                Color.TRANSPARENT,
                fundo,
                CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                Color.BLACK,
                Typeface.DEFAULT_BOLD
            )
        )
        sub.setBottomPaddingFraction(posicao)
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
        abrirDetalhes(midia)
    }

    private fun abrirDetalhes(midia: Midia) {
        midiaDetalhes = midia
        retornarDetalhes = false
        browser.visibility = View.INVISIBLE
        detailsPanel.visibility = View.VISIBLE

        val tipo = getString(
            if (midia.tipo == TipoMidia.SERIE) R.string.tipo_serie else R.string.tipo_filme
        )
        detailsTitle.text = midia.titulo
        detailsMeta.text = getString(R.string.midia_info_categoria, tipo, midia.categoria)
        detailsSinopse.text = getString(R.string.detalhes_buscando)
        detailsDiretor.visibility = View.GONE
        detailsElenco.visibility = View.GONE
        detailsBackdrop.setImageDrawable(null)
        detailsPoster.load(midia.capa) {
            placeholder(R.drawable.ic_movie)
            error(R.drawable.ic_movie)
            crossfade(false)
        }
        btnDetAssistir.setText(
            if (midia.tipo == TipoMidia.SERIE) {
                R.string.detalhes_episodios
            } else {
                R.string.detalhes_assistir
            }
        )
        atualizarChipsDetalhes()
        btnDetAssistir.requestFocus()

        thread {
            val detalhes = DetalhesLoader.obter(this, midia)
            runOnUiThread {
                if (midiaDetalhes != midia || detailsPanel.visibility != View.VISIBLE) {
                    return@runOnUiThread
                }
                preencherDetalhes(midia, tipo, detalhes)
            }
        }
    }

    private fun preencherDetalhes(midia: Midia, tipo: String, detalhes: DetalhesMidia?) {
        if (detalhes == null) {
            detailsSinopse.text = getString(R.string.detalhes_sem_info)
            return
        }
        val meta = mutableListOf(tipo, midia.categoria)
        detalhes.ano?.let { meta.add(it) }
        detalhes.genero?.let { meta.add(it) }
        detalhes.duracao?.let { meta.add(it) }
        detalhes.nota?.let { meta.add("★ $it") }
        detailsMeta.text = meta.joinToString(" • ")
        detailsSinopse.text = detalhes.sinopse ?: getString(R.string.detalhes_sem_info)
        detalhes.diretor?.let {
            detailsDiretor.text = getString(R.string.detalhes_diretor, it)
            detailsDiretor.visibility = View.VISIBLE
        }
        detalhes.elenco?.let {
            detailsElenco.text = getString(R.string.detalhes_elenco, it)
            detailsElenco.visibility = View.VISIBLE
        }
        detalhes.backdrop?.let { url ->
            detailsBackdrop.load(url) { crossfade(true) }
        }
        detalhes.poster?.let { url ->
            detailsPoster.load(url) {
                placeholder(R.drawable.ic_movie)
                error(R.drawable.ic_movie)
            }
        }
    }

    private fun atualizarChipsDetalhes() {
        btnDetAudio.text = getString(
            R.string.detalhes_audio_pref,
            PlayerPrefs.descricaoIdioma(this, PlayerPrefs.audio(this))
        )
        btnDetLegenda.text = getString(
            R.string.detalhes_legenda_pref,
            PlayerPrefs.descricaoIdioma(this, PlayerPrefs.legenda(this))
        )
    }

    private fun escolherPrefAudio() {
        val atual = PlayerPrefs.audio(this)
        val itens = PlayerPrefs.IDIOMAS_AUDIO
            .map { PlayerPrefs.descricaoIdioma(this, it) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.player_audio)
            .setItems(itens) { _, pos ->
                val escolhido = PlayerPrefs.IDIOMAS_AUDIO[pos]
                if (escolhido != atual) {
                    PlayerPrefs.setAudio(this, escolhido)
                    aplicarPreferencias()
                }
                atualizarChipsDetalhes()
            }
            .show()
    }

    private fun escolherPrefLegenda() {
        val atual = PlayerPrefs.legenda(this)
        val itens = PlayerPrefs.IDIOMAS_LEGENDA
            .map { PlayerPrefs.descricaoIdioma(this, it) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.player_legendas)
            .setItems(itens) { _, pos ->
                val escolhido = PlayerPrefs.IDIOMAS_LEGENDA[pos]
                if (escolhido != atual) {
                    PlayerPrefs.setLegenda(this, escolhido)
                    aplicarPreferencias()
                }
                atualizarChipsDetalhes()
            }
            .show()
    }

    private fun confirmarAssistir() {
        val midia = midiaDetalhes ?: return
        if (midia.tipo == TipoMidia.SERIE) {
            detailsPanel.visibility = View.GONE
            voltarEpisodioParaDetalhes = true
            abrirEpisodios(midia)
        } else {
            midia.url?.let { prepararReproducao(it) }
        }
    }

    private fun fecharDetalhes() {
        retornarDetalhes = false
        voltarEpisodioParaDetalhes = false
        midiaDetalhes = null
        detailsPanel.visibility = View.GONE
        browser.visibility = View.VISIBLE
        midiaGrid.requestFocus()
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
        episodesList.adapter = EpisodiosAdapter(serie) { prepararReproducao(it.url) }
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
        if (voltarEpisodioParaDetalhes && midiaDetalhes != null) {
            voltarEpisodioParaDetalhes = false
            detailsPanel.visibility = View.VISIBLE
            btnDetAssistir.requestFocus()
        } else {
            serieAtual = null
            browser.visibility = View.VISIBLE
            midiaGrid.requestFocus()
        }
    }

    private fun prepararReproducao(url: String) {
        dialogoTrilhas?.dismiss()
        tentativasMidia = 0
        preparando = true
        player?.apply {
            setMediaItem(PlayerSetup.item(url))
            playWhenReady = false
            prepare()
        }
        Toast.makeText(this, R.string.player_carregando, Toast.LENGTH_SHORT).show()
    }

    private fun confirmarTrilhas() {
        val audios = trilhas(C.TRACK_TYPE_AUDIO)
        val legendas = trilhas(C.TRACK_TYPE_TEXT)
        if (!PlayerPrefs.perguntarTrilhas(this) ||
            (audios.size <= 1 && legendas.isEmpty())
        ) {
            iniciarReproducao()
            return
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val marcados = mutableListOf<Triple<TextView, Int, Trilha?>>()
        var selAudio = audios.firstOrNull { it.selecionada }
        var selLegenda = legendas.firstOrNull { it.selecionada }
        fun rotulo(tipo: Int, trilha: Trilha?): String = when {
            trilha != null -> trilha.titulo
            tipo == C.TRACK_TYPE_AUDIO -> getString(R.string.player_padrao)
            else -> getString(R.string.player_desativadas)
        }

        fun atualizarMarcas() {
            marcados.forEach { (view, tipo, trilha) ->
                val ativa = when (tipo) {
                    C.TRACK_TYPE_AUDIO -> trilha == selAudio
                    else -> trilha == selLegenda
                }
                view.text = if (ativa) "✓ ${rotulo(tipo, trilha)}" else "   ${rotulo(tipo, trilha)}"
            }
        }

        fun item(tipo: Int, trilha: Trilha?): TextView {
            val view = TextView(this).apply {
                textSize = 15f
                setTextColor(Color.WHITE)
                setBackgroundResource(R.drawable.category_bg)
                isFocusable = true
                isClickable = true
                setPadding(36, 16, 36, 16)
                setOnClickListener {
                    if (tipo == C.TRACK_TYPE_AUDIO) {
                        selAudio = trilha
                        aplicarTrilha(C.TRACK_TYPE_AUDIO, trilha)
                    } else {
                        selLegenda = trilha
                        aplicarTrilha(C.TRACK_TYPE_TEXT, trilha)
                    }
                    atualizarMarcas()
                }
            }
            layout.addView(view)
            marcados.add(Triple(view, tipo, trilha))
            return view
        }

        fun secao(res: Int) {
            val label = TextView(this).apply {
                setText(res)
                textSize = 13f
                setTextColor(Color.parseColor("#9A9AA3"))
                setTypeface(typeface, Typeface.BOLD)
                setPadding(4, 20, 4, 8)
            }
            layout.addView(label)
        }

        if (audios.size > 1) {
            secao(R.string.player_audio)
            item(C.TRACK_TYPE_AUDIO, null)
            audios.forEach { item(C.TRACK_TYPE_AUDIO, it) }
        }
        if (legendas.isNotEmpty()) {
            secao(R.string.player_legendas)
            item(C.TRACK_TYPE_TEXT, null)
            legendas.forEach { item(C.TRACK_TYPE_TEXT, it) }
        }
        atualizarMarcas()

        dialogoTrilhas = AlertDialog.Builder(this)
            .setTitle(R.string.player_opcoes)
            .setView(layout)
            .setPositiveButton(R.string.detalhes_assistir) { _, _ -> iniciarReproducao() }
            .setNegativeButton(R.string.cancelar) { _, _ -> cancelarPreparacao() }
            .setOnCancelListener { cancelarPreparacao() }
            .create()
        dialogoTrilhas?.setOnShowListener {
            marcados.firstOrNull()?.first?.requestFocus()
        }
        dialogoTrilhas?.show()
    }

    private fun iniciarReproducao() {
        dialogoTrilhas = null
        tocando = true
        retornarDetalhes = detailsPanel.visibility == View.VISIBLE
        detailsPanel.visibility = View.GONE
        playerView.visibility = View.VISIBLE
        player?.play()
    }

    private fun cancelarPreparacao() {
        dialogoTrilhas = null
        preparando = false
        player?.apply {
            stop()
            clearMediaItems()
        }
    }

    private fun parar() {
        dialogoTrilhas?.dismiss()
        dialogoTrilhas = null
        preparando = false
        player?.apply {
            stop()
            clearMediaItems()
        }
        tocando = false
        playerView.visibility = View.GONE
        when {
            retornarDetalhes && midiaDetalhes != null -> {
                retornarDetalhes = false
                detailsPanel.visibility = View.VISIBLE
                browser.visibility = View.INVISIBLE
                btnDetAssistir.requestFocus()
            }
            episodesPanel.visibility == View.VISIBLE -> episodesList.requestFocus()
            else -> midiaGrid.requestFocus()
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
                            descricaoTrilha(grupo.getTrackFormat(indice)),
                            grupo.isTrackSelected(indice)
                        )
                    }
                }
            }
        }
    }

    private fun descricaoTrilha(formato: Format): String {
        val base = formato.label?.takeIf { it.isNotBlank() }
            ?: formato.language?.takeIf { it.isNotBlank() }
            ?: formato.id?.takeIf { it.isNotBlank() }
            ?: getString(R.string.player_trilha)
        val detalhes = mutableListOf<String>()
        formato.language?.takeIf { it.isNotBlank() && !base.contains(it, true) }
            ?.let { detalhes.add(it) }
        if (formato.channelCount > 0) detalhes.add("${formato.channelCount}ch")
        if (formato.bitrate > 0) detalhes.add("${formato.bitrate / 1000}kbps")
        return if (detalhes.isEmpty()) base else "$base • ${detalhes.joinToString(" • ")}"
    }

    private fun aplicarTrilha(tipo: Int, trilha: Trilha?) {
        val playerAtual = player ?: return
        val parametros = playerAtual.trackSelectionParameters.buildUpon()
        if (trilha == null) {
            if (tipo == C.TRACK_TYPE_TEXT) {
                parametros.setTrackTypeDisabled(tipo, true)
            } else {
                parametros.setTrackTypeDisabled(tipo, false)
                parametros.clearOverridesOfType(tipo)
            }
        } else {
            parametros.setTrackTypeDisabled(tipo, false)
                .setOverrideForType(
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
        val itens = (listOf(getString(R.string.player_padrao)) + trilhas.map {
            if (it.selecionada) "${it.titulo} • ${getString(R.string.player_atual)}" else it.titulo
        }).toTypedArray()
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
        val itens = (listOf(getString(R.string.player_desativadas)) + trilhas.map {
            if (it.selecionada) "${it.titulo} • ${getString(R.string.player_atual)}" else it.titulo
        }).toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.player_legendas)
            .setItems(itens) { _, pos ->
                aplicarTrilha(C.TRACK_TYPE_TEXT, if (pos == 0) null else trilhas[pos - 1])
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
            } else if (episodesPanel.visibility != View.VISIBLE &&
                detailsPanel.visibility != View.VISIBLE
            ) {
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
                        preparando -> cancelarPreparacao()
                        detailsPanel.visibility == View.VISIBLE -> fecharDetalhes()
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
