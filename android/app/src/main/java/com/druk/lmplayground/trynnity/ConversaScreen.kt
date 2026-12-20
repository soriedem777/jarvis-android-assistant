package com.druk.lmplayground.trynnity

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Item mostrado na conversa. */
data class ItemConversa(
    val papel: String,              // "user" ou "assistant"
    val texto: String,
    val rodape: String = "",        // ex.: "via Groq · llama-3.3-70b"
    val semNuvem: Boolean = false,  // true = mostrar botão do modo offline
)

/** Histórico da conversa salvo só no celular (arquivo privado do app). */
object HistoricoConversa {
    val itens = mutableStateListOf<ItemConversa>()
    private var carregado = false
    private const val MAXIMO = 200

    private fun arquivo(context: Context) = File(context.filesDir, "trynnity_conversa.json")

    fun carregar(context: Context) {
        if (carregado) return
        carregado = true
        runCatching {
            val f = arquivo(context)
            if (!f.exists()) return
            val arr = JSONArray(f.readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                itens += ItemConversa(o.optString("papel"), o.optString("texto"), o.optString("rodape"), o.optBoolean("semNuvem"))
            }
        }
    }

    fun salvar(context: Context) {
        runCatching {
            val arr = JSONArray()
            itens.takeLast(MAXIMO).forEach {
                arr.put(JSONObject().put("papel", it.papel).put("texto", it.texto)
                    .put("rodape", it.rodape).put("semNuvem", it.semNuvem))
            }
            arquivo(context).writeText(arr.toString())
        }
    }

    fun limpar(context: Context) {
        itens.clear()
        runCatching { arquivo(context).delete() }
    }

    /** Só as mensagens reais (sem os avisos de "sem nuvem") vão para a IA. */
    fun paraIa(): List<MensagemIa> = itens.filter { !it.semNuvem }.map { MensagemIa(it.papel, it.texto) }
}

/** Conversa por texto com a IA na nuvem e troca automática de provedor. */
@Composable
fun ConversaScreen(
    aoVoltar: () -> Unit,
    aoAbrirOffline: (ultimaPergunta: String) -> Unit,
    aoConfigurar: () -> Unit,
) {
    val context = LocalContext.current
    HistoricoConversa.carregar(context)
    TrynnityConfig.garantirCarregado(context)
    val escopo = rememberCoroutineScope()
    val lista = rememberLazyListState()
    var texto by remember { mutableStateOf("") }
    var pensando by remember { mutableStateOf(false) }
    var pedido by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val itens = HistoricoConversa.itens

    LaunchedEffect(itens.size, pensando) {
        val total = itens.size + if (pensando) 1 else 0
        if (total > 0) lista.animateScrollToItem(total - 1)
    }

    fun enviar() {
        val pergunta = texto.trim()
        if (pergunta.isEmpty() || pensando) return
        texto = ""
        itens += ItemConversa("user", pergunta)
        HistoricoConversa.salvar(context)
        pensando = true
        pedido = escopo.launch {
            val r = ClienteIa.responder(context, HistoricoConversa.paraIa())
            if (r.texto != null) {
                val rodape = buildString {
                    append("via ${r.provedor?.rotulo.orEmpty()}")
                    if (!r.modelo.isNullOrBlank()) append(" · ${r.modelo}")
                    if (r.avisos.isNotEmpty()) append("\n").append(r.avisos.joinToString(" · "))
                }
                itens += ItemConversa("assistant", r.texto, rodape)
            } else {
                val motivo = r.avisos.joinToString(" · ").ifBlank { "Nenhum provedor respondeu" }
                itens += ItemConversa(
                    "assistant",
                    "Não consegui usar a nuvem agora ($motivo). Você pode continuar com o modelo local, offline.",
                    semNuvem = true,
                )
            }
            HistoricoConversa.salvar(context)
            pensando = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(TCores.Fundo)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = aoVoltar) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = TCores.Ciano)
            }
            Column(Modifier.weight(1f)) {
                Text("CONVERSA", style = EstiloTitulo, fontSize = 17.sp, color = TCores.Branco,
                    modifier = Modifier.semantics { heading() })
                val primeiro = TrynnityConfig.ordem.value.firstOrNull { it !in TrynnityConfig.desligados.value && CofreChave.temChave(context, it) }
                Text(
                    primeiro?.let { "Nuvem: ${it.rotulo} primeiro" } ?: "Sem chave de IA configurada",
                    fontSize = 12.sp, color = if (primeiro != null) TCores.Verde else TCores.Amarelo,
                )
            }
            IconButton(onClick = { HistoricoConversa.limpar(context) }, enabled = itens.isNotEmpty() && !pensando) {
                Icon(Icons.Outlined.DeleteSweep, contentDescription = "Limpar conversa", tint = TCores.CinzaClaro)
            }
        }

        LazyColumn(
            state = lista,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (itens.isEmpty()) {
                item {
                    PainelNeon(Modifier.padding(top = 12.dp)) {
                        TituloSecao("Olá!")
                        Text(
                            "Escreva o que precisa. Eu uso a IA na nuvem com as suas chaves e troco de provedor sozinha se um falhar.",
                            fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
                        )
                        OutlinedButton(onClick = aoConfigurar, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Configurar chaves de IA", color = TCores.Ciano)
                        }
                    }
                }
            }
            items(itens) { item -> Balao(item, aoAbrirOffline) }
            if (pensando) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        CircularProgressIndicator(color = TCores.Ciano, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Text("  Pensando…", color = TCores.CinzaClaro, fontSize = 14.sp)
                        androidx.compose.material3.TextButton(onClick = {
                            pedido?.cancel()
                            pensando = false
                        }) { Text("Cancelar", color = TCores.Ciano) }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it },
                placeholder = { Text("Escreva para a Trynnity") },
                maxLines = 5,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(if (texto.isNotBlank() && !pensando) TCores.AzulEletrico else TCores.Fundo2),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(onClick = { enviar() }, enabled = texto.isNotBlank() && !pensando) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar", tint = TCores.Branco)
                }
            }
        }
    }
}

@Composable
private fun Balao(item: ItemConversa, aoAbrirOffline: (String) -> Unit) {
    val meu = item.papel == "user"
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (meu) Alignment.End else Alignment.Start,
    ) {
        Column(
            Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (meu) TCores.AzulEletrico.copy(alpha = 0.22f) else TCores.Fundo2)
                .border(
                    1.dp,
                    when {
                        meu -> TCores.AzulNeon.copy(alpha = 0.45f)
                        item.semNuvem -> TCores.Amarelo.copy(alpha = 0.6f)
                        else -> TCores.Verde.copy(alpha = 0.45f)
                    },
                    RoundedCornerShape(16.dp),
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(if (meu) "Você" else "Trynnity", fontSize = 11.sp, color = if (meu) TCores.Cinza else TCores.Verde)
            Text(textoComNegrito(item.texto), fontSize = 15.sp, color = TCores.Branco, lineHeight = 21.sp)
            if (item.semNuvem) {
                OutlinedButton(
                    onClick = { aoAbrirOffline("") },
                    modifier = Modifier.heightIn(min = 44.dp),
                ) { Text("Conversar offline (modelo local)", color = TCores.Ciano) }
            }
        }
        if (item.rodape.isNotBlank()) {
            Text(item.rodape, fontSize = 11.sp, color = TCores.Cinza, lineHeight = 15.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
        }
    }
}

/** Mostra **negrito** em markdown como negrito de verdade e remove os símbolos que sobram. */
private fun textoComNegrito(bruto: String): AnnotatedString {
    val limpo = bruto
        .replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "")
        .replace(Regex("^\\s*[-*]\\s+", RegexOption.MULTILINE), "• ")
    return buildAnnotatedString {
        val partes = limpo.split("**")
        partes.forEachIndexed { i, parte ->
            if (i % 2 == 1 && i < partes.lastIndex) {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(parte) }
            } else {
                append(if (i % 2 == 1) "**$parte" else parte)
            }
        }
    }
}
