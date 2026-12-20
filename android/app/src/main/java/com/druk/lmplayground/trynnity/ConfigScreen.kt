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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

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

    var provedor by TrynnityConfig.provedor
    var chaveDigitada by remember { mutableStateOf("") }
    var temChave by remember(provedor) { mutableStateOf(CofreChave.temChave(context, provedor)) }
    var resultadoTeste by remember { mutableStateOf<String?>(null) }
    var testando by remember { mutableStateOf(false) }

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                TituloSecao("IA na nuvem")
                Spacer(Modifier.weight(1f))
                Text(
                    if (temChave) "● Chave salva" else "Sem chave",
                    fontSize = 12.sp, color = if (temChave) TCores.Verde else TCores.Cinza,
                )
            }
            Text(
                "Com internet, a Trynnity usa a nuvem com a sua chave de API. A chave fica guardada só neste celular, criptografada.",
                fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
            )
            Text("Provedor", fontSize = 13.sp, color = TCores.CinzaClaro)
            ProvedorIa.entries.forEach { p ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(selected = provedor == p, role = Role.RadioButton, onClick = {
                            provedor = p; salvar(); resultadoTeste = null; chaveDigitada = ""
                        }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = provedor == p, onClick = null,
                        colors = RadioButtonDefaults.colors(selectedColor = TCores.Ciano))
                    Spacer(Modifier.size(8.dp))
                    Text(p.rotulo, fontSize = 15.sp, color = TCores.Branco)
                }
            }
            OutlinedTextField(
                value = chaveDigitada,
                onValueChange = { chaveDigitada = it.trim(); resultadoTeste = null },
                label = { Text(if (temChave) "Trocar a chave de API" else "Chave de API") },
                placeholder = { Text("Cole sua chave aqui") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        CofreChave.salvar(context, provedor, chaveDigitada)
                        chaveDigitada = ""; temChave = true; resultadoTeste = "Chave salva."
                    },
                    enabled = chaveDigitada.length >= 10,
                    colors = ButtonDefaults.buttonColors(containerColor = TCores.AzulEletrico, contentColor = TCores.Branco),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text("Salvar") }
                OutlinedButton(
                    onClick = {
                        val chave = chaveDigitada.ifBlank { CofreChave.ler(context, provedor).orEmpty() }
                        testando = true; resultadoTeste = "Testando…"
                        escopo.launch {
                            resultadoTeste = TesteConexao.testar(provedor, chave)
                            testando = false
                        }
                    },
                    enabled = !testando && (chaveDigitada.length >= 10 || temChave),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text("Testar conexão", color = TCores.Ciano) }
            }
            resultadoTeste?.let {
                Text(it, fontSize = 13.sp, color = TCores.Branco,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (temChave) {
                Text(
                    "Remover chave",
                    fontSize = 14.sp, color = TCores.Vermelho.copy(alpha = 0.9f),
                    modifier = Modifier
                        .clickable(role = Role.Button) {
                            CofreChave.remover(context, provedor); temChave = false; resultadoTeste = "Chave removida."
                        }
                        .padding(vertical = 8.dp),
                )
            }
            Text(
                "Entrar com a conta da OpenAI ou do Google chega numa próxima versão. Por enquanto, use a chave de API.",
                fontSize = 12.sp, color = TCores.Cinza, lineHeight = 17.sp,
            )
        }

        // ---------- Modelo local ----------
        PainelNeon {
            TituloSecao("Modelo local (offline)")
            Text(
                "Sem internet, a Trynnity passa a usar um modelo salvo no celular.",
                fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
            )
            LinhaChave("Usar o modelo local quando ficar sem internet", TrynnityConfig.usarLocalSemInternet, salvar)
            LinhaLink("Baixar ou trocar o modelo local", aoModelos)
            LinhaLink("Ajustes avançados do modelo e ferramentas", aoAvancado)
        }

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
