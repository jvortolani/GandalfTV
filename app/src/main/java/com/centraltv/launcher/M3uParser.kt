package com.centraltv.launcher

import java.io.BufferedReader
import java.text.Normalizer

data class Channel(
    val name: String,
    val group: String,
    val logo: String?,
    val url: String
) {
    val nomeNormalizado: String
        by lazy(LazyThreadSafetyMode.NONE) { M3uParser.normalizar(name) }
    val categoria: String
        by lazy(LazyThreadSafetyMode.NONE) { M3uParser.categoriaPt(group) }
}

data class ChannelMetadata(
    val name: String,
    val group: String,
    val logo: String?
)

object M3uParser {

    val ordemCategorias = listOf(
        "Abertos",
        "Globo",
        "Record",
        "Band",
        "SBT",
        "RedeTV",
        "Variedades",
        "Internacionais",
        "Esportes",
        "Filmes e séries",
        "Documentários",
        "Infantil",
        "Notícias",
        "Música",
        "Religião",
        "4K",
        "24 horas",
        "Adulto",
        "Outros"
    )

    private val marcasRegex = Regex("\\p{Mn}+")
    private val simbolosRegex = Regex("[^a-z0-9+ ]+")
    private val espacosRegex = Regex("\\s+")

    fun normalizar(texto: String): String {
        val semAcentos = Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD)
        return semAcentos
            .replace(marcasRegex, "")
            .replace(simbolosRegex, " ")
            .replace(espacosRegex, " ")
            .trim()
    }

    fun categoriaPt(group: String): String {
        val primeira = group.split(';', ',').firstOrNull()?.trim().orEmpty()
        val bruto = normalizar(primeira)
        if (bruto.isEmpty() || bruto == "undefined" || bruto == "null") return "Outros"
        val chave = bruto
            .removePrefix("z canais")
            .removePrefix("canais")
            .trim()
        if (chave.isEmpty()) return "Variedades"

        return when {
            chave.contains("adulto") || chave.contains("xxx") ||
                chave.contains("+18") || chave.contains("18+") ||
                chave.contains("onlyfans") || chave.contains("porn") -> "Adulto"
            chave.contains("globo") -> "Globo"
            chave.contains("record") -> "Record"
            chave.contains("band") -> "Band"
            chave.contains("sbt") -> "SBT"
            chave.contains("redetv") -> "RedeTV"
            chave.contains("aberto") -> "Abertos"
            chave.contains("premiere") || chave.contains("esporte") ||
                chave.contains("sportv") || chave.contains("sports") ||
                chave.contains("espn") || chave.contains("ppv") ||
                chave.contains("nba") || chave.contains("nfl") ||
                chave.contains("ufc") || chave.contains("goat") ||
                chave.contains("prime video") || chave.contains("dazn") ||
                chave.contains("champions") || chave.contains("libertadores") ||
                chave.contains("serie b") -> "Esportes"
            chave.contains("filme") || chave.contains("serie") ||
                chave.contains("novela") || chave.contains("hbo") ||
                chave.contains("telecine") || chave.contains("cine") ||
                chave.contains("paramount") || chave.contains("disney") ||
                chave.contains("max") -> "Filmes e séries"
            chave.contains("documentario") || chave.contains("discovery") -> "Documentários"
            chave.contains("infantil") || chave.contains("kids") ||
                chave.contains("desenho") -> "Infantil"
            chave.contains("noticia") -> "Notícias"
            chave.contains("musica") -> "Música"
            chave.contains("religioso") -> "Religião"
            chave.contains("variedade") || chave.contains("pluto") ||
                chave.contains("reality") || chave.contains("youtube") ||
                chave.contains("relaxante") || chave.contains("globoplay") ||
                chave.contains("premium") -> "Variedades"
            chave.contains("usa") || chave.contains("mexico") ||
                chave.contains("colombia") || chave.contains("argentina") ||
                chave.contains("equador") || chave.contains("latino") -> "Internacionais"
            chave.contains("uhd") || chave.contains("4k") -> "4K"
            chave.contains("24h") || chave.contains("24 h") -> "24 horas"
            else -> "Outros"
        }
    }

    private fun atributo(line: String, chave: String): String? {
        val token = "$chave=\""
        val inicio = line.indexOf(token)
        if (inicio < 0) return null
        val valorInicio = inicio + token.length
        val fim = line.indexOf('"', valorInicio)
        return if (fim >= 0) line.substring(valorInicio, fim) else null
    }

    fun parseExtinf(line: String): ChannelMetadata =
        ChannelMetadata(
            name = line.substringAfterLast(",").trim(),
            group = atributo(line, "group-title").orEmpty(),
            logo = atributo(line, "tvg-logo")
        )

    fun parse(content: String): List<Channel> = parseLines(content.lineSequence())

    fun parse(reader: BufferedReader): List<Channel> = parseLines(reader.lineSequence())

    private fun parseLines(lines: Sequence<String>): List<Channel> {
        val channels = mutableListOf<Channel>()
        var metadata: ChannelMetadata? = null

        lines.map { it.trim() }.forEach { line ->
            when {
                line.startsWith("#EXTINF") -> metadata = parseExtinf(line)
                line.isNotEmpty() && !line.startsWith("#") -> {
                    metadata?.let {
                        channels.add(Channel(it.name, it.group, it.logo, line))
                        metadata = null
                    }
                }
            }
        }
        return channels
    }
}
