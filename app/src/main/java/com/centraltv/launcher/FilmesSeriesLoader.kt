package com.centraltv.launcher

import android.content.Context
import android.net.Uri
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.GZIPInputStream

object FilmesSeriesLoader {

    private const val API_URL =
        "https://api.github.com/repos/jvortolani/GandalfTV/contents/playlists"
    private const val RAW_BASE =
        "https://raw.githubusercontent.com/jvortolani/GandalfTV/main/playlists/"
    private const val PREFS = "filmes_series_cache"
    private const val KEY_CACHE_FINGERPRINT = "cache_fingerprint"
    private const val CACHE_FILE = "filmes_series.bin"
    private const val FORMAT_VERSION = 1
    private const val TAG = "FilmesSeriesLoader"

    private val arquivosMidia = listOf(
        "Filmes-Series.m3u8",
        "Filmes-Series-2.m3u8"
    )
    private val episodioRegex = Regex("(?i)\\bS(\\d{1,3})E(\\d{1,4})\\b")

    private data class ArquivoRepo(
        val nome: String,
        val sha: String,
        val url: String
    )

    private data class MidiaBuilder(
        val titulo: String,
        val categoria: String,
        val tipo: TipoMidia,
        var capa: String?,
        var url: String?,
        val episodios: MutableList<Episodio> = mutableListOf(),
        val episodiosVistos: HashSet<String> = HashSet()
    ) {
        fun toMidia() = Midia(
            titulo = titulo,
            categoria = categoria,
            capa = capa,
            tipo = tipo,
            url = url,
            episodios = episodios.toList()
        )
    }

    fun carregar(
        ctx: Context,
        progresso: (arquivo: Int, totalArquivos: Int, itens: Int) -> Unit = { _, _, _ -> }
    ): List<Midia> {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cache = File(ctx.filesDir, CACHE_FILE)
        val arquivosRepo = runCatching { listarArquivosRepo() }.getOrNull()
        val fingerprint = arquivosRepo
            ?.joinToString("|") { "${it.nome}:${it.sha}" }
            ?.let { "v$FORMAT_VERSION|$it" }

        if (cache.exists() && fingerprint != null &&
            prefs.getString(KEY_CACHE_FINGERPRINT, null) == fingerprint
        ) {
            val emCache = runCatching { lerCache(cache) }.getOrElse { emptyList() }
            if (emCache.isNotEmpty()) {
                Log.d(TAG, "Cache válido com ${emCache.size} títulos")
                return emCache
            }
        }

        if (cache.exists() && fingerprint == null) {
            val emCache = runCatching { lerCache(cache) }.getOrElse { emptyList() }
            if (emCache.isNotEmpty()) return emCache
        }

        val arquivos = arquivosRepo ?: arquivosMidia.map {
            ArquivoRepo(it, "", rawUrl(it))
        }
        val itens = LinkedHashMap<String, MidiaBuilder>()
        var falhas = 0

        arquivos.forEachIndexed { index, arquivo ->
            progresso(index + 1, arquivos.size, itens.size)
            runCatching { processarArquivo(arquivo, itens) { total ->
                progresso(index + 1, arquivos.size, total)
            } }.onFailure {
                falhas++
                Log.w(TAG, "Falha ao processar ${arquivo.nome}: ${it.javaClass.simpleName}")
            }
        }

        var resultado = itens.values
            .map { it.toMidia() }
            .sortedBy { it.tituloNormalizado }

        if (resultado.isEmpty()) {
            resultado = if (cache.exists()) {
                runCatching { lerCache(cache) }.getOrElse { emptyList() }
            } else emptyList()
            if (resultado.isEmpty()) throw IOException("Nenhum título encontrado")
            return resultado
        }

        if (falhas == 0) {
            escreverCache(cache, resultado)
            if (fingerprint != null) {
                prefs.edit().putString(KEY_CACHE_FINGERPRINT, fingerprint).apply()
            }
        }
        Log.d(TAG, "Consolidação concluída com ${resultado.size} títulos e $falhas falhas")
        return resultado
    }

    private fun processarArquivo(
        arquivo: ArquivoRepo,
        itens: LinkedHashMap<String, MidiaBuilder>,
        progresso: (Int) -> Unit
    ) {
        val conn = abrirConexao(arquivo.url)
        try {
            streamResposta(conn).bufferedReader(Charsets.UTF_8).use { reader ->
                var meta: String? = null
                var processados = 0
                while (true) {
                    val item = reader.readLine()?.trim() ?: break
                    when {
                        item.startsWith("#EXTINF") -> meta = item
                        item.isNotEmpty() && !item.startsWith("#") -> {
                            meta?.let { registrar(it, item, itens) }
                            meta = null
                            processados++
                            if (processados % 5000 == 0) progresso(processados)
                        }
                    }
                }
                progresso(processados)
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun registrar(
        extinf: String,
        url: String,
        itens: LinkedHashMap<String, MidiaBuilder>
    ) {
        val info = M3uParser.parseExtinf(extinf)
        val titulo = info.name.trim()
        if (titulo.isEmpty()) return

        val grupoNormalizado = M3uParser.normalizar(info.group)
        val tipo = if (url.contains("/series/") ||
            grupoNormalizado.startsWith("series")
        ) TipoMidia.SERIE else TipoMidia.FILME
        val categoria = MidiaCategorias.categoriaNormalizada(grupoNormalizado)

        if (tipo == TipoMidia.FILME) {
            val chave = "F|$categoria|${M3uParser.normalizar(titulo)}"
            val atual = itens.getOrPut(chave) {
                MidiaBuilder(titulo, categoria, tipo, info.logo, url)
            }
            if (atual.capa.isNullOrEmpty()) atual.capa = info.logo
            return
        }

        val rotulo = rotuloEpisodio(titulo)
        val tituloSerie = tituloBaseSerie(titulo)
        val chave = "S|$categoria|${M3uParser.normalizar(tituloSerie)}"
        val serie = itens.getOrPut(chave) {
            MidiaBuilder(tituloSerie, categoria, tipo, info.logo, null)
        }
        if (serie.capa.isNullOrEmpty()) serie.capa = info.logo

        if (rotulo != null) {
            if (serie.episodiosVistos.add(url)) {
                serie.episodios.add(Episodio(rotulo, url))
            }
        } else if (serie.url == null) {
            serie.url = url
        }
    }

    private fun rotuloEpisodio(titulo: String): String? {
        val match = episodioRegex.find(titulo) ?: return null
        val temporada = match.groupValues[1].toIntOrNull() ?: return null
        val episodio = match.groupValues[2].toIntOrNull() ?: return null
        return "S%02dE%02d".format(temporada, episodio)
    }

    private fun tituloBaseSerie(titulo: String): String =
        titulo.replace(episodioRegex, "").trim().ifEmpty { titulo.trim() }

    fun resolverEpisodios(serie: Midia): List<Episodio> {
        val url = serie.url ?: return emptyList()
        val uri = Uri.parse(url)
        val partes = uri.pathSegments
        if (partes.size < 4 || partes[0] != "series") {
            return listOf(Episodio("Reproduzir", url))
        }

        val base = "${uri.scheme}://${uri.host}${if (uri.port > 0) ":${uri.port}" else ""}"
        val usuario = partes[1]
        val senha = partes[2]
        val serieId = partes[3].substringBeforeLast('.')
        val api = "$base/player_api.php?username=${URLEncoder.encode(usuario, "UTF-8")}" +
            "&password=${URLEncoder.encode(senha, "UTF-8")}" +
            "&action=get_series_info&series_id=${URLEncoder.encode(serieId, "UTF-8")}"

        val conn = abrirConexao(api)
        try {
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            val json = streamResposta(conn).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val episodios = episodiosApi(JSONObject(json), base, usuario, senha)
            return episodios.ifEmpty { listOf(Episodio("Reproduzir", url)) }
        } finally {
            conn.disconnect()
        }
    }

    private fun episodiosApi(
        json: JSONObject,
        base: String,
        usuario: String,
        senha: String
    ): List<Episodio> {
        val encontrados = mutableListOf<Triple<Int, Int, String>>()
        val episodios = json.opt("episodes")
        when (episodios) {
            is JSONObject -> {
                val temporadas = episodios.keys().asSequence().toList()
                    .sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
                for (temporadaKey in temporadas) {
                    val temporada = temporadaKey.toIntOrNull() ?: 1
                    val lista = episodios.optJSONArray(temporadaKey) ?: continue
                    adicionarEpisodiosApi(lista, temporada, encontrados)
                }
            }
            is JSONArray -> adicionarEpisodiosApi(episodios, 1, encontrados)
        }
        return encontrados
            .sortedWith(compareBy({ it.first }, { it.second }))
            .map { (temporada, numero, idExt) ->
                val id = idExt.substringBefore('|')
                val ext = idExt.substringAfter('|', "mp4")
                Episodio(
                    "S%02dE%02d".format(temporada, numero),
                    "$base/series/${Uri.encode(usuario)}/${Uri.encode(senha)}/$id.$ext"
                )
            }
    }

    private fun adicionarEpisodiosApi(
        lista: JSONArray,
        temporadaPadrao: Int,
        encontrados: MutableList<Triple<Int, Int, String>>
    ) {
        for (i in 0 until lista.length()) {
            val item = lista.optJSONObject(i) ?: continue
            val id = item.optString("id")
            if (id.isEmpty()) continue
            val temporada = item.optString("season")
                .toIntOrNull() ?: temporadaPadrao
            val numero = item.optString("episode_num")
                .toIntOrNull() ?: (i + 1)
            val ext = item.optString("container_extension", "mp4")
            encontrados.add(Triple(temporada, numero, "$id|$ext"))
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
            if (nome in arquivosMidia) {
                encontrados[nome] = ArquivoRepo(nome, item.optString("sha"), rawUrl(nome))
            }
        }
        return arquivosMidia.mapNotNull { encontrados[it] }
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

    private fun escreverCache(file: File, itens: List<Midia>) {
        val tmp = File(file.parentFile, "$CACHE_FILE.tmp")
        DataOutputStream(BufferedOutputStream(tmp.outputStream())).use { out ->
            out.writeInt(FORMAT_VERSION)
            out.writeInt(itens.size)
            for (item in itens) {
                writeText(out, item.titulo)
                writeText(out, item.categoria)
                writeText(out, item.capa)
                writeText(out, item.tipo.name)
                writeText(out, item.url)
                out.writeInt(item.episodios.size)
                for (episodio in item.episodios) {
                    writeText(out, episodio.rotulo)
                    writeText(out, episodio.url)
                }
            }
        }
        if (file.exists()) file.delete()
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
    }

    private fun lerCache(file: File): List<Midia> {
        if (!file.exists()) return emptyList()
        DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
            if (input.readInt() != FORMAT_VERSION) return emptyList()
            val total = input.readInt()
            val itens = ArrayList<Midia>(total)
            repeat(total) {
                val titulo = readText(input).orEmpty()
                val categoria = readText(input).orEmpty()
                val capa = readText(input)
                val tipo = runCatching { TipoMidia.valueOf(readText(input).orEmpty()) }
                    .getOrDefault(TipoMidia.FILME)
                val url = readText(input)
                val totalEpisodios = input.readInt()
                val episodios = ArrayList<Episodio>(totalEpisodios)
                repeat(totalEpisodios) {
                    episodios.add(Episodio(readText(input).orEmpty(), readText(input).orEmpty()))
                }
                itens.add(Midia(titulo, categoria, capa, tipo, url, episodios))
            }
            return itens
        }
    }

    private fun writeText(out: DataOutputStream, valor: String?) {
        val bytes = valor?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)
        out.writeInt(bytes.size)
        out.write(bytes)
    }

    private fun readText(input: DataInputStream): String? {
        val tamanho = input.readInt()
        if (tamanho <= 0) return null
        val bytes = ByteArray(tamanho)
        input.readFully(bytes)
        return String(bytes, Charsets.UTF_8)
    }
}
