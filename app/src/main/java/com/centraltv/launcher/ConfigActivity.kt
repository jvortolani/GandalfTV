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
    private lateinit var prefsList: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_config)

        fontesList = findViewById(R.id.fontesList)
        fontesList.layoutManager = LinearLayoutManager(this)
        prefsList = findViewById(R.id.prefsList)
        prefsList.layoutManager = LinearLayoutManager(this)

        findViewById<View>(R.id.btnAdicionarFonte).setOnClickListener { dialogNovaFonte() }
        findViewById<View>(R.id.btnSenhaAdulto).setOnClickListener { dialogSenhaAdulto() }
        findViewById<View>(R.id.btnAtualizar).setOnClickListener {
            UpdateChecker.verificar(this, forcar = true)
        }
        findViewById<View>(R.id.btnConfigSistema).setOnClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }

        carregarFontes()
        carregarPrefs()
    }

    override fun onResume() {
        super.onResume()
        carregarFontes()
        carregarPrefs()
    }

    private fun carregarFontes() {
        val fontes = FonteStore.listar(this)
        findViewById<TextView>(R.id.fonteAtivaInfo).text =
            getString(R.string.fonte_ativa_info, fontes.first { it.ativa }.nome)
        fontesList.adapter = FontesAdapter(fontes) { fonte -> dialogAcoes(fonte) }
    }

    private fun <T> escolher(
        tituloRes: Int,
        opcoes: List<Pair<T, String>>,
        valorAtual: T,
        aoEscolher: (T) -> Unit
    ) {
        val rotulos = opcoes.map { it.second }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(tituloRes)
            .setSingleChoiceItems(
                rotulos,
                opcoes.indexOfFirst { it.first == valorAtual }
            ) { dialog, pos ->
                aoEscolher(opcoes[pos].first)
                carregarPrefs()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun carregarPrefs() {
        val tamanhos = listOf(
            PlayerPrefs.TAM_PEQUENA to getString(R.string.tam_pequena),
            PlayerPrefs.TAM_MEDIA to getString(R.string.tam_media),
            PlayerPrefs.TAM_GRANDE to getString(R.string.tam_grande)
        )
        val cores = listOf(
            PlayerPrefs.COR_BRANCA to getString(R.string.cor_branca),
            PlayerPrefs.COR_AMARELA to getString(R.string.cor_amarela)
        )
        val fundos = listOf(
            PlayerPrefs.FUNDO_TRANSPARENTE to getString(R.string.fundo_transparente),
            PlayerPrefs.FUNDO_FAIXA to getString(R.string.fundo_faixa)
        )
        val posicoes = listOf(
            PlayerPrefs.POS_BAIXO to getString(R.string.pos_baixo),
            PlayerPrefs.POS_MEDIO to getString(R.string.pos_medio),
            PlayerPrefs.POS_ALTO to getString(R.string.pos_alto)
        )
        val proporcoes = listOf(
            PlayerPrefs.PROPORCOES[0] to getString(R.string.player_ajustar),
            PlayerPrefs.PROPORCOES[1] to getString(R.string.player_preencher),
            PlayerPrefs.PROPORCOES[2] to getString(R.string.player_zoom)
        )

        fun rotulo(opcoes: List<Pair<Int, String>>, atual: Int): String =
            opcoes.firstOrNull { it.first == atual }?.second
                ?: getString(R.string.pref_automatico)

        val itens = listOf(
            PrefItem(
                R.string.pref_audio,
                { PlayerPrefs.descricaoIdioma(this, PlayerPrefs.audio(this)) }
            ) {
                escolher(
                    R.string.pref_audio,
                    PlayerPrefs.IDIOMAS_AUDIO.map {
                        it to PlayerPrefs.descricaoIdioma(this, it)
                    },
                    PlayerPrefs.audio(this)
                ) { PlayerPrefs.setAudio(this, it) }
            },
            PrefItem(
                R.string.pref_legendas,
                { PlayerPrefs.descricaoIdioma(this, PlayerPrefs.legenda(this)) }
            ) {
                escolher(
                    R.string.pref_legendas,
                    PlayerPrefs.IDIOMAS_LEGENDA.map {
                        it to PlayerPrefs.descricaoIdioma(this, it)
                    },
                    PlayerPrefs.legenda(this)
                ) { PlayerPrefs.setLegenda(this, it) }
            },
            PrefItem(
                R.string.pref_velocidade,
                { "${PlayerPrefs.velocidade(this)}×" }
            ) {
                escolher(
                    R.string.pref_velocidade,
                    PlayerPrefs.VELOCIDADES.map { it to "${it}×" },
                    PlayerPrefs.velocidade(this)
                ) { PlayerPrefs.setVelocidade(this, it) }
            },
            PrefItem(
                R.string.pref_proporcao,
                { rotulo(proporcoes, PlayerPrefs.proporcao(this)) }
            ) {
                escolher(
                    R.string.pref_proporcao,
                    proporcoes,
                    PlayerPrefs.proporcao(this)
                ) { PlayerPrefs.setProporcao(this, it) }
            },
            PrefItem(
                R.string.pref_perguntar,
                {
                    getString(
                        if (PlayerPrefs.perguntarTrilhas(this)) R.string.pref_sim
                        else R.string.pref_nao
                    )
                }
            ) {
                PlayerPrefs.setPerguntarTrilhas(this, !PlayerPrefs.perguntarTrilhas(this))
                carregarPrefs()
            },
            PrefItem(
                R.string.pref_leg_tamanho,
                { rotulo(tamanhos, PlayerPrefs.legendaTamanho(this)) }
            ) {
                escolher(
                    R.string.pref_leg_tamanho,
                    tamanhos,
                    PlayerPrefs.legendaTamanho(this)
                ) { PlayerPrefs.setLegendaTamanho(this, it) }
            },
            PrefItem(
                R.string.pref_leg_cor,
                { rotulo(cores, PlayerPrefs.legendaCor(this)) }
            ) {
                escolher(
                    R.string.pref_leg_cor,
                    cores,
                    PlayerPrefs.legendaCor(this)
                ) { PlayerPrefs.setLegendaCor(this, it) }
            },
            PrefItem(
                R.string.pref_leg_fundo,
                { rotulo(fundos, PlayerPrefs.legendaFundo(this)) }
            ) {
                escolher(
                    R.string.pref_leg_fundo,
                    fundos,
                    PlayerPrefs.legendaFundo(this)
                ) { PlayerPrefs.setLegendaFundo(this, it) }
            },
            PrefItem(
                R.string.pref_leg_posicao,
                { rotulo(posicoes, PlayerPrefs.legendaPosicao(this)) }
            ) {
                escolher(
                    R.string.pref_leg_posicao,
                    posicoes,
                    PlayerPrefs.legendaPosicao(this)
                ) { PlayerPrefs.setLegendaPosicao(this, it) }
            },
            PrefItem(
                R.string.pref_relay_server,
                {
                    getString(
                        if (RelayConfig.servidorOn(this)) R.string.pref_sim
                        else R.string.pref_nao
                    )
                }
            ) {
                val on = !RelayConfig.servidorOn(this)
                RelayConfig.setServidorOn(this, on)
                if (on) RelayServer.iniciar()
                carregarPrefs()
            },
            PrefItem(
                R.string.pref_relay_ip,
                { RelayConfig.ip(this).ifEmpty { getString(R.string.pref_desativado) } }
            ) {
                dialogRelayIp()
            }
        )
        prefsList.adapter = PrefsAdapter(itens)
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

    private fun dialogRelayIp() {
        val input = EditText(this).apply {
            hint = getString(R.string.relay_ip_hint)
            setSingleLine()
            setText(RelayConfig.ip(this@ConfigActivity))
            setSelection(text.length)
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }
        layout.addView(input)

        AlertDialog.Builder(this)
            .setTitle(R.string.relay_ip_titulo)
            .setView(layout)
            .setPositiveButton(R.string.salvar) { _, _ ->
                RelayConfig.setIp(this, input.text.toString())
                carregarPrefs()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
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
