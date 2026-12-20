package com.druk.lmplayground.trynnity

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val BR = Locale("pt", "BR")

/** Agenda do celular: ver, criar, alterar e apagar compromissos. */
@Composable
fun AgendaScreen(aoVoltar: () -> Unit, aoModoLive: () -> Unit) {
    val context = LocalContext.current
    var permitido by remember { mutableStateOf(Agenda.temPermissao(context)) }
    var versao by remember { mutableIntStateOf(0) }
    var editando by remember { mutableStateOf<Compromisso?>(null) }
    var novo by remember { mutableStateOf(false) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permitido = Agenda.temPermissao(context); versao++
    }
    val lista = remember(versao, permitido) { if (permitido) Agenda.proximosDias(context, 14) else emptyList() }
    val nomeAgenda = remember(versao, permitido) { Agenda.agendaPrincipal(context)?.second }

    Column(Modifier.fillMaxSize().background(TCores.Fundo).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = aoVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = TCores.Ciano) }
            Column(Modifier.weight(1f)) {
                Text("AGENDA", style = EstiloTitulo, fontSize = 17.sp, color = TCores.Branco, modifier = Modifier.semantics { heading() })
                Text(nomeAgenda ?: "Agenda do celular", fontSize = 12.sp, color = TCores.Verde)
            }
            if (permitido) {
                IconButton(onClick = { versao++ }) { Icon(Icons.Filled.Refresh, "Atualizar", tint = TCores.Ciano) }
                IconButton(onClick = { novo = true }) { Icon(Icons.Filled.Add, "Novo compromisso", tint = TCores.Ciano) }
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!permitido) {
                PainelNeon(corBorda = TCores.Amarelo.copy(alpha = 0.5f)) {
                    TituloSecao("Permissão da agenda", TCores.Amarelo)
                    Text(
                        "A Trynnity usa a agenda do celular, a mesma do Google Agenda. Com a sua permissão ela lê, cria e altera compromissos. Nada sai do celular, a não ser pela sincronização normal do Google.",
                        fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
                    )
                    Button(
                        onClick = { pedir.launch(Agenda.PERMISSOES) },
                        colors = ButtonDefaults.buttonColors(containerColor = TCores.Ciano, contentColor = TCores.Fundo),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Permitir acesso à agenda") }
                }
            } else {
                PainelNeon {
                    TituloSecao("Por voz")
                    Text(
                        "Diga: \"Trynnity, agende uma visita amanhã das 18 às 19 com o João\". Se faltar a data ou a hora, ela pergunta. Também dá para mudar: \"passa a visita para as 20h\".",
                        fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
                    )
                    OutlinedButton(onClick = aoModoLive, modifier = Modifier.heightIn(min = 48.dp)) { Text("Falar com a Trynnity", color = TCores.Ciano) }
                }
                if (lista.isEmpty()) Text("Nenhum compromisso nos próximos 14 dias.", fontSize = 14.sp, color = TCores.CinzaClaro)
                val porDia = lista.groupBy { SimpleDateFormat("EEEE, dd 'de' MMMM", BR).format(Date(it.inicio)) }
                porDia.forEach { (dia, itens) ->
                    TituloSecao(dia, TCores.Amarelo)
                    itens.forEach { c ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(TCores.Fundo2)
                                .border(1.dp, TCores.Amarelo.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .clickable(role = Role.Button, onClickLabel = "Editar") { editando = c }
                                .padding(14.dp),
                        ) {
                            Text(c.titulo, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TCores.Branco)
                            Text(
                                if (c.diaInteiro) "dia inteiro"
                                else SimpleDateFormat("HH:mm", BR).let { f -> "${f.format(Date(c.inicio))} às ${f.format(Date(c.fim))}" },
                                fontSize = 13.sp, color = TCores.Ciano,
                            )
                            if (c.local.isNotBlank()) Text(c.local, fontSize = 12.sp, color = TCores.Cinza)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (novo || editando != null) {
        EditorCompromisso(
            original = editando,
            aoFechar = { novo = false; editando = null },
            aoSalvo = { novo = false; editando = null; versao++ },
        )
    }
}

@Composable
private fun EditorCompromisso(original: Compromisso?, aoFechar: () -> Unit, aoSalvo: () -> Unit) {
    val context = LocalContext.current
    val agora = remember {
        Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    }
    var titulo by remember { mutableStateOf(original?.titulo.orEmpty()) }
    var local by remember { mutableStateOf(original?.local.orEmpty()) }
    var inicio by remember { mutableLongStateOf(original?.inicio ?: agora) }
    var fim by remember { mutableLongStateOf(original?.fim ?: (agora + 3600_000L)) }
    var erro by remember { mutableStateOf<String?>(null) }
    var confirmarApagar by remember { mutableStateOf(false) }
    val fData = SimpleDateFormat("EEE, dd/MM/yyyy", BR)
    val fHora = SimpleDateFormat("HH:mm", BR)

    fun escolherData() {
        val c = Calendar.getInstance().apply { timeInMillis = inicio }
        DatePickerDialog(context, { _, a, m, d ->
            val dur = fim - inicio
            inicio = Calendar.getInstance().apply { timeInMillis = inicio; set(a, m, d) }.timeInMillis
            fim = inicio + dur
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
    }
    fun escolherHora(ehInicio: Boolean) {
        val c = Calendar.getInstance().apply { timeInMillis = if (ehInicio) inicio else fim }
        TimePickerDialog(context, { _, h, m ->
            val novo = Calendar.getInstance().apply { timeInMillis = inicio; set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m) }.timeInMillis
            if (ehInicio) {
                val dur = fim - inicio; inicio = novo; fim = novo + dur
            } else {
                fim = if (novo > inicio) novo else novo + 24 * 3600_000L
            }
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
    }

    AlertDialog(
        onDismissRequest = aoFechar,
        containerColor = TCores.Fundo2,
        title = { Text(if (original == null) "Novo compromisso" else "Editar compromisso", color = TCores.Branco) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(titulo, { titulo = it }, label = { Text("O que é (ex.: Visita com João)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { escolherData() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Data: " + fData.format(Date(inicio)), color = TCores.Ciano)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { escolherHora(true) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("Início " + fHora.format(Date(inicio)), color = TCores.Ciano)
                    }
                    OutlinedButton(onClick = { escolherHora(false) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("Fim " + fHora.format(Date(fim)), color = TCores.Ciano)
                    }
                }
                OutlinedTextField(local, { local = it }, label = { Text("Local (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                erro?.let { Text(it, color = TCores.Vermelho, fontSize = 13.sp) }
                if (original != null) {
                    if (!confirmarApagar) {
                        TextButton(onClick = { confirmarApagar = true }) { Text("Apagar compromisso", color = TCores.Vermelho) }
                    } else {
                        Text("Apagar \"${original.titulo}\"? Não dá para desfazer.", color = TCores.Amarelo, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    runCatching { Agenda.apagar(context, original.id) }
                                        .onSuccess {
                                            Atividades.registrar(context, TipoAtividade.AGENDA, "Apagou da agenda: ${original.titulo}")
                                            aoSalvo()
                                        }
                                        .onFailure { erro = (it as? ErroIa)?.motivo ?: "Não consegui apagar." }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TCores.Vermelho),
                            ) { Text("Apagar") }
                            TextButton(onClick = { confirmarApagar = false }) { Text("Cancelar", color = TCores.Ciano) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (titulo.isBlank()) {
                        erro = "Escreva o que é o compromisso."
                    } else {
                        runCatching {
                            if (original == null) Agenda.criar(context, titulo, inicio, fim, false, local, 30)
                            else Agenda.alterar(context, original.id, titulo, inicio, fim, local)
                        }.onSuccess {
                            Atividades.registrar(context, TipoAtividade.AGENDA, (if (original == null) "Agendou: " else "Alterou: ") + titulo)
                            aoSalvo()
                        }.onFailure { erro = (it as? ErroIa)?.motivo ?: "Não consegui salvar." }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TCores.Ciano, contentColor = TCores.Fundo),
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = aoFechar) { Text("Fechar", color = TCores.Ciano) } },
    )
}
