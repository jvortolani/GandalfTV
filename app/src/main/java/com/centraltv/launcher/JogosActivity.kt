package com.centraltv.launcher

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import kotlin.concurrent.thread

data class Console(
    val pasta: String,
    val nome: String,
    val core: String,
    val extensoes: Set<String>
)

data class Jogo(
    val titulo: String,
    val arquivo: File,
    val console: Console
)

class JogosActivity : AppCompatActivity() {

    private lateinit var consoleTabs: RecyclerView
    private lateinit var gameList: RecyclerView
    private lateinit var status: TextView
    private var jogosPorConsole: Map<Console, List<Jogo>> = emptyMap()
    private var consoleAtual: Console? = null

    private val consoles = listOf(
        Console("snes", "Super Nintendo", "snes9x2005_plus_libretro_android.so",
            setOf("smc", "sfc", "fig", "swc", "zip")),
        Console("megadrive", "Mega Drive", "genesis_plus_gx_libretro_android.so",
            setOf("md", "gen", "smd", "bin", "zip")),
        Console("nes", "Nintendinho", "fceumm_libretro_android.so",
            setOf("nes", "fds", "unf", "unif", "zip")),
        Console("gb", "Game Boy", "gambatte_libretro_android.so",
            setOf("gb", "dmg", "zip")),
        Console("gbc", "GB Color", "gambatte_libretro_android.so",
            setOf("gbc", "cgb", "zip")),
        Console("gba", "GBA", "gpsp_libretro_android.so", setOf("gba", "agb", "zip")),
        Console("ps1", "PlayStation", "pcsx_rearmed_libretro_android.so",
            setOf("cue", "chd", "pbp", "iso", "img", "mdf", "pbi")),
        Console("arcade", "Arcade", "mame2003_plus_libretro_android.so", setOf("zip", "7z")),
        Console("atari2600", "Atari 2600", "stella2014_libretro_android.so", setOf("a26"))
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_jogos)

        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        consoleTabs = findViewById(R.id.consoleTabs)
        gameList = findViewById(R.id.gameList)
        status = findViewById(R.id.statusJogos)

        consoleTabs.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        consoleTabs.setHasFixedSize(true)
        consoleTabs.itemAnimator = null
        gameList.layoutManager = ChannelListView.LayoutManagerCanais(this)
        gameList.setHasFixedSize(true)
        gameList.itemAnimator = null
        gameList.setItemViewCacheSize(25)

        consoleTabs.adapter = CategoriesAdapter(consoles.map { it.nome }) { nome ->
            selecionarConsole(consoles.first { it.nome == nome })
            true
        }
    }

    override fun onResume() {
        super.onResume()
        carregarJogos()
    }

    private fun carregarJogos() {
        if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), 1)
            return
        }
        status.visibility = View.VISIBLE
        status.setText(R.string.jogos_carregando)
        thread {
            val raiz = File(Environment.getExternalStorageDirectory(), "ROMs")
            val mapa = consoles.associateWith { c ->
                File(raiz, c.pasta).listFiles()
                    ?.filter { it.isFile && it.extension.lowercase() in c.extensoes }
                    ?.map { Jogo(limparTitulo(it.nameWithoutExtension), it, c) }
                    ?.sortedBy { it.titulo.lowercase() }
                    .orEmpty()
            }
            runOnUiThread {
                jogosPorConsole = mapa
                selecionarConsole(consoleAtual ?: consoles.first())
                status.visibility = View.GONE
            }
        }
    }

    private fun selecionarConsole(console: Console) {
        consoleAtual = console
        val jogos = jogosPorConsole[console].orEmpty()
        gameList.adapter = JogosAdapter(jogos) { jogar(it) }
        status.visibility = if (jogos.isEmpty()) View.VISIBLE else View.GONE
        if (jogos.isEmpty()) {
            status.text = getString(R.string.jogos_vazio, console.pasta)
        }
    }

    private fun jogar(jogo: Jogo) {
        val pkg = "com.retroarch.ra32"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setClassName(pkg, "com.retroarch.browser.retroactivity.RetroActivityFuture")
            putExtra("ROM", jogo.arquivo.absolutePath)
            putExtra("LIBRETRO", "/data/data/$pkg/cores/${jogo.console.core}")
            putExtra("CONFIGFILE", "/data/data/$pkg/retroarch.cfg")
        }
        runCatching { startActivity(intent) }.onFailure {
            Toast.makeText(this, R.string.retroarch_ausente, Toast.LENGTH_LONG).show()
        }
    }

    private fun limparTitulo(nome: String): String =
        nome.replace(Regex("\\s*[(\\[].*?[)\\]]"), "")
            .replace('_', ' ')
            .trim()

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            carregarJogos()
        } else {
            status.visibility = View.VISIBLE
            status.setText(R.string.jogos_sem_permissao)
        }
    }
}
