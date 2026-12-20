package com.druk.lmplayground.trynnity

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

@Composable
fun RotinasScreen(
    aoVoltar: () -> Unit,
    aoExecutar: (Long) -> Unit,
    aoModoLive: () -> Unit,
    aoNoticias: () -> Unit,
    aoMais: () -> Unit,
) {
    val context = LocalContext.current
    Rotinas.carregar(context)
    var editando by remember { mutableStateOf<Rotina?>(null) }
    var nova by remember { mutableStateOf(false) }
    val pedirNotificacao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun salvar(r: Rotina) {
        Rotinas.salvar(context, r)
        if (r.hora.isNotBlank() && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) pedirNotificacao.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Column(Modifier.fillMaxSize().background(TCores.Fundo)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = aoVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = TCores.Ciano) }
            Column(Modifier.weight(1f)) {
                Text("ROTINAS", style = EstiloTitulo, fontSize = 17.sp, color = TCores.Branco, modifier = Modifier.semantics { heading() })
                Text("${Rotinas.itens.size} rotina(s)", fontSize = 12.sp, color = TCores.Verde)
            }
            IconButton(onClick = { nova = true }) { Icon(Icons.Filled.Add, "Nova rotina", tint = TCores.Ciano) }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PainelNeon {
                TituloSecao("Como funciona")
                Text(
                    "Diga \"Trynnity, sempre que eu acordar às 6h, fala a agenda, o tempo e toca minha playlist\", ou crie aqui. " +
                        "No horário aparece uma notificação; ao tocar, ela fala a rotina. Pode atrasar alguns minutos por causa da economia de bateria do Android.",
                    fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
                )
                OutlinedButton(onClick = aoModoLive, modifier = Modifier.heightIn(min = 48.dp)) { Text("Criar por voz", color = TCores.Ciano) }
            }
            if (Rotinas.itens.isEmpty()) Text("Nenhuma rotina ainda.", fontSize = 14.sp, color = TCores.CinzaClaro)
            Rotinas.itens.toList().forEach { r ->
                PainelNeon(corBorda = TCores.Roxo.copy(alpha = if (r.ativa) 0.6f else 0.25f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Editar") { editando = r }) {
                            Text(r.nome, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TCores.Branco)
                            Text(Rotinas.descreverGatilho(r), fontSize = 12.sp, color = TCores.Ciano)
                            Text(r.itens.sortedBy { it.ordinal }.joinToString(" · ") { it.rotulo }, fontSize = 12.sp, color = TCores.CinzaClaro, lineHeight = 16.sp)
                        }
                        Switch(
                            checked = r.ativa,
                            onCheckedChange = { salvar(r.copy(ativa = it)) },
                            colors = SwitchDefaults.colors(checkedTrackColor = TCores.Roxo, checkedThumbColor = TCores.Fundo),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { aoExecutar(r.id) }, modifier = Modifier.heightIn(min = 44.dp)) {
                            Icon(Icons.Filled.PlayArrow, null, tint = TCores.Verde, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Executar agora", color = TCores.Verde)
                        }
                        IconButton(onClick = { Rotinas.remover(context, r) }) {
                            Icon(Icons.Filled.Delete, "Apagar rotina ${r.nome}", tint = TCores.Vermelho)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        BarraTrynnity(
            selecionada = AbaTrynnity.ROTINAS,
            aoInicio = aoVoltar,
            aoRotinas = {},
            aoMicrofone = aoModoLive,
            aoNoticias = aoNoticias,
            aoMais = aoMais,
        )
    }

    if (nova || editando != null) {
        EditorRotina(
            original = editando,
            aoFechar = { nova = false; editando = null },
            aoSalvar = { salvar(it); nova = false; editando = null },
        )
    }
}

@Composable
private fun EditorRotina(original: Rotina?, aoFechar: () -> Unit, aoSalvar: (Rotina) -> Unit) {
    val context = LocalContext.current
    var nome by remember { mutableStateOf(original?.nome ?: "Ao acordar") }
    var hora by remember { mutableStateOf(original?.hora ?: "06:30") }
    var aoAbrir by remember { mutableStateOf(original?.aoAbrir ?: false) }
    var dias by remember { mutableStateOf(original?.dias ?: (1..7).toSet()) }
    var itens by remember { mutableStateOf(original?.itens ?: setOf(ItemRotina.SAUDACAO, ItemRotina.AGENDA, ItemRotina.TEMPO)) }
    var spotify by remember { mutableStateOf(original?.spotify.orEmpty()) }
    var erro by remember { mutableStateOf<String?>(null) }
    val nomesDias = listOf(1 to "D", 2 to "S", 3 to "T", 4 to "Q", 5 to "Q", 6 to "S", 7 to "S")
    val nomesLongos = mapOf(1 to "domingo", 2 to "segunda", 3 to "terça", 4 to "quarta", 5 to "quinta", 6 to "sexta", 7 to "sábado")

    AlertDialog(
        onDismissRequest = aoFechar,
        containerColor = TCores.Fundo2,
        title = { Text(if (original == null) "Nova rotina" else "Editar rotina", color = TCores.Branco) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nome, { nome = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            val (h, m) = hora.split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 6) to (it.getOrNull(1)?.toIntOrNull() ?: 30) }
                            TimePickerDialog(context, { _, hh, mm -> hora = "%02d:%02d".format(hh, mm) }, h, m, true).show()
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(if (hora.isBlank()) "Sem horário" else "Horário: $hora", color = TCores.Ciano) }
                    if (hora.isNotBlank()) TextButton(onClick = { hora = "" }) { Text("Tirar", color = TCores.Cinza) }
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).toggleable(aoAbrir, role = Role.Checkbox) { aoAbrir = it },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(aoAbrir, null, colors = CheckboxDefaults.colors(checkedColor = TCores.Roxo))
                    Text("Também quando eu abrir a Trynnity pela 1ª vez no dia", fontSize = 13.sp, color = TCores.Branco)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    nomesDias.forEach { (d, letra) ->
                        val on = d in dias
                        Text(
                            letra, fontSize = 13.sp, color = if (on) TCores.Fundo else TCores.CinzaClaro,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (on) TCores.Roxo else TCores.Fundo)
                                .border(1.dp, TCores.Roxo, CircleShape)
                                .toggleable(on, role = Role.Checkbox) { dias = if (it) dias + d else dias - d }
                                .padding(top = 8.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
                Text(dias.sorted().joinToString(", ") { nomesLongos[it].orEmpty() }.ifBlank { "nenhum dia" }, fontSize = 11.sp, color = TCores.Cinza)
                ItemRotina.entries.forEach { item ->
                    val on = item in itens
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 40.dp).toggleable(on, role = Role.Checkbox) { itens = if (it) itens + item else itens - item },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(on, null, colors = CheckboxDefaults.colors(checkedColor = TCores.Ciano))
                        Text(item.rotulo, fontSize = 13.sp, color = TCores.Branco)
                    }
                }
                if (ItemRotina.SPOTIFY in itens) {
                    OutlinedTextField(
                        spotify, { spotify = it },
                        label = { Text("Link da playlist (Spotify > Compartilhar > Copiar link)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Sem link, a Trynnity só abre o app do Spotify.", fontSize = 11.sp, color = TCores.Cinza)
                }
                erro?.let { Text(it, color = TCores.Vermelho, fontSize = 13.sp) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        hora.isBlank() && !aoAbrir -> erro = "Escolha um horário ou marque \"quando eu abrir a Trynnity\"."
                        dias.isEmpty() -> erro = "Escolha pelo menos um dia."
                        itens.isEmpty() -> erro = "Escolha o que a Trynnity vai fazer."
                        else -> aoSalvar(
                            Rotina(
                                original?.id ?: System.currentTimeMillis(), nome.ifBlank { "Rotina" }, hora, dias, aoAbrir,
                                itens, spotify.trim(), original?.ativa ?: true, original?.ultimaVez.orEmpty(),
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TCores.Ciano, contentColor = TCores.Fundo),
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = aoFechar) { Text("Fechar", color = TCores.Ciano) } },
    )
}
