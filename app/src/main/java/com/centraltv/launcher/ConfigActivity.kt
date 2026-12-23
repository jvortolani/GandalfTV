package com.centraltv.launcher

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class ConfigActivity : AppCompatActivity() {

    private lateinit var fontesList: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_config)

        fontesList = findViewById(R.id.fontesList)
        fontesList.layoutManager = LinearLayoutManager(this)

        findViewById<View>(R.id.btnAdicionarFonte).setOnClickListener { dialogNovaFonte() }
        findViewById<View>(R.id.btnSenhaAdulto).setOnClickListener { dialogSenhaAdulto() }
        findViewById<View>(R.id.btnAtualizar).setOnClickListener {
            UpdateChecker.verificar(this, forcar = true)
        }
        findViewById<View>(R.id.btnConfigSistema).setOnClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }

        carregarFontes()
    }

    override fun onResume() {
        super.onResume()
        carregarFontes()
    }

    private fun carregarFontes() {
        val fontes = FonteStore.listar(this)
        findViewById<TextView>(R.id.fonteAtivaInfo).text =
            getString(R.string.fonte_ativa_info, fontes.first { it.ativa }.nome)
        fontesList.adapter = FontesAdapter(fontes) { fonte -> dialogAcoes(fonte) }
    }

    private fun inputPin(hintRes: Int): EditText = EditText(this).apply {
        hint = getString(hintRes)
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        filters = arrayOf(InputFilter.LengthFilter(4))
        setSingleLine()
    }

    private fun dialogSenhaAdulto() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }
        val inputAtual = inputPin(R.string.senha_atual_hint)
        val inputNova = inputPin(R.string.senha_nova_hint)
        val inputConfirmar = inputPin(R.string.senha_confirmar_hint)
        layout.addView(inputAtual)
        layout.addView(inputNova)
        layout.addView(inputConfirmar)

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.senha_adulto)
            .setView(layout)
            .setPositiveButton(R.string.salvar, null)
            .setNegativeButton(R.string.cancelar, null)
            .create()

        dialog.setOnShowListener {
            inputAtual.requestFocus()
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val atual = inputAtual.text.toString()
                val nova = inputNova.text.toString()
                val confirmar = inputConfirmar.text.toString()
                when {
                    !ParentalControl.pinCorreto(this, atual) -> {
                        inputAtual.error = getString(R.string.pin_incorreto)
                    }
                    !ParentalControl.pinValido(nova) -> {
                        inputNova.error = getString(R.string.senha_invalida)
                    }
                    nova != confirmar -> {
                        inputConfirmar.error = getString(R.string.senha_nao_confere)
                    }
                    else -> {
                        ParentalControl.alterarPin(this, nova)
                        Toast.makeText(this, R.string.senha_alterada, Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }
                }
            }
        }
        dialog.show()
    }

    private fun dialogNovaFonte() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }
        val inputNome = EditText(this).apply {
            hint = getString(R.string.fonte_nome_hint)
            setSingleLine()
        }
        val inputUrl = EditText(this).apply {
            hint = getString(R.string.fonte_url_hint)
            setSingleLine()
        }
        layout.addView(inputNome)
        layout.addView(inputUrl)

        AlertDialog.Builder(this)
            .setTitle(R.string.adicionar_fonte)
            .setView(layout)
            .setPositiveButton(R.string.salvar) { _, _ ->
                val url = inputUrl.text.toString().trim()
                val nome = inputNome.text.toString().trim()
                    .ifEmpty { "Fonte ${FonteStore.listar(this).size + 1}" }
                if (url.isNotEmpty()) {
                    FonteStore.adicionar(this, nome, url)
                    carregarFontes()
                }
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun dialogAcoes(fonte: Fonte) {
        val opcoes = if (fonte.ativa)
            arrayOf(getString(R.string.remover_fonte))
        else
            arrayOf(getString(R.string.ativar_fonte), getString(R.string.remover_fonte))

        AlertDialog.Builder(this)
            .setTitle(fonte.nome)
            .setItems(opcoes) { _, qual ->
                val acao = opcoes[qual]
                when {
                    acao == getString(R.string.ativar_fonte) -> FonteStore.ativar(this, fonte.id)
                    acao == getString(R.string.remover_fonte) -> {
                        if (fonte.id == "padrao" || FonteStore.listar(this).size <= 1) {
                            // Mantém sempre ao menos uma fonte
                        } else {
                            FonteStore.remover(this, fonte.id)
                        }
                    }
                }
                carregarFontes()
            }
            .show()
    }
}
