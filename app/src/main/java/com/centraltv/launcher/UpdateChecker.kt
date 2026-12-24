package com.centraltv.launcher

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object UpdateChecker {

    private val MANIFEST_URL =
        "https://raw.githubusercontent.com/jvortolani/GandalfTV/main/" +
            BuildConfig.UPDATE_MANIFEST
    private const val PREFS = "app_updates"
    private const val KEY_LAST_CHECK = "last_check"
    private const val INTERVALO = 6 * 60 * 60 * 1000L

    data class Info(
        val versionCode: Int,
        val versionName: String,
        val apkUrl: String,
        val sha256: String,
        val size: Long,
        val notes: String
    )

    fun verificar(activity: Activity, forcar: Boolean = false) {
        val prefs = activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE)
        val agora = System.currentTimeMillis()
        if (!forcar && agora - prefs.getLong(KEY_LAST_CHECK, 0) < INTERVALO) return
        prefs.edit().putLong(KEY_LAST_CHECK, agora).apply()

        Thread {
            val info = runCatching { lerManifesto() }.getOrNull()
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyedCompat()) return@runOnUiThread
                when {
                    info != null && info.versionCode > versaoAtual(activity) -> {
                        dialogAtualizacao(activity, info)
                    }
                    forcar && info == null -> {
                        Toast.makeText(activity, R.string.atualizacao_erro, Toast.LENGTH_LONG).show()
                    }
                    forcar -> {
                        Toast.makeText(activity, R.string.sem_atualizacao, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }.start()
    }

    private fun dialogAtualizacao(activity: Activity, info: Info) {
        val mensagem = buildString {
            append(activity.getString(R.string.atualizacao_mensagem, info.versionName))
            if (info.notes.isNotBlank()) append("\n\n").append(info.notes)
        }
        AlertDialog.Builder(activity)
            .setTitle(R.string.atualizacao_disponivel)
            .setMessage(mensagem)
            .setPositiveButton(R.string.atualizar_agora) { _, _ -> baixarEInstalar(activity, info) }
            .setNegativeButton(R.string.depois, null)
            .show()
    }

    private fun baixarEInstalar(activity: Activity, info: Info) {
        val progress = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val texto = TextView(activity).apply {
            setText(R.string.atualizacao_baixando)
        }
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
            addView(texto)
            addView(progress)
        }
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.atualizacao_disponivel)
            .setView(layout)
            .setCancelable(false)
            .create()
        dialog.show()

        Thread {
            val resultado = runCatching {
                val dir = File(activity.filesDir, "updates").apply { mkdirs() }
                val apk = File(dir, "GandalfTV-update.apk")
                if (apk.exists()) apk.delete()
                baixar(info, apk) { porcentagem, baixados, total ->
                    activity.runOnUiThread {
                        progress.progress = porcentagem
                        texto.text = activity.getString(
                            R.string.atualizacao_progresso,
                            porcentagem,
                            baixados / 1024 / 1024,
                            total / 1024 / 1024
                        )
                    }
                }
                validar(info, apk)
                apk
            }
            activity.runOnUiThread {
                dialog.dismiss()
                resultado.onSuccess { instalarApk(activity, it) }
                    .onFailure {
                        Toast.makeText(activity, R.string.atualizacao_erro, Toast.LENGTH_LONG).show()
                    }
            }
        }.start()
    }

    private fun baixar(
        info: Info,
        destino: File,
        progresso: (porcentagem: Int, baixados: Long, total: Long) -> Unit
    ) {
        val conn = conectar(info.apkUrl)
        try {
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.size
            conn.inputStream.use { input ->
                destino.outputStream().use { output ->
                    val buffer = ByteArray(128 * 1024)
                    var baixados = 0L
                    var ultimoProgresso = -1
                    while (true) {
                        val lido = input.read(buffer)
                        if (lido < 0) break
                        output.write(buffer, 0, lido)
                        baixados += lido
                        val porcentagem = if (total > 0) {
                            ((baixados * 100) / total).toInt().coerceIn(0, 100)
                        } else 0
                        if (porcentagem != ultimoProgresso) {
                            ultimoProgresso = porcentagem
                            progresso(porcentagem, baixados, total)
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun validar(info: Info, apk: File) {
        if (info.size > 0 && apk.length() != info.size) {
            apk.delete()
            throw IOException("Tamanho do APK diferente")
        }
        if (info.sha256.isNotBlank() && !sha256(apk).equals(info.sha256, true)) {
            apk.delete()
            throw IOException("SHA-256 do APK diferente")
        }
    }

    private fun instalarApk(activity: Activity, apk: File) {
        if (Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) {
            activity.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${activity.packageName}")
                )
            )
            return
        }
        val uri = if (Build.VERSION.SDK_INT >= 24) {
            FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", apk)
        } else {
            Uri.fromFile(apk)
        }
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        activity.startActivity(intent)
    }

    private fun lerManifesto(): Info {
        val conn = conectar(MANIFEST_URL)
        try {
            val json = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val obj = JSONObject(json)
            val info = Info(
                versionCode = obj.getInt("versionCode"),
                versionName = obj.getString("versionName"),
                apkUrl = obj.getString("apkUrl"),
                sha256 = obj.optString("sha256"),
                size = obj.optLong("size"),
                notes = obj.optString("notes")
            )
            if (!info.apkUrl.startsWith("https://github.com/jvortolani/GandalfTV/releases/")) {
                throw IOException("URL de atualização inválida")
            }
            return info
        } finally {
            conn.disconnect()
        }
    }

    private fun conectar(url: String): HttpURLConnection {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 120000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "GandalfTV-Android")
        }
        if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
        return conn
    }

    private fun versaoAtual(activity: Activity): Long {
        val info = activity.packageManager.getPackageInfo(activity.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val lido = input.read(buffer)
                if (lido < 0) break
                digest.update(buffer, 0, lido)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun Activity.isDestroyedCompat(): Boolean =
        Build.VERSION.SDK_INT >= 17 && isDestroyed
}
