package com.centraltv.launcher

import android.os.Bundle
import android.util.Log
import android.text.InputFilter
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream
import kotlin.concurrent.thread

class TvActivity : AppCompatActivity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var channelList: RecyclerView
    private lateinit var status: TextView
    private lateinit var sidePanel: View
    private lateinit var categoryTabs: RecyclerView
    private lateinit var btnBuscar: Button
    private var tocandoAlgo = false
    private var ultimoVoltar = 0L
    private var todosCanais: List<Channel> = emptyList()
    private var canaisPorCategoria: Map<String, List<Channel>> = emptyMap()
    private var canaisSemAdulto: List<Channel> = emptyList()
    private var adultoDesbloqueado = false
    private var dialogPinAberto = false
    private var categoriaAtual = "Todos"
    private var okLongoConsumido = false
    private var ultimoDescerDasTabs = 0L
    private var tentativasCanal = 0
    private var canalAtual: Channel? = null
    private var urlEfetiva: String? = null
    private var tsJaTentado = false

    private companion object {
        const val TAG = "TvActivity"
    }

    private data class CatalogoCanais(
        val todosOrdenados: List<Channel>,
        val semAdulto: List<Channel>,
        val porCategoria: Map<String, List<Channel>>,
        val abas: List<String>
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tv)

        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        playerView = findViewById(R.id.playerView)
        channelList = findViewById(R.id.channelList)
        status = findViewById(R.id.statusText)
        sidePanel = findViewById(R.id.sidePanel)
        categoryTabs = findViewById(R.id.categoryTabs)
        btnBuscar = findViewById(R.id.btnBuscar)
        channelList.layoutManager = ChannelListView.LayoutManagerCanais(this).apply {
            initialPrefetchItemCount = 12
        }
        channelList.setHasFixedSize(true)
        channelList.itemAnimator = null
        channelList.setItemViewCacheSize(25)
        channelList.isNestedScrollingEnabled = false
        categoryTabs.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        categoryTabs.setHasFixedSize(true)
        categoryTabs.itemAnimator = null

        btnBuscar.setOnClickListener { abrirBusca() }

        initPlayer()
        carregarLista()
    }

    private fun abrirBusca() {
        val input = EditText(this).apply {
            hint = getString(R.string.buscar_hint)
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine()
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.buscar_titulo)
            .setView(input)
            .setPositiveButton(R.string.buscar, null)
            .setNegativeButton(R.string.cancelar, null)
            .create()

        dialog.setOnShowListener {
            input.requestFocus()
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                dialog.dismiss()
                buscarCanais(input.text.toString().trim())
            }
        }
        dialog.show()
    }

    private fun buscarCanais(termo: String) {
        if (termo.isEmpty()) {
            filtrarCategoria(categoriaAtual)
            return
        }
        val chave = M3uParser.normalizar(termo)
        val base = if (adultoDesbloqueado) todosCanais else canaisSemAdulto
        val resultados = base
            .filter { it.nomeNormalizado.contains(chave) }
            .sortedBy { it.nomeNormalizado }
        atualizarListaCanais(resultados)
        channelList.requestFocus()
        Toast.makeText(
            this,
            getString(R.string.busca_resultado, resultados.size),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun initPlayer() {
        player = PlayerSetup.criar(this).also {
            playerView.player = it
            it.playWhenReady = true
            it.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_READY -> {
                            tentativasCanal = 0
                            playerView.removeCallbacks(watchdogRebuffer)
                        }
                        Player.STATE_BUFFERING -> {
                            playerView.removeCallbacks(watchdogRebuffer)
                            playerView.postDelayed(watchdogRebuffer, 20_000)
                        }
                        Player.STATE_ENDED -> {
                            Log.d(TAG, "state ENDED -> reconectar")
                            reconectarSeAoVivo()
                        }
                        Player.STATE_IDLE ->
                            playerView.removeCallbacks(watchdogRebuffer)
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    // Se a variante .m3u8 falhou, tenta o .ts original
                    // uma vez antes dos retries normais.
                    if (!tsJaTentado && usarTsFallback()) return
                    if (tentativasCanal < 3) {
                        tentativasCanal++
                        playerView.postDelayed({
                            player?.let { p ->
                                if (error.errorCode ==
                                    PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
                                ) {
                                    p.seekToDefaultPosition()
                                }
                                p.prepare()
                            }
                        }, 1000L * tentativasCanal)
                    } else {
                        tentativasCanal = 0
                        Toast.makeText(
                            this@TvActivity,
                            R.string.canal_erro,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            })
        }
    }

    private fun carregarLista() {
        val fonte = FonteStore.fonteAtiva(this)
        status.visibility = View.VISIBLE
        status.setText(R.string.carregando)
        thread {
            val result = runCatching {
                if (fonte.id == FonteStore.RAMYS_TODOS_ID) {
                    RamysPlaylistLoader.carregar(this) { atual, total ->
                        runOnUiThread {
                            status.text = getString(R.string.carregando_fontes, atual, total)
                        }
                    }
                } else {
                    val conn = URL(fonte.url).openConnection() as HttpURLConnection
                    conn.connectTimeout = 15000
                    conn.readTimeout = 30000
                    conn.setRequestProperty("Accept-Encoding", "gzip")
                    streamResposta(conn).bufferedReader(Charsets.UTF_8).use {
                        M3uParser.parse(it)
                    }
                }
            }

            val catalogo = result.getOrNull()?.takeIf { it.isNotEmpty() }?.let { canais ->
                // Pré-computa busca, ordenação e agrupamento fora da
                // thread de UI para não travar a tela.
                canais.forEach { it.nomeNormalizado; it.categoria }
                val porCategoria = canais.groupBy { it.categoria }
                    .mapValues { e -> e.value.sortedBy { it.nomeNormalizado } }
                val ordenadas = porCategoria.keys.sortedWith(
                    compareBy<String> {
                        val pos = M3uParser.ordemCategorias.indexOf(it)
                        if (pos >= 0) pos else M3uParser.ordemCategorias.size
                    }.thenBy { it }
                )
                CatalogoCanais(
                    todosOrdenados = canais.sortedBy { it.nomeNormalizado },
                    semAdulto = canais.filterNot { it.categoria == "Adulto" }
                        .sortedBy { it.nomeNormalizado },
                    porCategoria = porCategoria,
                    abas = listOf("Todos") + ordenadas
                )
            }

            runOnUiThread {
                if (catalogo != null) {
                    status.visibility = View.GONE
                    montarCategorias(catalogo)
                    channelList.requestFocus()
                } else {
                    status.setText(
                        if (result.isSuccess) R.string.lista_vazia else R.string.lista_erro
                    )
                }
            }
        }
    }

    // Transmissão ao vivo que trava em buffering por muito tempo:
    // reconecta em vez de ficar congelado.
    private val watchdogRebuffer = Runnable {
        if (tocandoAlgo && player?.playbackState == Player.STATE_BUFFERING) {
            reconectarSeAoVivo()
        }
    }

    // O provedor pode encerrar a conexão (o player recebe ENDED);
    // para canal ao vivo isso é queda, então reconecta.
    private fun reconectarSeAoVivo() {
        val url = urlEfetiva ?: canalAtual?.url ?: return
        if (!tocandoAlgo) return
        if (tentativasCanal < 3) {
            tentativasCanal++
            playerView.postDelayed({
                // prepare() sozinho não religa um stream que já foi
                // para ENDED; recria a fonte como se fosse um novo canal.
                player?.apply {
                    stop()
                    setMediaItem(PlayerSetup.item(url))
                    prepare()
                }
            }, 600L * tentativasCanal)
        } else {
            tentativasCanal = 0
            Toast.makeText(this, R.string.canal_erro, Toast.LENGTH_SHORT).show()
        }
    }

    // Alguns servidores não têm a variante .m3u8 do canal; nesse caso
    // volta para o .ts original (com reconexão por ENDED, como antes).
    private fun usarTsFallback(): Boolean {
        val canal = canalAtual ?: return false
        if (urlEfetiva == canal.url) return false
        tsJaTentado = true
        urlEfetiva = canal.url
        Log.d(TAG, "m3u8 falhou -> fallback para .ts")
        player?.apply {
            stop()
            setMediaItem(PlayerSetup.item(canal.url))
            prepare()
        }
        return true
    }

    private fun streamResposta(conn: HttpURLConnection): InputStream {
        val stream = conn.inputStream
        val encoding = conn.getHeaderField("Content-Encoding").orEmpty()
        return if (encoding.contains("gzip", ignoreCase = true)) GZIPInputStream(stream) else stream
    }

    private fun montarCategorias(catalogo: CatalogoCanais) {
        todosCanais = catalogo.todosOrdenados
        canaisSemAdulto = catalogo.semAdulto
        canaisPorCategoria = catalogo.porCategoria
        categoryTabs.adapter = CategoriesAdapter(catalogo.abas) { selecionarCategoria(it) }
        filtrarCategoria("Todos")
    }

    private fun selecionarCategoria(categoria: String): Boolean {
        if (categoria == "Adulto" && !adultoDesbloqueado) {
            pedirPinAdulto()
            return false
        }
        filtrarCategoria(categoria)
        return true
    }

    private fun filtrarCategoria(categoria: String) {
        categoriaAtual = categoria
        val canais = when {
            categoria == "Todos" && adultoDesbloqueado -> todosCanais
            categoria == "Todos" -> canaisSemAdulto
            else -> canaisPorCategoria[categoria].orEmpty()
        }
        atualizarListaCanais(canais)
        restaurarFocoNasTabs()
    }

    private fun atualizarListaCanais(canais: List<Channel>) {
        val adapter = channelList.adapter as? ChannelsAdapter
        if (adapter == null) {
            channelList.adapter = ChannelsAdapter(canais) { tocar(it) }
        } else {
            adapter.atualizar(canais)
        }
    }

    // A troca de lista relayout o painel e pode derrubar o foco da
    // aba para o primeiro canal; devolve o foco à aba selecionada,
    // exceto se o usuário desceu para a lista de propósito.
    private fun restaurarFocoNasTabs() {
        if (!categoryTabs.hasFocus()) return
        categoryTabs.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            if (sidePanel.visibility != View.VISIBLE || categoryTabs.hasFocus()) return@postDelayed
            if (System.currentTimeMillis() - ultimoDescerDasTabs < 400) return@postDelayed
            val pos = (categoryTabs.adapter as? CategoriesAdapter)?.selectedPos ?: return@postDelayed
            categoryTabs.findViewHolderForAdapterPosition(pos)?.itemView?.requestFocus()
        }, 150)
    }

    private fun pedirPinAdulto() {
        if (dialogPinAberto) return
        dialogPinAberto = true

        val input = EditText(this).apply {
            hint = getString(R.string.pin_adulto_hint)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(4))
            setSingleLine()
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.pin_adulto_titulo)
            .setMessage(R.string.pin_adulto_mensagem)
            .setView(input)
            .setPositiveButton(R.string.desbloquear, null)
            .setNegativeButton(R.string.cancelar, null)
            .create()

        dialog.setOnShowListener {
            input.requestFocus()
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val pin = input.text.toString()
                if (ParentalControl.pinCorreto(this, pin)) {
                    adultoDesbloqueado = true
                    dialog.dismiss()
                    (categoryTabs.adapter as? CategoriesAdapter)?.selecionarCategoria("Adulto")
                    filtrarCategoria("Adulto")
                } else {
                    input.setText("")
                    input.error = getString(R.string.pin_incorreto)
                }
            }
        }
        dialog.setOnDismissListener { dialogPinAberto = false }
        dialog.show()
    }

    private fun tocar(channel: Channel) {
        if (channel.categoria == "Adulto" && !adultoDesbloqueado) {
            mostrarLista()
            pedirPinAdulto()
            return
        }
        tentativasCanal = 0
        canalAtual = channel
        urlEfetiva = PlayerSetup.urlPreferida(channel.url)
        tsJaTentado = urlEfetiva == channel.url
        player?.apply {
            setMediaItem(PlayerSetup.item(urlEfetiva!!))
            prepare()
            play()
        }
        tocandoAlgo = true
        esconderLista()
    }

    private fun esconderLista() {
        sidePanel.visibility = View.GONE
    }

    private fun mostrarLista() {
        sidePanel.visibility = View.VISIBLE
        channelList.requestFocus()
    }

    private fun focarBusca() {
        sidePanel.visibility = View.VISIBLE
        btnBuscar.requestFocus()
    }

    private fun ehOk(event: KeyEvent): Boolean =
        event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            event.keyCode == KeyEvent.KEYCODE_ENTER

    private fun okPressionado(event: KeyEvent): Boolean =
        ehOk(event) && (event.isLongPress || event.repeatCount > 0)

    private fun focoNoUltimoCanal(): Boolean {
        val adapter = channelList.adapter ?: return false
        val focused = channelList.focusedChild ?: return false
        return channelList.getChildAdapterPosition(focused) == adapter.itemCount - 1
    }

    private fun noFimDaLista(): Boolean {
        if (focoNoUltimoCanal()) return true
        // Caso o foco esteja no próprio RecyclerView (sem item filho),
        // trava apenas se a lista não puder mais rolar para baixo.
        if (channelList.isFocused && !channelList.canScrollVertically(1)) return true
        // Último item visível e sem scroll restante: foco não sai da lista.
        val lm = channelList.layoutManager as? LinearLayoutManager ?: return false
        val count = channelList.adapter?.itemCount ?: 0
        return count > 0 &&
            lm.findLastVisibleItemPosition() >= count - 1 &&
            !channelList.canScrollVertically(1) &&
            channelList.focusedChild != null &&
            channelList.getChildAdapterPosition(channelList.focusedChild!!) == RecyclerView.NO_POSITION
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP && ehOk(event) && okLongoConsumido) {
            okLongoConsumido = false
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && okPressionado(event)) {
            okLongoConsumido = true
            focarBusca()
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_BACK) {
            processarVoltar()
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN &&
            event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN &&
            categoryTabs.hasFocus()
        ) {
            ultimoDescerDasTabs = System.currentTimeMillis()
        }
        if (event.action == KeyEvent.ACTION_DOWN &&
            event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN &&
            channelList.hasFocus() && noFimDaLista()
        ) {
            return true
        }
        if (sidePanel.visibility == View.GONE && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    mostrarLista()
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun processarVoltar() {
        val agora = System.currentTimeMillis()
        if (agora - ultimoVoltar < 2000) {
            finish()
            return
        }
        ultimoVoltar = agora
        if (tocandoAlgo) {
            if (sidePanel.visibility == View.VISIBLE) esconderLista() else mostrarLista()
        }
        Toast.makeText(this, R.string.aviso_sair, Toast.LENGTH_SHORT).show()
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
