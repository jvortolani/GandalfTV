package com.centraltv.launcher

import android.content.Intent
import android.content.pm.ResolveInfo
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var appGrid: RecyclerView
    private val spanCount = 5
    private val lite = BuildConfig.FLAVOR == "lite"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        appGrid = findViewById(R.id.appGrid)
        setupSidebar()
        if (!lite) {
            loadApps()
        } else {
            findViewById<View>(R.id.tileJogos).visibility = View.GONE
            appGrid.visibility = View.GONE
        }
        animarSplash()
        if (RelayConfig.servidorOn(this)) RelayServer.iniciar()
        UpdateChecker.verificar(this)
    }

    override fun onResume() {
        super.onResume()
        if (!lite) loadApps()
    }

    private fun animarSplash() {
        val overlay = findViewById<View>(R.id.splashOverlay)
        val logo = findViewById<ImageView>(R.id.splashLogo)
        logo.scaleX = 0.88f
        logo.scaleY = 0.88f
        logo.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(750)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction {
                overlay.postDelayed({
                    overlay.animate()
                        .alpha(0f)
                        .setDuration(400)
                        .withEndAction { overlay.visibility = View.GONE }
                        .start()
                }, 950)
            }
            .start()
    }

    private fun setupSidebar() {
        findViewById<View>(R.id.tileTv).setOnClickListener {
            startActivity(Intent(this, TvActivity::class.java))
        }
        findViewById<View>(R.id.tileFilmes).setOnClickListener {
            startActivity(Intent(this, FilmesSeriesActivity::class.java))
        }
        findViewById<View>(R.id.tileJogos).setOnClickListener {
            startActivity(Intent(this, JogosActivity::class.java))
        }
        findViewById<View>(R.id.tileConfig).setOnClickListener {
            startActivity(Intent(this, ConfigActivity::class.java))
        }
    }

    private fun emBreve() {
        Toast.makeText(this, R.string.em_breve, Toast.LENGTH_SHORT).show()
    }

    private fun categoryOf(info: ResolveInfo): String {
        val pkg = info.activityInfo.packageName.lowercase()
        val label = info.loadLabel(packageManager).toString().lowercase()
        return when {
            listOf("retroarch", "emulador", "emulator", "dolphin", "ppsspp",
                "epsxe", "myboy", "my boy", "drastic", "mupen", "snes", "gba",
                "game", "jogo")
                .any { label.contains(it) || pkg.contains(it.replace(" ", "")) } -> "Jogos"
            listOf("netflix", "youtube", "music", "música", "media center", "video", "spotify", "twitch")
                .any { label.contains(it) || pkg.contains(it.replace(" ", "")) } -> "Entretenimento"
            listOf("configura", "explorer", "download", "installer", "calculadora", "dns",
                "wifidisplay", "miracast", "allapp", "launcher", "clean")
                .any { label.contains(it) || pkg.contains(it) } -> "Ferramentas do sistema"
            else -> "Aplicativos"
        }
    }

    private fun loadApps() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }

        val grouped = apps.groupBy { categoryOf(it) }
        val rows = mutableListOf<Row>()
        for (section in listOf("Entretenimento", "Jogos", "Aplicativos", "Ferramentas do sistema")) {
            grouped[section]?.let { list ->
                rows.add(Row.Section(section))
                list.forEach { rows.add(Row.App(it)) }
            }
        }

        val layoutManager = GridLayoutManager(this, spanCount)
        layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int) =
                if (rows[position] is Row.Section) spanCount else 1
        }
        appGrid.layoutManager = layoutManager
        appGrid.adapter = AppsAdapter(rows, pm) { info ->
            pm.getLaunchIntentForPackage(info.activityInfo.packageName)?.let { startActivity(it) }
        }
    }

    @Deprecated("Launcher não deve fechar com o botão voltar")
    override fun onBackPressed() {
        // Home não fecha
    }
}
