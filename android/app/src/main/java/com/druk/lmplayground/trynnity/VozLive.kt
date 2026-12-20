package com.druk.lmplayground.trynnity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

enum class EstadoLive { PARADO, OUVINDO, PENSANDO, FALANDO, PAUSADO }

/**
 * Motor do Modo Live: escuta pelo reconhecimento de voz do Android (pt-BR),
 * pergunta à IA (com a troca automática de provedor) e responde falando.
 * Depois de falar, volta a ouvir sozinho, até o usuário pausar.
 */
class VozLive(private val context: Context) {
    val estado = mutableStateOf(EstadoLive.PARADO)
    val parcial = mutableStateOf("")
    val aviso = mutableStateOf<String?>(null)
    /** Volume da voz captada (0..1), para o núcleo animado reagir. */
    val nivel = androidx.compose.runtime.mutableFloatStateOf(0f)

    private val principal = Handler(Looper.getMainLooper())
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var reconhecedor: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsPronto = false
    private var semEntendimentoSeguidos = 0
    private var pedido: Job? = null
    /** O que fazer quando terminar de falar (ex.: abrir o Spotify na rotina), em vez de voltar a ouvir. */
    private var aposFalar: (() -> Unit)? = null

    /** Fala a rotina (agenda, tempo, notícias) e, se tiver, abre a playlist no final. */
    fun executarRotina(id: Long) {
        val r = Rotinas.buscar(context, id) ?: return
        aviso.value = "Rotina: ${r.nome}"
        estado.value = EstadoLive.PENSANDO
        pedido = escopo.launch {
            var espera = 0
            while (!ttsPronto && espera < 40) { kotlinx.coroutines.delay(100); espera++ }
            val fala = Rotinas.montarFala(context, r)
            Rotinas.marcarExecutada(context, r)
            Atividades.registrar(context, TipoAtividade.ROTINA, "Executou a rotina ${r.nome}")
            HistoricoConversa.carregar(context)
            HistoricoConversa.itens += ItemConversa("assistant", fala, "rotina · ${r.nome}")
            HistoricoConversa.salvar(context)
            if (ItemRotina.SPOTIFY in r.itens) {
                aposFalar = {
                    estado.value = EstadoLive.PARADO
                    Rotinas.abrirSpotify(context, r.spotify)?.let { aviso.value = it }
                }
            }
            falar(fala)
        }
    }

    fun iniciar() {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            reconhecedor = SpeechRecognizer.createSpeechRecognizer(context).apply { setRecognitionListener(ouvinte) }
        } else {
            aviso.value = "Este celular não tem reconhecimento de voz disponível. Use o teclado."
        }
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.setLanguage(Locale("pt", "BR"))
                ttsPronto = true
            } else {
                aviso.value = "A voz do celular não está disponível. As respostas aparecem só em texto."
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                principal.post {
                    val acao = aposFalar
                    aposFalar = null
                    if (acao != null) acao()
                    else if (estado.value == EstadoLive.FALANDO) ouvir()
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                principal.post { if (estado.value == EstadoLive.FALANDO) ouvir() }
            }
        })
    }

    fun encerrar() {
        reconhecedor?.destroy(); reconhecedor = null
        tts?.stop(); tts?.shutdown(); tts = null
        escopo.cancel()
    }

    /** Botão do microfone: muda de acordo com o estado atual. */
    fun tocarMicrofone() {
        when (estado.value) {
            EstadoLive.PARADO, EstadoLive.PAUSADO -> { semEntendimentoSeguidos = 0; ouvir() }
            EstadoLive.OUVINDO -> { reconhecedor?.stopListening() }
            EstadoLive.FALANDO -> { tts?.stop(); aposFalar = null; ouvir() }
            EstadoLive.PENSANDO -> {
                pedido?.cancel()
                aviso.value = "Pedido cancelado. Pode falar de novo."
                ouvir()
            }
        }
    }

    fun pausar() {
        aposFalar = null
        pedido?.cancel()
        reconhecedor?.cancel()
        tts?.stop()
        parcial.value = ""
        estado.value = EstadoLive.PAUSADO
    }

    private fun ouvir() {
        val r = reconhecedor ?: run { estado.value = EstadoLive.PARADO; return }
        parcial.value = ""
        estado.value = EstadoLive.OUVINDO
        if (TrynnityConfig.vibrarAoOuvir.value) vibrar()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        r.startListening(intent)
    }

    private fun vibrar() {
        runCatching {
            @Suppress("DEPRECATION")
            val v = context.getSystemService(Vibrator::class.java)
            v?.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun responderTexto(pergunta: String) {
        HistoricoConversa.carregar(context)
        HistoricoConversa.itens += ItemConversa("user", pergunta)
        HistoricoConversa.salvar(context)
        aviso.value = null
        estado.value = EstadoLive.PENSANDO
        pedido = escopo.launch {
            val r = ClienteIa.responder(context, HistoricoConversa.paraIa())
            val resposta = r.texto
            if (resposta != null) {
                val rodape = r.rodape()
                HistoricoConversa.itens += ItemConversa("assistant", resposta, rodape)
                HistoricoConversa.salvar(context)
                falar(resposta)
            } else {
                val motivo = r.avisos.joinToString(" · ").ifBlank { "nenhum provedor respondeu" }
                HistoricoConversa.itens += ItemConversa(
                    "assistant",
                    "Não consegui responder agora ($motivo). Confira os provedores e o modelo local nas Configurações.",
                    semNuvem = true,
                )
                HistoricoConversa.salvar(context)
                falar("Não consegui responder agora. Confira as configurações de inteligência artificial.")
            }
        }
    }

    private fun falar(texto: String) {
        val t = tts
        if (t == null || !ttsPronto) {
            estado.value = EstadoLive.PARADO
            aposFalar?.invoke(); aposFalar = null
            return
        }
        estado.value = EstadoLive.FALANDO
        t.speak(textoParaFala(texto), TextToSpeech.QUEUE_FLUSH, null, "trynnity-" + System.currentTimeMillis())
    }

    private val ouvinte = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {
            nivel.floatValue = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
        }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let {
                parcial.value = it
            }
        }

        override fun onResults(results: Bundle?) {
            val texto = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
            parcial.value = ""
            if (texto.isBlank()) {
                semEntendimento()
            } else {
                semEntendimentoSeguidos = 0
                responderTexto(texto)
            }
        }

        override fun onError(error: Int) {
            parcial.value = ""
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> semEntendimento()
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    aviso.value = "Permita o uso do microfone para falar com a Trynnity."
                    estado.value = EstadoLive.PARADO
                }
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                    aviso.value = "O reconhecimento de voz precisa de internet ou do pacote de voz offline do Google."
                    estado.value = EstadoLive.PARADO
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    principal.postDelayed({ if (estado.value == EstadoLive.OUVINDO) ouvir() }, 600)
                }
                else -> {
                    if (estado.value == EstadoLive.OUVINDO) {
                        aviso.value = "Não consegui ouvir (erro $error). Toque no microfone para tentar de novo."
                        estado.value = EstadoLive.PARADO
                    }
                }
            }
        }
    }

    /** Silêncio ou nada entendido: tenta de novo uma vez, depois para e espera o toque. */
    private fun semEntendimento() {
        if (estado.value != EstadoLive.OUVINDO) return
        semEntendimentoSeguidos++
        if (semEntendimentoSeguidos < 2) {
            principal.postDelayed({ if (estado.value == EstadoLive.OUVINDO) ouvir() }, 300)
        } else {
            semEntendimentoSeguidos = 0
            aviso.value = "Não ouvi nada. Toque no microfone quando quiser falar."
            estado.value = EstadoLive.PARADO
        }
    }
}

/** Remove símbolos de formatação para a voz não ler asteriscos e jogos da velha. */
fun textoParaFala(texto: String): String = texto
    .replace("**", "")
    .replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "")
    .replace(Regex("^\\s*[-*•]\\s+", RegexOption.MULTILINE), "")
    .replace("`", "")
