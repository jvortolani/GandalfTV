package com.centraltv.launcher

import android.util.Log
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

// Servidor de sinal local: o aparelho busca cada canal UMA vez no
// provedor e retransmite o fluxo pela rede local. Como a conta só
// permite 1 conexão simultânea no provedor, todos os aparelhos que
// assistem o mesmo canal dividem essa conexão em vez de disputá-la.
// O relay também refaz a conexão com o provedor quando ele a encerra
// (~16 MB), então os clientes nem percebem o corte.
object RelayServer {

    private const val TAG = "RelayServer"
    const val PORTA = 8090

    @Volatile private var servidor: Thread? = null
    private val canais = ConcurrentHashMap<String, CanalRelay>()

    fun iniciar() {
        if (servidor?.isAlive == true) return
        servidor = thread(isDaemon = true, name = "relay-server") {
            try {
                ServerSocket(PORTA).use { socket ->
                    Log.d(TAG, "servidor de sinal na porta $PORTA")
                    while (true) {
                        atender(socket.accept())
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "servidor encerrou: ${e.message}")
            }
        }
    }

    private fun atender(cliente: Socket) {
        thread(isDaemon = true) {
            try {
                val cabecalho = lerCabecalho(cliente.getInputStream())
                    ?: return@thread fechar(cliente)
                val caminho = Regex("GET\\s+(\\S+)").find(cabecalho)
                    ?.groupValues?.get(1) ?: return@thread fechar(cliente)
                if (caminho.startsWith("/c?u=")) {
                    val urlOriginal = URLDecoder.decode(
                        caminho.removePrefix("/c?u="), "UTF-8"
                    )
                    servir(cliente, urlOriginal)
                } else {
                    responderTexto(cliente, "{\"ok\":true}")
                }
            } catch (_: Exception) {
                fechar(cliente)
            }
        }
    }

    private fun servir(cliente: Socket, urlOriginal: String) {
        val saida = cliente.getOutputStream()
        saida.write(
            ("HTTP/1.1 200 OK\r\n" +
                "Content-Type: video/mp2t\r\n" +
                "Cache-Control: no-cache\r\n" +
                "Connection: close\r\n\r\n").toByteArray()
        )
        saida.flush()
        canais.getOrPut(urlOriginal) { CanalRelay(urlOriginal) }
            .adicionar(cliente, saida)
    }

    private fun responderTexto(cliente: Socket, corpo: String) {
        try {
            val bytes = corpo.toByteArray()
            cliente.getOutputStream().apply {
                write(
                    ("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n" +
                        "Content-Length: ${bytes.size}\r\n" +
                        "Connection: close\r\n\r\n").toByteArray()
                )
                write(bytes)
                flush()
            }
        } catch (_: Exception) {}
        fechar(cliente)
    }

    private fun lerCabecalho(entrada: InputStream): String? {
        val buf = ByteArray(4096)
        var total = 0
        while (total < buf.size) {
            val n = entrada.read(buf, total, buf.size - total)
            if (n <= 0) break
            total += n
            val texto = String(buf, 0, total)
            if (texto.contains("\r\n\r\n")) return texto
        }
        return if (total > 0) String(buf, 0, total) else null
    }

    private fun fechar(s: Socket) {
        try { s.close() } catch (_: Exception) {}
    }

    // Uma conexão com o provedor alimentando N clientes locais.
    // Quando o provedor encerra a conexão, ela é refeita aqui dentro —
    // os clientes continuam recebendo bytes sem saber do corte.
    private class CanalRelay(private val urlOriginal: String) {
        private val clientes = ConcurrentHashMap<Socket, OutputStream>()
        @Volatile private var ativo = false

        fun adicionar(cliente: Socket, saida: OutputStream) {
            clientes[cliente] = saida
            synchronized(this) {
                if (!ativo) {
                    ativo = true
                    thread(isDaemon = true) { bombear() }
                }
            }
        }

        private fun bombear() {
            val buf = ByteArray(64 * 1024)
            var falhas = 0
            while (clientes.isNotEmpty() && falhas <= 20) {
                try {
                    val conn = URL(urlOriginal).openConnection() as HttpURLConnection
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 20_000
                    conn.instanceFollowRedirects = true
                    conn.setRequestProperty("User-Agent", "GandalfTV")
                    Log.d(TAG, "upstream abrindo ${urlOriginal.take(60)} http=${conn.responseCode}")
                    conn.inputStream.use { entrada ->
                        falhas = 0
                        while (clientes.isNotEmpty()) {
                            val n = entrada.read(buf)
                            if (n < 0) break
                            distribuir(buf, n)
                        }
                    }
                    Log.d(TAG, "upstream EOF")
                } catch (e: Exception) {
                    falhas++
                    Log.w(TAG, "upstream erro ($falhas): ${e.javaClass.simpleName} ${e.message}")
                }
                if (clientes.isEmpty()) break
                try {
                    Thread.sleep(minOf(400L * falhas, 3_000L))
                } catch (_: InterruptedException) {
                    break
                }
            }
            ativo = false
            Log.d(TAG, "bombear fim")
        }

        private fun distribuir(buf: ByteArray, n: Int) {
            val iter = clientes.entries.iterator()
            while (iter.hasNext()) {
                val e = iter.next()
                try {
                    e.value.write(buf, 0, n)
                    e.value.flush()
                } catch (_: Exception) {
                    iter.remove()
                    try { e.key.close() } catch (_: Exception) {}
                }
            }
        }
    }
}
