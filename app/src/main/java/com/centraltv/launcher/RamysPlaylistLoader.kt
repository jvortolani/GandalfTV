package com.centraltv.launcher

import android.content.Context
import android.util.Log
import org.json.JSONArray
import java.io.BufferedWriter
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.GZIPInputStream

object RamysPlaylistLoader {

    private const val API_URL =
        "https://api.github.com/repos/jvortolani/GandalfTV/contents/playlists"
    private const val RAW_BASE =
        "https://raw.githubusercontent.com/jvortolani/GandalfTV/main/playlists/"
    private const val PREFS = "ramys_cache"
    private const val KEY_CACHE_FINGERPRINT = "cache_fingerprint"
    private const val CACHE_FILE = "ramys_canais_consolidado.m3u"
    private const val FORMAT_VERSION = 1
    private const val TAG = "RamysPlaylistLoader"

    private val arquivosCanais = listOf(
        "Canais.m3u8",
        "CanaisBR01.m3u8",
        "CanaisBR02.m3u8",
        "CanaisBR03.m3u8",
        "CanaisBR04.m3u8",
        "Só-Canais (2).m3u8",
        "Só-Canais.m3u8"
    )

    // Subconjuntos de arquivos para fontes de painel único.
    private val arquivosPorFonte = mapOf(
        FonteStore.CANAIS_A_ID to listOf("Canais.m3u8"),
        FonteStore.CANAIS_B_ID to listOf("CanaisBR02.m3u8")
    )

    private data class ArquivoRepo(
        val nome: String,
        val sha: String,
        val url: String
    )

    fun ehFonteDoRepositorio(fonteId: String): Boolean =
        fonteId == FonteStore.RAMYS_TODOS_ID || arquivosPorFonte.containsKey(fonteId)

    fun carregar(
        ctx: Context,
        fonteId: String = FonteStore.RAMYS_TODOS_ID,
        progresso: (atual: Int, total: Int) -> Unit = { _, _ -> }
    ): List<Channel> {
        val alvo = arquivosPorFonte[fonteId]
        val cacheNome = if (alvo == null) CACHE_FILE else "ramys_cache_$fonteId.m3u"
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cache = File(ctx.filesDir, cacheNome)
        val arquivosRepo = runCatching { listarArquivosRepo() }.getOrNull()
            ?.let { lista -> alvo?.let { a -> lista.filter { it.nome in a } } ?: lista }
        val fingerprint = arquivosRepo
            ?.joinToString("|") { "${it.nome}:${it.sha}" }
            ?.let { "v$FORMAT_VERSION|$it" }

        if (cache.exists() && fingerprint != null &&
            prefs.getString(KEY_CACHE_FINGERPRINT, null) == fingerprint
        ) {
            val emCache = lerCache(cache)
            if (emCache.isNotEmpty()) {
                Log.d(TAG, "Cache válido com ${emCache.size} canais")
                return emCache
            }
        }

        if (cache.exists() && fingerprint == null) {
            val emCache = runCatching { lerCache(cache) }.getOrElse { emptyList() }
            if (emCache.isNotEmpty()) return emCache
        }

        val arquivos = arquivosRepo ?: (alvo ?: arquivosCanais
            .filterNot { it == "CanaisBR01.m3u8" })
            .map { ArquivoRepo(it, "", rawUrl(it)) }
        val paraBaixar = arquivos.distinctBy { if (it.sha.isNotEmpty()) it.sha else it.nome }
        val canais = mutableListOf<Channel>()
        val titulosVistos = HashSet<String>()
        val tmp = File(ctx.cacheDir, "ramys_canais.tmp")
        var falhas = 0

        tmp.delete()
        tmp.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write("#EXTM3U")
            writer.newLine()
            paraBaixar.forEachIndexed { index, arquivo ->
                progresso(index + 1, paraBaixar.size)
                Log.d(TAG, "Processando ${arquivo.nome}")
                val inicio = System.currentTimeMillis()
                val antes = canais.size
                runCatching {
                    processarArquivo(arquivo, writer, titulosVistos, canais)
                }.onSuccess {
                    val duracao = System.currentTimeMillis() - inicio
                    Log.d(TAG, "${arquivo.nome} concluído em ${duracao}ms com ${canais.size - antes} novos canais")
                }.onFailure {
                    falhas++
                    Log.w(TAG, "Falha ao processar ${arquivo.nome}: ${it.javaClass.simpleName}")
                }
            }
        }

        if (canais.isEmpty()) {
            tmp.delete()
            if (cache.exists()) {
                val emCache = runCatching { lerCache(cache) }.getOrElse { emptyList() }
                if (emCache.isNotEmpty()) return emCache
            }
            throw IOException("Nenhum canal encontrado nas listas do repositório")
        }

        if (falhas == 0) {
            if (cache.exists()) cache.delete()
            if (!tmp.renameTo(cache)) {
                tmp.copyTo(cache, overwrite = true)
                tmp.delete()
            }
            if (fingerprint != null) {
                prefs.edit().putString(KEY_CACHE_FINGERPRINT, fingerprint).apply()
            }
        } else {
            tmp.delete()
        }

        Log.d(TAG, "Consolidação concluída com ${canais.size} canais e $falhas falhas")
        return canais
    }

    private fun processarArquivo(
        arquivo: ArquivoRepo,
        writer: BufferedWriter,
        titulosVistos: HashSet<String>,
        canais: MutableList<Channel>
    ) {
        val conn = abrirConexao(arquivo.url)
        try {
            streamResposta(conn).bufferedReader(Charsets.UTF_8).use { reader ->
                var extinf: String? = null
                var encontrouCanais = false
                var naoCanaisSeguidos = 0
                while (true) {
                    val line = reader.readLine() ?: break
                    val item = line.trim()
                    when {
                        item.startsWith("#EXTINF") -> extinf = item
                        item.isNotEmpty() && !item.startsWith("#") -> {
                            val meta = extinf
                            if (meta != null) {
                                val info = M3uParser.parseExtinf(meta)
                                if (ehCanal(info.group)) {
                                    encontrouCanais = true
                                    naoCanaisSeguidos = 0
                                    val chave = M3uParser.normalizar(info.name).ifEmpty { item }
                                    if (titulosVistos.add(chave)) {
                                        writer.write(meta)
                                        writer.newLine()
                                        writer.write(item)
                                        writer.newLine()
                                        canais.add(Channel(info.name, info.group, info.logo, item))
                                    }
                                } else if (encontrouCanais) {
                                    naoCanaisSeguidos++
                                }
                                extinf = null
                            }
                        }
                    }
                    if (naoCanaisSeguidos >= 5000) break
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun listarArquivosRepo(): List<ArquivoRepo> {
        val conn = abrirConexao(API_URL)
        val json = streamResposta(conn).bufferedReader(Charsets.UTF_8).use { it.readText() }
        conn.disconnect()
        val encontrados = mutableMapOf<String, ArquivoRepo>()
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            val nome = item.optString("name")
            if (nome in arquivosCanais) {
                encontrados[nome] = ArquivoRepo(nome, item.optString("sha"), rawUrl(nome))
            }
        }
        return arquivosCanais.mapNotNull { encontrados[it] }
    }

    private fun abrirConexao(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 120000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "CentralTV-Android")
            setRequestProperty("Accept-Encoding", "gzip")
        }

    private fun streamResposta(conn: HttpURLConnection): InputStream {
        val stream = conn.inputStream
        val encoding = conn.getHeaderField("Content-Encoding").orEmpty()
        return if (encoding.contains("gzip", ignoreCase = true)) GZIPInputStream(stream) else stream
    }

    private fun rawUrl(nome: String): String {
        val encoded = URLEncoder.encode(nome, "UTF-8").replace("+", "%20")
        return RAW_BASE + encoded
    }

    private fun lerCache(file: File): List<Channel> =
        file.bufferedReader(Charsets.UTF_8).use { M3uParser.parse(it) }

    private fun ehCanal(group: String): Boolean {
        val bruto = group.lowercase().trimStart()
        val provavel = bruto.startsWith("canais") ||
            bruto.startsWith("z - canais") ||
            bruto.startsWith("z canais") ||
            bruto.startsWith("especial") ||
            bruto == "religiosos" ||
            bruto.startsWith("adultos") ||
            bruto.startsWith("a fazenda") ||
            bruto.startsWith("jogos de hoje")
        if (!provavel) return false

        val chave = M3uParser.normalizar(group)
        return chave.startsWith("canais") ||
            chave.startsWith("z canais") ||
            chave.startsWith("especial") ||
            chave == "religiosos" ||
            chave.startsWith("adultos") ||
            chave.startsWith("a fazenda") ||
            chave.startsWith("jogos de hoje")
    }
}
