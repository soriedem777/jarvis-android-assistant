package com.druk.lmplayground.trynnity

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Uma mensagem da conversa. papel = "user" ou "assistant". */
data class MensagemIa(val papel: String, val texto: String)

/** Erro de um provedor, já com o motivo em português. */
class ErroIa(val motivo: String, val trocarDeProvedor: Boolean = true) : Exception(motivo)

/** Resultado da Trynnity depois de tentar os provedores em ordem. */
data class RespostaIa(
    val texto: String?,
    val provedor: ProvedorIa?,
    val modelo: String?,
    val avisos: List<String>,
    val semNuvem: Boolean,
    /** true = respondeu com o modelo do próprio celular (offline). */
    val noCelular: Boolean = false,
) {
    /** Linha pequena embaixo da resposta: quem respondeu e o que falhou antes. */
    fun rodape(): String = buildString {
        if (noCelular) append("no celular · ${modelo.orEmpty()}")
        else {
            append("via ${provedor?.rotulo.orEmpty()}")
            if (!modelo.isNullOrBlank()) append(" · $modelo")
        }
        if (avisos.isNotEmpty()) append("\n").append(avisos.joinToString(" · "))
    }
}

/**
 * Conversa com os provedores de IA na nuvem.
 * GPT, Groq e OpenRouter usam o formato da OpenAI; Claude e Gemini têm formato próprio.
 */
object ClienteIa {
    // Tempo máximo por pedido: se um provedor travar, a Trynnity passa logo para o próximo.
    private val cliente = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
    private val JSON = "application/json; charset=utf-8".toMediaType()

    private fun baseCompativelOpenAi(p: ProvedorIa): String? = when (p) {
        ProvedorIa.OPENAI -> "https://api.openai.com/v1"
        ProvedorIa.GROQ -> "https://api.groq.com/openai/v1"
        ProvedorIa.OPENROUTER -> "https://openrouter.ai/api/v1"
        else -> null
    }

    // ---------------- Modelos ----------------

    /** Lista os modelos que a chave pode usar. Também serve para testar a chave (não gasta créditos). */
    suspend fun listarModelos(p: ProvedorIa, chave: String): List<String> = withContext(Dispatchers.IO) {
        val pedido = when (p) {
            ProvedorIa.ANTHROPIC -> Request.Builder().url("https://api.anthropic.com/v1/models?limit=100")
                .header("x-api-key", chave).header("anthropic-version", "2023-06-01").build()
            ProvedorIa.GEMINI -> Request.Builder().url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=200")
                .header("x-goog-api-key", chave).build()
            ProvedorIa.OPENROUTER -> Request.Builder().url("https://openrouter.ai/api/v1/key")
                .header("Authorization", "Bearer $chave").build()
            else -> Request.Builder().url(baseCompativelOpenAi(p) + "/models")
                .header("Authorization", "Bearer $chave").build()
        }
        val corpo = executar(pedido)
        when (p) {
            ProvedorIa.GEMINI -> {
                val arr = JSONObject(corpo).optJSONArray("models") ?: JSONArray()
                (0 until arr.length()).map { arr.getJSONObject(it) }
                    .filter { m ->
                        val metodos = m.optJSONArray("supportedGenerationMethods")?.toString().orEmpty()
                        metodos.contains("generateContent")
                    }
                    .map { it.optString("name").removePrefix("models/") }
            }
            ProvedorIa.OPENROUTER -> {
                // A chave é válida; a lista de modelos do OpenRouter é pública.
                val lista = executar(Request.Builder().url("https://openrouter.ai/api/v1/models").build())
                val arr = JSONObject(lista).optJSONArray("data") ?: JSONArray()
                (0 until arr.length()).map { arr.getJSONObject(it).optString("id") }
            }
            else -> {
                val arr = JSONObject(corpo).optJSONArray("data") ?: JSONArray()
                (0 until arr.length()).map { arr.getJSONObject(it).optString("id") }
            }
        }.filter { it.isNotBlank() }
    }

    /** Escolhe um bom modelo de conversa, barato ou grátis, entre os disponíveis. */
    fun escolherModelo(p: ProvedorIa, disponiveis: List<String>): String? {
        val proibidos = listOf("embed", "audio", "tts", "transcri", "whisper", "realtime", "image", "vision-only",
            "moderation", "guard", "search", "live", "dall", "veo", "imagen", "computer", "codex", "aqa")
        val ok = disponiveis.filter { id -> proibidos.none { id.lowercase().contains(it) } }
        fun primeiro(vararg chaves: String): String? =
            chaves.firstNotNullOfOrNull { c -> ok.firstOrNull { it.lowercase().contains(c) } }
        return when (p) {
            ProvedorIa.GEMINI -> ok.firstOrNull { it == "gemini-flash-latest" }
                ?: ok.filter { it.contains("flash") && !it.contains("lite") && !it.contains("preview") && !it.contains("exp") }.maxOrNull()
                ?: primeiro("flash")
            ProvedorIa.ANTHROPIC -> primeiro("haiku", "sonnet")
            ProvedorIa.OPENAI -> ok.filter { it.startsWith("gpt-") && it.contains("mini") && !it.contains("nano") }.maxOrNull()
                ?: primeiro("gpt-")
            ProvedorIa.GROQ -> primeiro("llama-3.3-70b", "gpt-oss-120b", "gpt-oss", "llama", "qwen")
            ProvedorIa.OPENROUTER -> ok.filter { it.endsWith(":free") }.let { gratis ->
                gratis.firstOrNull { it.contains("llama-3.3-70b") }
                    ?: gratis.firstOrNull { it.contains("gemma") || it.contains("qwen") || it.contains("deepseek") }
                    ?: gratis.firstOrNull()
            }
        } ?: ok.firstOrNull()
    }

    /** Testa a chave e devolve uma frase para o usuário + o modelo escolhido (se der certo). */
    suspend fun testarChave(p: ProvedorIa, chave: String): Pair<String, String?> = try {
        val lista = listarModelos(p, chave.trim())
        val modelo = escolherModelo(p, lista)
        if (modelo == null) "Conectado, mas não encontrei um modelo de conversa nessa conta." to null
        else "Conectado. A chave funciona. Modelo: $modelo" to modelo
    } catch (e: ErroIa) {
        e.motivo to null
    }

    // ---------------- Conversa ----------------

    suspend fun perguntar(
        p: ProvedorIa,
        chave: String,
        modelo: String,
        sistema: String,
        historico: List<MensagemIa>,
    ): String = withContext(Dispatchers.IO) {
        val chave = chave.trim().replace("\n", "").replace("\r", "")
        val msgs = historico.takeLast(20).dropWhile { it.papel != "user" }
        val pedido = when (p) {
            ProvedorIa.ANTHROPIC -> {
                val corpo = JSONObject()
                    .put("model", modelo)
                    .put("max_tokens", 1024)
                    .put("system", sistema)
                    .put("messages", JSONArray().apply {
                        msgs.forEach { put(JSONObject().put("role", it.papel).put("content", it.texto)) }
                    })
                Request.Builder().url("https://api.anthropic.com/v1/messages")
                    .header("x-api-key", chave).header("anthropic-version", "2023-06-01")
                    .post(corpo.toString().toRequestBody(JSON)).build()
            }
            ProvedorIa.GEMINI -> {
                val corpo = JSONObject()
                    .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sistema))))
                    .put("contents", JSONArray().apply {
                        msgs.forEach {
                            put(JSONObject()
                                .put("role", if (it.papel == "user") "user" else "model")
                                .put("parts", JSONArray().put(JSONObject().put("text", it.texto))))
                        }
                    })
                Request.Builder().url("https://generativelanguage.googleapis.com/v1beta/models/$modelo:generateContent")
                    .header("x-goog-api-key", chave)
                    .post(corpo.toString().toRequestBody(JSON)).build()
            }
            else -> {
                val corpo = JSONObject()
                    .put("model", modelo)
                    .put("messages", JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content", sistema))
                        msgs.forEach { put(JSONObject().put("role", it.papel).put("content", it.texto)) }
                    })
                Request.Builder().url(baseCompativelOpenAi(p) + "/chat/completions")
                    .header("Authorization", "Bearer $chave")
                    .apply { if (p == ProvedorIa.OPENROUTER) header("X-Title", "Trynnity") }
                    .post(corpo.toString().toRequestBody(JSON)).build()
            }
        }
        val json = JSONObject(executar(pedido))
        val texto = when (p) {
            ProvedorIa.ANTHROPIC -> {
                val arr = json.optJSONArray("content") ?: JSONArray()
                (0 until arr.length()).map { arr.getJSONObject(it) }
                    .filter { it.optString("type") == "text" }.joinToString("") { it.optString("text") }
            }
            ProvedorIa.GEMINI -> {
                val candidato = json.optJSONArray("candidates")?.optJSONObject(0)
                if (candidato == null) {
                    val bloqueio = json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                    throw ErroIa(if (bloqueio.isNotBlank()) "pedido bloqueado ($bloqueio)" else "respondeu sem conteúdo")
                }
                val partes = candidato.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
                (0 until partes.length()).mapNotNull { partes.optJSONObject(it) }
                    .filter { !it.optBoolean("thought", false) }
                    .joinToString("") { it.optString("text") }
                    .ifBlank { throw ErroIa("respondeu sem texto (${candidato.optString("finishReason")})") }
            }
            else -> json.optJSONArray("choices")?.optJSONObject(0)
                ?.optJSONObject("message")?.optString("content").orEmpty()
        }
        if (texto.isBlank()) throw ErroIa("respondeu vazio")
        texto.trim()
    }

    /** Executa o pedido e traduz os erros para português. */
    private fun executar(pedido: Request): String {
        val resposta = try {
            cliente.newCall(pedido).execute()
        } catch (e: java.io.InterruptedIOException) {
            throw ErroIa("demorou demais para responder")
        } catch (e: IOException) {
            throw ErroIa("sem conexão")
        }
        val codigo = resposta.code
        val sucesso = resposta.isSuccessful
        val corpo = try {
            resposta.body?.string().orEmpty()
        } catch (e: java.io.InterruptedIOException) {
            throw ErroIa("demorou demais para responder")
        } catch (e: IOException) {
            throw ErroIa("conexão interrompida")
        } finally {
            resposta.close()
        }
        if (sucesso) return corpo
        val baixo = corpo.lowercase()
        throw ErroIa(
            when {
                codigo == 402 || baixo.contains("credit") || baixo.contains("insufficient_quota") ||
                    baixo.contains("billing") -> "sem créditos"
                codigo == 429 -> "limite de uso atingido"
                codigo == 401 || codigo == 403 -> "chave recusada"
                codigo == 404 -> "modelo não encontrado (teste a chave de novo nas Configurações)"
                codigo == 503 -> "servidor com problema (503, sobrecarregado)"
                codigo >= 500 -> "servidor com problema ($codigo)"
                else -> "erro $codigo"
            }
        )
    }

    // ---------------- Orquestração com troca automática ----------------

    fun temInternet(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun promptDoSistema(context: Context): String {
        val nome = TrynnityPrefs.nome(context)
        val base = StringBuilder()
            .append("Você é a Trynnity, assistente pessoal do usuário no celular Android dele. ")
            .append("Responda sempre em português do Brasil, de forma clara, direta e gentil. Chame o usuário de $nome. ")
            .append("Seja breve: para perguntas simples, responda em 1 a 3 frases; só dê detalhes se o usuário pedir. ")
            .append("Suas respostas podem ser lidas em voz alta, então evite tabelas, listas longas e símbolos de formatação.")
        if (TrynnityConfig.enviarContexto.value) {
            val agora = Date()
            val br = Locale("pt", "BR")
            val data = SimpleDateFormat("EEEE, dd 'de' MMMM 'de' yyyy", br).format(agora)
            val hora = SimpleDateFormat("HH:mm", br).format(agora)
            val fuso = java.util.TimeZone.getDefault().getDisplayName(false, java.util.TimeZone.SHORT, br)
            val bm = context.getSystemService(BatteryManager::class.java)
            val bateria = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            val carregando = bm?.isCharging == true
            base.append("\n\nINFORMAÇÕES REAIS DO CELULAR DO USUÁRIO AGORA (são verdadeiras, use sempre que perguntarem data, dia ou hora): ")
                .append("hoje é $data; a hora local do celular é $hora (fuso $fuso)")
            if (bateria in 0..100) base.append("; bateria em $bateria%").append(if (carregando) ", carregando" else "")
            base.append(". Se perguntarem a hora de uma cidade no mesmo fuso do celular, responda com essa hora.")
        }
        base.append(MemoriaTrynnity.paraPrompt(context))
        base.append("\n\nLimites atuais: você ainda não abre apps (exceto o Spotify nas rotinas) e não pesquisa na internet em geral. ")
            .append("A agenda e as rotinas só podem ser usadas quando as instruções delas vierem abaixo. ")
            .append("Notícias, terremotos, tempestades e o tempo local só quando vierem dados reais nestas instruções; sem eles, diga que não conseguiu buscar. ")
            .append("Para o que ainda não existe, diga que a função chega numa próxima versão. Não invente notícias, preços ou resultados.")
        return base.toString()
    }

    /**
     * Tenta cada provedor ativo, na ordem escolhida, até um responder.
     * Sem internet, ou se todos falharem, usa o modelo do celular (se estiver ligado).
     */
    suspend fun responder(context: Context, historicoCompleto: List<MensagemIa>): RespostaIa {
        TrynnityConfig.garantirCarregado(context)
        val historico = historicoCompleto.takeLast(20).dropWhile { it.papel != "user" }
        val recentes = historico.takeLast(4).joinToString(" ") { it.texto }
        val sistema = promptDoSistema(context) +
            dadosAoVivo(context, historico.lastOrNull { it.papel == "user" }?.texto.orEmpty()) +
            (if (sobreAgenda.containsMatchIn(recentes)) Acoes.calendarioParaIa() + Agenda.paraIa(context) else "") +
            (if (sobreRotina.containsMatchIn(recentes)) Rotinas.paraIa(context) else "") +
            (if (sobreWhatsApp.containsMatchIn(recentes)) WhatsApp.paraIa(context) else "")
        val avisos = mutableListOf<String>()
        val daNuvem = if (temInternet(context)) {
            nuvem(context, sistema, historico, avisos)
        } else {
            avisos += "sem internet"
            null
        }
        val r = daNuvem ?: local(context, sistema, historico, avisos)
        val texto = r.texto
        if (texto == null) {
            Atividades.registrar(context, TipoAtividade.FALHA, "Não consegui responder")
            return r
        }
        val (semMemoria, aviso) = MemoriaTrynnity.processar(context, texto)
        val acoes = Acoes.processar(context, semMemoria)
        val limpo = if (acoes.falhas.isEmpty()) acoes.texto
            else acoes.texto + "\n\nAtenção: não consegui concluir (" + acoes.falhas.joinToString("; ") + ")."
        if (r.noCelular) Atividades.registrar(context, TipoAtividade.CELULAR, "Respondeu offline com ${r.modelo.orEmpty()}")
        else Atividades.registrar(context, TipoAtividade.NUVEM, "Respondeu via ${r.provedor?.rotulo.orEmpty()}")
        if (aviso != null) Atividades.registrar(context, TipoAtividade.MEMORIA, aviso.replaceFirstChar { it.uppercase() })
        return r.copy(texto = limpo, avisos = r.avisos + listOfNotNull(aviso) + acoes.avisos)
    }

    private val sobreAgenda = Regex("agend|agenda|compromiss|reuni[ãa]o|visita|consulta|marc[ae]r|marquei|evento|lembr[ae]-?me|me lembr|desmarc|remarc|cancel|apag|exclu|remov|amanh[ãa]|hoje [àa]s|semana que vem|segunda|ter[çc]a|quarta|quinta|sexta|s[áa]bado|domingo|\\d{1,2} ?h", RegexOption.IGNORE_CASE)
    private val sobreRotina = Regex("rotina|sempre que|todo dia|todos os dias|toda manh[ãa]|quando eu acordar|ao acordar|playlist|spotify", RegexOption.IGNORE_CASE)

    private val sobreWhatsApp = Regex("whats\\s?app|whats|zap|zapz[ae]|mandar mensagem|manda mensagem|respond[ae]r? (o|a|no|pro|pra|essa|esse|essas|esses)?\\s*(mensage|whats|zap)|quem me (mandou|chamou)|mensagens no celular", RegexOption.IGNORE_CASE)

    private val sobreNoticias = Regex("not[íi]cia|manchete|aconteceu hoje|novidades do dia", RegexOption.IGNORE_CASE)
    private val sobreMundo = Regex("terremoto|sismo|tremor|tempestade|furac[ãa]o|ciclone|tuf[ãa]o|clima|tempo (agora|hoje|aqui|l[áa] fora)|vai chover|chuva|temperatura|quantos graus|calor|frio", RegexOption.IGNORE_CASE)

    /** Busca notícias ou alertas reais quando a pergunta pede, para a IA não inventar. */
    private suspend fun dadosAoVivo(context: Context, pergunta: String): String {
        if (pergunta.isBlank() || !temInternet(context)) return ""
        val sb = StringBuilder()
        if (sobreNoticias.containsMatchIn(pergunta)) {
            val lista = kotlinx.coroutines.withTimeoutOrNull(12_000) { runCatching { Noticias.buscar(context) }.getOrNull() }
            sb.append(Noticias.resumoParaIa(lista.orEmpty()))
            if (!lista.isNullOrEmpty()) Atividades.registrar(context, TipoAtividade.NOTICIAS, "Leu ${minOf(10, lista.size)} manchetes")
        }
        if (sobreMundo.containsMatchIn(pergunta)) {
            val s = kotlinx.coroutines.withTimeoutOrNull(12_000) { runCatching { DadosMundo.situacao(context) }.getOrNull() }
            if (s != null) sb.append(DadosMundo.resumoParaIa(s))
        }
        return sb.toString()
    }

    private suspend fun nuvem(
        context: Context, sistema: String, historico: List<MensagemIa>, avisos: MutableList<String>,
    ): RespostaIa? {
        val comChave = TrynnityConfig.ordem.value.filter { CofreChave.temChave(context, it) }
        val candidatos = comChave
            .filter { it !in TrynnityConfig.desligados.value }
            .mapNotNull { p -> CofreChave.ler(context, p)?.let { p to it } }
        if (candidatos.isEmpty()) {
            avisos += if (comChave.isEmpty()) "nenhuma chave de IA configurada" else "todos os provedores estão desligados"
            return null
        }
        for ((p, chave) in candidatos) {
            try {
                var modelo = TrynnityConfig.modelos.value[p].orEmpty()
                if (modelo.isBlank()) {
                    modelo = escolherModelo(p, listarModelos(p, chave))
                        ?: throw ErroIa("nenhum modelo de conversa disponível")
                    TrynnityConfig.definirModelo(context, p, modelo)
                }
                val texto = try {
                    perguntar(p, chave, modelo, sistema, historico)
                } catch (e: ErroIa) {
                    // Servidor sobrecarregado costuma passar em segundos: tenta mais uma vez.
                    if (e.motivo.startsWith("servidor com problema (503")) {
                        kotlinx.coroutines.delay(1500)
                        perguntar(p, chave, modelo, sistema, historico)
                    } else {
                        throw e
                    }
                }
                return RespostaIa(texto, p, modelo, avisos.toList(), semNuvem = false)
            } catch (e: ErroIa) {
                avisos += "${p.rotulo}: ${e.motivo}"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                android.util.Log.w("Trynnity", "Falha inesperada em ${p.name}", e)
                val detalhe = (e.message ?: "").replace("\n", " ").take(140)
                avisos += "${p.rotulo}: erro inesperado (${e.javaClass.simpleName}${if (detalhe.isNotBlank()) ": $detalhe" else ""})"
            }
        }
        return null
    }

    private suspend fun local(
        context: Context, sistema: String, historico: List<MensagemIa>, avisos: MutableList<String>,
    ): RespostaIa {
        // Na versão pública (Play Store) o modelo local livre não é usado; só provedores oficiais.
        if (!com.druk.lmplayground.BuildConfig.DEV || !TrynnityConfig.usarLocalSemInternet.value) {
            avisos += "modelo local desligado"
            return RespostaIa(null, null, null, avisos.toList(), semNuvem = true)
        }
        return try {
            val (texto, nome) = ModeloLocal.responder(context, sistema, historico)
            RespostaIa(texto, null, nome, avisos.toList(), semNuvem = false, noCelular = true)
        } catch (e: ErroIa) {
            avisos += "Celular: ${e.motivo}"
            RespostaIa(null, null, null, avisos.toList(), semNuvem = true)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            android.util.Log.w("Trynnity", "Falha no modelo local", e)
            avisos += "Celular: erro (${e.javaClass.simpleName})"
            RespostaIa(null, null, null, avisos.toList(), semNuvem = true)
        }
    }
}
