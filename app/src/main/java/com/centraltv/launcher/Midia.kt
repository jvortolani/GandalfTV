package com.centraltv.launcher

data class Episodio(
    val rotulo: String,
    val url: String
)

enum class TipoMidia { FILME, SERIE }

data class Midia(
    val titulo: String,
    val categoria: String,
    val capa: String?,
    val tipo: TipoMidia,
    val url: String?,
    var episodios: List<Episodio> = emptyList()
) {
    val tituloNormalizado: String
        by lazy(LazyThreadSafetyMode.NONE) { M3uParser.normalizar(titulo) }
}

object MidiaCategorias {

    val ordem = listOf(
        "Lançamentos", "Netflix", "Prime Video", "Globoplay", "Disney+", "Max",
        "Paramount+", "Star+", "Apple TV+", "Discovery+", "DirecTV", "SBT",
        "Crunchyroll", "Funimation Now", "AMC+", "Lionsgate", "Claro Vídeo",
        "PlutoTV", "Brasil Paralelo", "Outras produtoras",
        "Novelas", "Turcas", "Mexicanas", "Doramas", "Indianas", "Portuguesas",
        "Animação", "Infantis", "Ação", "Aventura", "Comédia", "Crime",
        "Documentários", "Drama", "Dramas curtos", "Família", "Fantasia",
        "Faroeste", "Ficção", "Guerra", "Legendados", "Nacionais", "Natalino",
        "Religiosos", "Romance", "Suspense", "Terror", "Cinema", "Reels/Shorts",
        "4K", "Oscar 2024", "Oscar 2025", "Outras produtoras", "Outros"
    )

    fun categoria(group: String): String {
        val bruto = group.split(';', ',').firstOrNull()?.trim().orEmpty()
        return categoriaNormalizada(M3uParser.normalizar(bruto))
    }

    fun categoriaNormalizada(normalizado: String): String {
        val chave = normalizado
            .removePrefix("filmes")
            .removePrefix("series")
            .trim()
        if (chave.isEmpty()) return "Outros"

        return when (chave) {
            "lancamentos" -> "Lançamentos"
            "amazon prime video", "prime video" -> "Prime Video"
            "globoplay" -> "Globoplay"
            "disney plus", "disney" -> "Disney+"
            "paramount" -> "Paramount+"
            "star plus" -> "Star+"
            "apple tv plus" -> "Apple TV+"
            "discovery plus" -> "Discovery+"
            "directv" -> "DirecTV"
            "sbt" -> "SBT"
            "plutotv" -> "PlutoTV"
            "amc plus" -> "AMC+"
            "funimation now" -> "Funimation Now"
            "claro video" -> "Claro Vídeo"
            "brasil paralelo" -> "Brasil Paralelo"
            "outras produtoras" -> "Outras produtoras"
            "dorama" -> "Doramas"
            "animacao" -> "Animação"
            "acao" -> "Ação"
            "aventura" -> "Aventura"
            "comedia" -> "Comédia"
            "documentarios", "docu" -> "Documentários"
            "dramas curtos" -> "Dramas curtos"
            "familia" -> "Família"
            "fantasia" -> "Fantasia"
            "faroeste" -> "Faroeste"
            "ficcao" -> "Ficção"
            "guerra" -> "Guerra"
            "legendados" -> "Legendados"
            "nacionais" -> "Nacionais"
            "natalino" -> "Natalino"
            "religiosos" -> "Religiosos"
            "romance" -> "Romance"
            "suspense" -> "Suspense"
            "terror" -> "Terror"
            "reels shorts" -> "Reels/Shorts"
            "4k", "4k uhd" -> "4K"
            "oscar 2024" -> "Oscar 2024"
            "oscar 2025" -> "Oscar 2025"
            else -> chave.split(' ')
                .joinToString(" ") { palavra ->
                    if (palavra.all { it.isDigit() } || palavra.length <= 2) {
                        palavra.uppercase()
                    } else {
                        palavra.replaceFirstChar { it.uppercase() }
                    }
                }
        }
    }
}
