package com.centraltv.launcher

import android.content.Context
import android.net.Uri
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.GZIPInputStream

data class DetalhesMidia(
    val sinopse: String?,
    val elenco: String?,
    val diretor: String?,
    val genero: String?,
    val ano: String?,
    val duracao: String?,
    val nota: String?,
    val backdrop: String?,
    val poster: String?
)

object DetalhesLoader {

    private const val TAG = "DetalhesLoader"
    private const val CACHE_FILE = "detalhes_midia.json"

    private val memoria = HashMap<String, DetalhesMidia>()
    private var disco: JSONObject? = null
    private var discoFile: File? = null

    @Synchronized
    fun obter(ctx: Context, midia: Midia): DetalhesMidia? {
        val alvo = extrairAlvo(midia) ?: return null
        val chave = "${alvo.acao}|${alvo.id}"
        memoria[chave]?.let { return it }
        lerDisco(ctx)?.optJSONObject(chave)?.let { json ->
            val detalhes = deJson(json)
            memoria[chave] = detalhes
            return detalhes
        }

        val detalhes = runCatching { buscar(alvo) }.getOrElse {
            Log.w(TAG, "Falha ao buscar detalhes de ${midia.titulo}: ${it.javaClass.simpleName}")
            return null
        } ?: return null

        memoria[chave] = detalhes
        gravarDisco(ctx, chave, detalhes)
        return detalhes
    }

    private data class Alvo(
        val base: String,
        val usuario: String,
        val senha: String,
        val acao: String,
        val id: String
    )

    private fun extrairAlvo(midia: Midia): Alvo? {
        val url = midia.url ?: midia.episodios.firstOrNull()?.url ?: return null
        val uri = Uri.parse(url)
        val partes = uri.pathSegments
        if (partes.size < 4) return null
        val base = "${uri.scheme}://${uri.host}${if (uri.port > 0) ":${uri.port}" else ""}"
        val acao = when (partes[0]) {
            "movie" -> "get_vod_info"
            "series" -> "get_series_info"
            else -> return null
        }
        val id = partes[3].substringBeforeLast('.')
        if (id.isEmpty()) return null
        return Alvo(base, partes[1], partes[2], acao, id)
    }

    private fun buscar(alvo: Alvo): DetalhesMidia? {
        val paramId = if (alvo.acao == "get_vod_info") "vod_id" else "series_id"
        val api = "${alvo.base}/player_api.php" +
            "?username=${URLEncoder.encode(alvo.usuario, "UTF-8")}" +
            "&password=${URLEncoder.encode(alvo.senha, "UTF-8")}" +
            "&action=${alvo.acao}&$paramId=${URLEncoder.encode(alvo.id, "UTF-8")}"

        val conn = abrirConexao(api)
        try {
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            val json = streamResposta(conn).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val info = JSONObject(json).optJSONObject("info") ?: return null
            return deInfo(info)
        } finally {
            conn.disconnect()
        }
    }

    private fun deInfo(info: JSONObject): DetalhesMidia {
        fun texto(vararg chaves: String): String? {
            for (chave in chaves) {
                val valor = info.optString(chave).trim()
                if (valor.isNotEmpty() && !valor.equals("null", true)) return valor
            }
            return null
        }

        val backdrop = when (val bp = info.opt("backdrop_path")) {
            is JSONArray -> (0 until bp.length()).firstNotNullOfOrNull { i ->
                bp.optString(i).takeIf { it.isNotBlank() }
            }
            is String -> bp.takeIf { it.isNotBlank() }
            else -> null
        }

        val ano = texto("releaseDate", "releasedate", "year")
            ?.take(4)
        val duracao = texto("duration", "episode_run_time")?.let { dur ->
            dur.toIntOrNull()?.let { segs -> "${segs / 60} min" } ?: dur
        }

        return DetalhesMidia(
            sinopse = texto("plot", "description"),
            elenco = texto("cast", "actors"),
            diretor = texto("director"),
            genero = texto("genre"),
            ano = ano,
            duracao = duracao,
            nota = texto("rating_5based", "rating"),
            backdrop = backdrop,
            poster = texto("cover_big", "movie_image", "cover")
        )
    }

    private fun deJson(json: JSONObject): DetalhesMidia = DetalhesMidia(
        sinopse = json.optString("sinopse").ifEmpty { null },
        elenco = json.optString("elenco").ifEmpty { null },
        diretor = json.optString("diretor").ifEmpty { null },
        genero = json.optString("genero").ifEmpty { null },
        ano = json.optString("ano").ifEmpty { null },
        duracao = json.optString("duracao").ifEmpty { null },
        nota = json.optString("nota").ifEmpty { null },
        backdrop = json.optString("backdrop").ifEmpty { null },
        poster = json.optString("poster").ifEmpty { null }
    )

    private fun paraJson(d: DetalhesMidia): JSONObject = JSONObject().apply {
        d.sinopse?.let { put("sinopse", it) }
        d.elenco?.let { put("elenco", it) }
        d.diretor?.let { put("diretor", it) }
        d.genero?.let { put("genero", it) }
        d.ano?.let { put("ano", it) }
        d.duracao?.let { put("duracao", it) }
        d.nota?.let { put("nota", it) }
        d.backdrop?.let { put("backdrop", it) }
        d.poster?.let { put("poster", it) }
    }

    private fun lerDisco(ctx: Context): JSONObject? {
        disco?.let { return it }
        discoFile = File(ctx.filesDir, CACHE_FILE)
        disco = runCatching {
            JSONObject(discoFile!!.readText(Charsets.UTF_8))
        }.getOrElse { JSONObject() }
        return disco
    }

    private fun gravarDisco(ctx: Context, chave: String, detalhes: DetalhesMidia) {
        val json = lerDisco(ctx) ?: return
        json.put(chave, paraJson(detalhes))
        runCatching { discoFile?.writeText(json.toString(), Charsets.UTF_8) }
    }

    private fun abrirConexao(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "CentralTV-Android")
            setRequestProperty("Accept-Encoding", "gzip")
        }

    private fun streamResposta(conn: HttpURLConnection): InputStream {
        val stream = conn.inputStream
        val encoding = conn.getHeaderField("Content-Encoding").orEmpty()
        return if (encoding.contains("gzip", true)) GZIPInputStream(stream) else stream
    }
}
