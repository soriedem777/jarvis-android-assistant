package com.druk.lmplayground.trynnity

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Configurações do Trynnity (etapa 3). */
@Composable
fun ConfigScreen(
    aoVoltar: () -> Unit,
    aoModelos: () -> Unit,
    aoAvancado: () -> Unit,
    aoTermos: () -> Unit,
    aoPrivacidade: () -> Unit,
    aoExcluirTudo: () -> Unit,
) {
    val context = LocalContext.current
    TrynnityConfig.garantirCarregado(context)
    val escopo = rememberCoroutineScope()
    val salvar = { TrynnityConfig.salvar(context) }

    var aberto by remember { mutableStateOf<ProvedorIa?>(null) }
    val ordem by TrynnityConfig.ordem
    val desligados by TrynnityConfig.desligados

    var excluindo by remember { mutableStateOf(false) }
    var confirmacao by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .background(TCores.Fundo)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = aoVoltar) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = TCores.Ciano)
            }
            Text("CONFIGURAÇÕES", style = EstiloTitulo, fontSize = 18.sp, color = TCores.Branco,
                modifier = Modifier.semantics { heading() })
        }

        // ---------- IA na nuvem ----------
        PainelNeon {
            TituloSecao("IA na nuvem")
            Text(
                "A Trynnity tenta os provedores nesta ordem. Se um falhar (limite, falta de créditos ou erro), ela passa sozinha para o próximo. Toque no nome para colocar ou trocar a chave.",
                fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
            )
            ordem.forEachIndexed { i, p ->
                CartaoProvedor(
                    p = p,
                    posicao = i + 1,
                    primeiro = i == 0,
                    ultimo = i == ordem.lastIndex,
                    ativo = p !in desligados,
                    aberto = aberto == p,
                    aoAbrir = { aberto = if (aberto == p) null else p },
                )
            }
            LinhaChave("Enviar data, hora e bateria junto com a pergunta", TrynnityConfig.enviarContexto, salvar)
            Text(
                "As chaves ficam guardadas só neste celular, criptografadas. Entrar com a conta (sem chave) chega numa próxima versão.",
                fontSize = 12.sp, color = TCores.Cinza, lineHeight = 17.sp,
            )
        }

        // ---------- Modelo local ----------
        // Só na versão dev. Na versão pública (Play Store) a Trynnity usa apenas os
        // provedores oficiais, sem carregar modelos livres do celular.
        if (com.druk.lmplayground.BuildConfig.DEV) {
            PainelNeon {
                TituloSecao("Modelo local (offline)")
                Text(
                    "Sem internet, a Trynnity passa a usar um modelo salvo no celular.",
                    fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
                )
                LinhaChave("Usar o modelo do celular sem internet ou se a nuvem falhar", TrynnityConfig.usarLocalSemInternet, salvar)
                EscolhaModeloLocal(salvar)
                LinhaLink("Baixar ou trocar o modelo local", aoModelos)
                LinhaLink("Ajustes avançados do modelo e ferramentas", aoAvancado)
            }
        }

        // ---------- Memória ----------
        PainelMemoria(salvar)

        // ---------- Acessibilidade ----------
        PainelNeon {
            TituloSecao("Acessibilidade")
            var escala by TrynnityConfig.escalaTexto
            Text("Tamanho do texto: ${(escala * 100).toInt()}%", fontSize = 14.sp, color = TCores.Branco)
            Slider(
                value = escala,
                onValueChange = { escala = it },
                onValueChangeFinished = salvar,
                valueRange = 0.85f..1.5f,
                steps = 12,
                colors = SliderDefaults.colors(thumbColor = TCores.Ciano, activeTrackColor = TCores.Ciano),
                modifier = Modifier.semantics { },
            )
            LinhaChave("Reduzir animações e brilho", TrynnityConfig.reduzirAnimacoes, salvar)
            LinhaChave("Legendas do que a Trynnity fala", TrynnityConfig.legendas, salvar)
            LinhaChave("Vibrar quando estiver ouvindo", TrynnityConfig.vibrarAoOuvir, salvar)
            Text("O app funciona com o TalkBack do Android.", fontSize = 12.sp, color = TCores.Cinza)
        }

        // ---------- WhatsApp ----------
        PainelNeon {
            TituloSecao("WhatsApp")
            val temAcesso = WhatsApp.temAcesso(context)
            Text(
                "A Trynnity lê e responde o WhatsApp pelas notificações, sem automação por acessibilidade. É preciso autorizar o acesso às notificações do celular.",
                fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
            )
            LinhaChave("Ler e responder o WhatsApp", TrynnityConfig.whatsappLigado) {
                if (!TrynnityConfig.whatsappLigado.value) WhatsApp.limpar()
                salvar()
            }
            Text(
                if (temAcesso) "Acesso às notificações: autorizado." else "Acesso às notificações: ainda não autorizado.",
                fontSize = 13.sp, color = if (temAcesso) TCores.Ciano else TCores.Amarelo,
            )
            LinhaLink(if (temAcesso) "Rever acesso às notificações" else "Autorizar acesso às notificações") {
                WhatsApp.abrirAjustesAcesso(context)
            }
            Text(
                "As mensagens ficam só neste celular, na memória do app enquanto ele está aberto. Nada é enviado para fora.",
                fontSize = 12.sp, color = TCores.Cinza, lineHeight = 17.sp,
            )
        }

        // ---------- Privacidade ----------
        PainelNeon {
            TituloSecao("Privacidade")
            LinhaLink("Termos de Uso", aoTermos)
            LinhaLink("Política de Privacidade", aoPrivacidade)
        }

        // ---------- Minha conta ----------
        PainelNeon(corBorda = TCores.Vermelho.copy(alpha = 0.5f)) {
            TituloSecao("Minha conta", TCores.Vermelho.copy(alpha = 0.9f))
            if (!excluindo) {
                Text(
                    "Apaga para sempre seus dados deste celular: conversas, preferências, aceite dos termos e chave de API.",
                    fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
                )
                OutlinedButton(
                    onClick = { excluindo = true; confirmacao = "" },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Excluir minha conta", color = TCores.Vermelho) }
            } else {
                Text("Excluir tudo? Não dá para desfazer.", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TCores.Vermelho)
                Text(
                    "Vai ser apagado: conversas, documentos e memória, seu nome e preferências, o aceite dos termos e a chave de API. " +
                        "Modelos que você salvou numa pasta escolhida continuam lá; apague-os em Modelos, se quiser.",
                    fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
                )
                OutlinedTextField(
                    value = confirmacao,
                    onValueChange = { confirmacao = it },
                    label = { Text("Para confirmar, digite EXCLUIR") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Depois o celular pede sua digital, rosto ou PIN.", fontSize = 12.sp, color = TCores.Cinza)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { excluindo = false },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Cancelar", color = TCores.CinzaClaro) }
                    Button(
                        onClick = aoExcluirTudo,
                        enabled = confirmacao.trim().uppercase() == "EXCLUIR",
                        colors = ButtonDefaults.buttonColors(containerColor = TCores.Vermelho, contentColor = TCores.Branco),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Excluir tudo") }
                }
            }
        }
        Spacer(Modifier.size(16.dp))
    }
}

@Composable
private fun LinhaChave(texto: String, estado: MutableState<Boolean>, aoMudar: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .toggleable(value = estado.value, role = Role.Switch, onValueChange = { estado.value = it; aoMudar() }),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, fontSize = 15.sp, color = TCores.Branco, modifier = Modifier.weight(1f))
        Switch(
            checked = estado.value, onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = TCores.Ciano, checkedThumbColor = TCores.Fundo),
        )
    }
}

/** Lista os modelos de conversa baixados para escolher qual a Trynnity usa offline. */
@Composable
private fun EscolhaModeloLocal(salvar: () -> Unit) {
    val context = LocalContext.current
    var lista by remember { mutableStateOf<List<com.druk.lmplayground.storage.ModelFile>?>(null) }
    LaunchedEffect(Unit) {
        lista = withContext(Dispatchers.IO) { ModeloLocal.modelosDeConversa(context) }
    }
    var escolhido by TrynnityConfig.modeloLocal
    val modelos = lista
    when {
        modelos == null -> Text("Procurando modelos baixados…", fontSize = 13.sp, color = TCores.Cinza)
        modelos.isEmpty() -> Text(
            "Nenhum modelo baixado ainda. Toque em \"Baixar ou trocar o modelo local\". Os menores (cerca de 1 GB) respondem mais rápido.",
            fontSize = 13.sp, color = TCores.Amarelo, lineHeight = 18.sp,
        )
        else -> Column {
            Text("Modelo usado pela Trynnity no celular:", fontSize = 14.sp, color = TCores.CinzaClaro)
            val opcoes = listOf("" to "Automático (o menor, mais rápido)") +
                modelos.map { it.name to "${it.displayName} · ${android.text.format.Formatter.formatShortFileSize(context, it.sizeBytes)}" }
            opcoes.forEach { (arquivo, rotulo) ->
                val marcado = escolhido == arquivo
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(selected = marcado, role = Role.RadioButton, onClick = { escolhido = arquivo; salvar() }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = marcado, onClick = null,
                        colors = RadioButtonDefaults.colors(selectedColor = TCores.Ciano))
                    Text(rotulo, fontSize = 14.sp, color = TCores.Branco, modifier = Modifier.padding(start = 8.dp))
                }
            }
            Text("Modelos de 1 a 2 GB são os indicados para conversar e falar em tempo real.",
                fontSize = 12.sp, color = TCores.Cinza, lineHeight = 17.sp)
        }
    }
}

/** O que a Trynnity guardou porque você pediu. Tudo fica só neste celular. */
@Composable
private fun PainelMemoria(salvar: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { MemoriaTrynnity.carregar(context) }
    var confirmar by remember { mutableStateOf(false) }
    PainelNeon {
        TituloSecao("Memória")
        Text(
            "Diga \"Trynnity, lembre que…\" e ela guarda aqui. Fica só neste celular; nada de senhas ou números de documentos.",
            fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
        )
        LinhaChave("Usar a memória nas respostas", TrynnityConfig.usarMemoria, salvar)
        if (MemoriaTrynnity.itens.isEmpty()) {
            Text("Nada guardado ainda.", fontSize = 13.sp, color = TCores.Cinza)
        }
        MemoriaTrynnity.itens.toList().asReversed().forEach { item ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .border(1.dp, TCores.Verde.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(item.texto, fontSize = 14.sp, color = TCores.Branco, lineHeight = 19.sp,
                    modifier = Modifier.weight(1f).padding(vertical = 10.dp))
                IconButton(onClick = { MemoriaTrynnity.remover(context, item) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Apagar: ${item.texto}", tint = TCores.Vermelho)
                }
            }
        }
        if (MemoriaTrynnity.itens.isNotEmpty()) {
            if (!confirmar) {
                OutlinedButton(onClick = { confirmar = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Apagar toda a memória", color = TCores.Vermelho)
                }
            } else {
                Text("Apagar tudo o que a Trynnity guardou? Não dá para desfazer.", fontSize = 14.sp, color = TCores.Amarelo)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { MemoriaTrynnity.apagarTudo(context); confirmar = false },
                        colors = ButtonDefaults.buttonColors(containerColor = TCores.Vermelho),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Apagar tudo") }
                    OutlinedButton(onClick = { confirmar = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Cancelar", color = TCores.Ciano)
                    }
                }
            }
        }
    }
}

@Composable
private fun LinhaLink(texto: String, aoTocar: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .border(1.dp, TCores.Ciano.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = aoTocar)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, fontSize = 15.sp, color = TCores.Ciano, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TCores.Ciano)
    }
}

@Composable
private fun CartaoProvedor(
    p: ProvedorIa,
    posicao: Int,
    primeiro: Boolean,
    ultimo: Boolean,
    ativo: Boolean,
    aberto: Boolean,
    aoAbrir: () -> Unit,
) {
    val context = LocalContext.current
    val escopo = rememberCoroutineScope()
    var temChave by remember(p) { mutableStateOf(CofreChave.temChave(context, p)) }
    var chaveDigitada by remember(p) { mutableStateOf("") }
    var resultado by remember(p) { mutableStateOf<String?>(null) }
    var testando by remember(p) { mutableStateOf(false) }
    val modelos by TrynnityConfig.modelos
    var modeloEditado by remember(p, aberto) { mutableStateOf(modelos[p].orEmpty()) }

    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, if (aberto) TCores.Ciano else TCores.Ciano.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$posicao", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TCores.Ciano)
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClickLabel = "Configurar ${p.rotulo}", onClick = aoAbrir)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(p.rotulo, fontSize = 15.sp, color = if (ativo) TCores.Branco else TCores.Cinza)
                Text(
                    (if (p.gratis) "tem plano grátis" else "pago por uso") + " · " + (if (temChave) "chave salva" else "sem chave"),
                    fontSize = 12.sp, color = if (temChave) TCores.Verde else TCores.Cinza,
                )
            }
            IconButton(onClick = { TrynnityConfig.moverProvedor(context, p, true) }, enabled = !primeiro) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Subir ${p.rotulo} na ordem",
                    tint = if (primeiro) TCores.Cinza.copy(alpha = 0.3f) else TCores.Ciano)
            }
            IconButton(onClick = { TrynnityConfig.moverProvedor(context, p, false) }, enabled = !ultimo) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Descer ${p.rotulo} na ordem",
                    tint = if (ultimo) TCores.Cinza.copy(alpha = 0.3f) else TCores.Ciano)
            }
            Switch(
                checked = ativo,
                onCheckedChange = { TrynnityConfig.definirAtivo(context, p, it) },
                colors = SwitchDefaults.colors(checkedTrackColor = TCores.Ciano, checkedThumbColor = TCores.Fundo),
                modifier = Modifier.semantics { contentDescription = "Usar ${p.rotulo}" },
            )
        }
        if (aberto) {
            Text("Pegue a chave em ${p.ondePegarChave}", fontSize = 12.sp, color = TCores.CinzaClaro)
            OutlinedTextField(
                value = chaveDigitada,
                onValueChange = { chaveDigitada = it.trim(); resultado = null },
                label = { Text(if (temChave) "Trocar a chave" else "Chave de API") },
                placeholder = { Text("Cole sua chave aqui") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    if (chaveDigitada.length >= 10) {
                        CofreChave.salvar(context, p, chaveDigitada)
                        chaveDigitada = ""
                        temChave = true
                    }
                    val chave = CofreChave.ler(context, p).orEmpty()
                    testando = true
                    resultado = "Testando…"
                    escopo.launch {
                        val (mensagem, modelo) = ClienteIa.testarChave(p, chave)
                        resultado = mensagem
                        if (modelo != null && TrynnityConfig.modelos.value[p].isNullOrBlank()) {
                            TrynnityConfig.definirModelo(context, p, modelo)
                            modeloEditado = modelo
                        }
                        testando = false
                    }
                },
                enabled = !testando && (chaveDigitada.length >= 10 || temChave),
                colors = ButtonDefaults.buttonColors(containerColor = TCores.AzulEletrico, contentColor = TCores.Branco),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(if (chaveDigitada.length >= 10) "Salvar e testar" else "Testar conexão") }
            resultado?.let {
                Text(it, fontSize = 13.sp, color = TCores.Branco,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            OutlinedTextField(
                value = modeloEditado,
                onValueChange = { modeloEditado = it },
                label = { Text("Modelo (vazio = escolher sozinha)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { TrynnityConfig.definirModelo(context, p, modeloEditado); resultado = "Modelo salvo." },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text("Salvar modelo", color = TCores.Ciano) }
                if (temChave) {
                    OutlinedButton(
                        onClick = { CofreChave.remover(context, p); temChave = false; resultado = "Chave removida." },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Remover chave", color = TCores.Vermelho) }
                }
            }
        }
    }
}
