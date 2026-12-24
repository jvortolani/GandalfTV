package com.centraltv.launcher

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException

// O provedor encerra a conexão dos canais ao vivo .ts após ~16 MB —
// alguns segundos de vídeo. Em vez de deixar o EOF chegar ao player
// (ENDED → decoder fechado → tela preta), este DataSource reabre a
// conexão na mesma URL por dentro: o player continua recebendo bytes
// do buffer já acumulado e a imagem não apaga — apenas um pequeno
// salto no conteúdo em vez do ciclo trava/reconecta.
//
// Só se aplica ao endpoint de canal ao vivo ".../usuario/senha/id.ts"
// sem query string. Segmentos HLS (com ?token=...) e playlists .m3u8
// não podem ser reabertos assim: neles, EOF é o fim real do recurso.
class ReconnectDataSource(
    private val upstream: DataSource
) : DataSource {

    private var spec: DataSpec? = null
    private var reconecta = false

    override fun open(dataSpec: DataSpec): Long {
        spec = dataSpec
        val caminho = dataSpec.uri.path.orEmpty()
        reconecta = caminho.endsWith(".ts", ignoreCase = true) &&
            dataSpec.uri.query == null &&
            !caminho.contains("/hls/")
        return upstream.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        var falhas = 0
        while (true) {
            try {
                val lido = upstream.read(buffer, offset, length)
                if (lido != C.RESULT_END_OF_INPUT) return lido
            } catch (e: Exception) {
                if (!reconecta) throw e
            }
            if (!reconecta || falhas >= MAX_RECONNECTS) {
                return C.RESULT_END_OF_INPUT
            }
            falhas++
            try {
                upstream.close()
            } catch (_: IOException) {}
            try {
                Thread.sleep(minOf(300L * falhas, 1500L))
                upstream.open(spec!!)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return C.RESULT_END_OF_INPUT
            } catch (e: Exception) {
                // 404/transient ao reabrir: conta como falha e tenta de novo
            }
        }
    }

    override fun getUri(): Uri? = upstream.uri

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun getResponseHeaders(): Map<String, List<String>> =
        upstream.responseHeaders

    override fun close() = upstream.close()

    companion object {
        private const val MAX_RECONNECTS = 10
    }
}
