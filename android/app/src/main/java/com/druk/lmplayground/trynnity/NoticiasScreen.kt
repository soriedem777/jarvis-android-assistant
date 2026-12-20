package com.druk.lmplayground.trynnity

import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun NoticiasScreen(
    aoVoltar: () -> Unit,
    aoModoLive: () -> Unit,
    aoMais: () -> Unit,
    aoEmBreve: (String) -> Unit,
) {
    val context = LocalContext.current
    val escopo = rememberCoroutineScope()
    var lista by remember { mutableStateOf<List<Noticia>>(emptyList()) }
    var carregando by remember { mutableStateOf(false) }
    var google by remember { mutableStateOf(Noticias.usarGoogle(context)) }
    var sites by remember { mutableStateOf(Noticias.sites(context)) }
    var fontesAbertas by remember { mutableStateOf(false) }
    var novoSite by remember { mutableStateOf("") }
    var aviso by remember { mutableStateOf<String?>(null) }
    var lendo by remember { mutableStateOf(false) }

    // Voz para ler as manchetes.
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var t: TextToSpeech? = null
        t = TextToSpeech(context) { ok ->
            if (ok == TextToSpeech.SUCCESS) { t?.setLanguage(Locale("pt", "BR")); tts = t }
        }
        onDispose { t?.stop(); t?.shutdown() }
    }

    fun atualizar(forcar: Boolean) {
        carregando = true
        escopo.launch {
            lista = runCatching { Noticias.buscar(context, forcar) }.getOrDefault(emptyList())
            aviso = Noticias.ultimosErros.takeIf { it.isNotEmpty() }?.let { "Não consegui ler: " + it.joinToString(", ") }
            carregando = false
        }
    }
    LaunchedEffect(Unit) { atualizar(false) }

    fun ouvir() {
        val t = tts ?: return
        if (lendo) { t.stop(); lendo = false; return }
        val texto = lista.take(5).joinToString(". ") { it.titulo + ", de " + it.fonte }
        if (texto.isBlank()) return
        lendo = true
        t.speak("Principais manchetes. $texto.", TextToSpeech.QUEUE_FLUSH, null, "noticias")
        Atividades.registrar(context, TipoAtividade.NOTICIAS, "Leu 5 manchetes em voz alta")
    }

    Column(Modifier.fillMaxSize().background(TCores.Fundo)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = aoVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = TCores.Ciano) }
            Column(Modifier.weight(1f)) {
                Text("NOTÍCIAS", style = EstiloTitulo, fontSize = 17.sp, color = TCores.Branco, modifier = Modifier.semantics { heading() })
                Text(if (carregando) "Atualizando…" else "${lista.size} manchetes", fontSize = 12.sp, color = TCores.Verde)
            }
            IconButton(onClick = { ouvir() }, enabled = tts != null && lista.isNotEmpty()) {
                Icon(if (lendo) Icons.Filled.Stop else Icons.Filled.VolumeUp,
                    if (lendo) "Parar leitura" else "Ouvir as 5 principais manchetes", tint = TCores.Ciano)
            }
            IconButton(onClick = { atualizar(true) }, enabled = !carregando) {
                Icon(Icons.Filled.Refresh, "Atualizar", tint = TCores.Ciano)
            }
        }

        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                PainelNeon {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button) { fontesAbertas = !fontesAbertas },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            TituloSecao("Fontes")
                            Text(
                                (if (google) listOf("Google Notícias") else emptyList<String>()).plus(sites.map { Noticias.nomeDoSite(it) })
                                    .ifEmpty { listOf("nenhuma") }.joinToString(" · "),
                                fontSize = 13.sp, color = TCores.CinzaClaro,
                            )
                        }
                        Icon(if (fontesAbertas) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            if (fontesAbertas) "Fechar fontes" else "Abrir fontes", tint = TCores.Ciano)
                    }
                    if (fontesAbertas) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Notícias do Google (as do Chrome no celular)", fontSize = 15.sp, color = TCores.Branco, modifier = Modifier.weight(1f))
                            Switch(
                                checked = google,
                                onCheckedChange = { google = it; Noticias.definirGoogle(context, it); atualizar(true) },
                                colors = SwitchDefaults.colors(checkedTrackColor = TCores.Ciano, checkedThumbColor = TCores.Fundo),
                            )
                        }
                        sites.forEach { s ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(Noticias.nomeDoSite(s), fontSize = 14.sp, color = TCores.Branco, modifier = Modifier.weight(1f))
                                IconButton(onClick = { Noticias.removerSite(context, s); sites = Noticias.sites(context); atualizar(true) }) {
                                    Icon(Icons.Filled.Close, "Remover ${Noticias.nomeDoSite(s)}", tint = TCores.Vermelho)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = novoSite, onValueChange = { novoSite = it },
                            label = { Text("Adicionar site ou página (ex.: g1.globo.com)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                if (Noticias.adicionarSite(context, novoSite) != null) { novoSite = ""; sites = Noticias.sites(context); atualizar(true) }
                                else { aviso = "Endereço inválido." }
                            }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                if (Noticias.adicionarSite(context, novoSite) != null) { novoSite = ""; sites = Noticias.sites(context); atualizar(true) }
                                else { aviso = "Endereço inválido." }
                            },
                            enabled = novoSite.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = TCores.Ciano, contentColor = TCores.Fundo),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Adicionar") }
                        Text("Funciona com sites que têm RSS (a maioria dos portais de notícias).", fontSize = 12.sp, color = TCores.Cinza)
                    }
                }
            }
            aviso?.let { a -> item { Text(a, fontSize = 12.sp, color = TCores.Amarelo) } }
            if (lista.isEmpty() && !carregando) {
                item { Text("Nenhuma manchete agora. Confira a internet e as fontes.", fontSize = 14.sp, color = TCores.CinzaClaro) }
            }
            items(lista, key = { it.link + it.titulo }) { n -> CartaoNoticia(n) }
            item { Spacer(Modifier.height(16.dp)) }
        }

        BarraTrynnity(
            selecionada = AbaTrynnity.NOTICIAS,
            aoInicio = aoVoltar,
            aoRotinas = { aoEmBreve("Rotinas") },
            aoMicrofone = aoModoLive,
            aoNoticias = {},
            aoMais = aoMais,
        )
    }
}

@Composable
private fun CartaoNoticia(n: Noticia) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TCores.Fundo2)
            .border(1.dp, TCores.AzulNeon.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, enabled = n.link.isNotBlank()) {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(n.link))) }
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(n.titulo, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TCores.Branco, lineHeight = 21.sp)
        Text(
            n.fonte + if (n.quando > 0) " · " + Atividades.haQuanto(n.quando) else "",
            fontSize = 12.sp, color = TCores.Ciano,
        )
    }
}
