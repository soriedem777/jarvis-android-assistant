package com.druk.lmplayground.trynnity

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.druk.lmplayground.R
import kotlinx.coroutines.delay
import java.util.Calendar

private data class AcaoRapida(
    val nome: String,
    val descricao: String,
    val icone: ImageVector,
    val cor: Color,
    val emBreve: Boolean,
    val aoTocar: () -> Unit,
)

/** Painel principal do Trynnity (tela A da referência), só com dados reais. */
@Composable
fun PainelScreen(
    nome: String,
    aoConversar: () -> Unit,
    aoModoLive: () -> Unit,
    aoModelos: () -> Unit,
    aoConfiguracoes: () -> Unit,
    aoMapa: () -> Unit,
    aoNoticias: () -> Unit,
    aoRotinas: () -> Unit,
    aoAgenda: () -> Unit,
    aoEmBreve: (String) -> Unit,
) {
    val context = LocalContext.current
    TrynnityConfig.garantirCarregado(context)
    Atividades.carregar(context)
    val hora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val saudacao = when (hora) {
        in 5..11 -> "Bom dia"
        in 12..17 -> "Boa tarde"
        else -> "Boa noite"
    }
    var status by remember { mutableStateOf(StatusCelular.ler(context)) }
    var situacao by remember { mutableStateOf(DadosMundo.ultimaSituacao()) }
    LaunchedEffect(Unit) {
        situacao = runCatching { DadosMundo.situacao(context) }.getOrNull() ?: situacao
    }
    LaunchedEffect(Unit) {
        while (true) { status = StatusCelular.ler(context); delay(30_000) }
    }

    val acoes = listOf(
        AcaoRapida("Conversar", "Texto · nuvem ou offline", Icons.Outlined.Forum, TCores.Ciano, false, aoConversar),
        AcaoRapida("Notícias", "Google · seus sites · ouvir", Icons.Outlined.Newspaper, TCores.AzulNeon, false, aoNoticias),
        AcaoRapida("Mapa de alertas", "Terremotos · tempestades", Icons.Outlined.Public, TCores.Vermelho, false, aoMapa),
        AcaoRapida("Modelo local", "Baixar e escolher (offline)", Icons.Outlined.Memory, TCores.Verde, false, aoModelos),
        AcaoRapida("Rotinas", "Sempre que… · Automático", Icons.Outlined.Sync, TCores.Roxo, false, aoRotinas),
        AcaoRapida("Agenda", "Ver · agendar · alterar", Icons.Outlined.CalendarMonth, TCores.Amarelo, false, aoAgenda),
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF06223A), TCores.Fundo, TCores.Fundo)))
    ) {
        Column(
            Modifier
                .weight(1f)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Cabeçalho
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = TCores.Ciano, modifier = Modifier.size(36.dp))
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("TRYNNITY IA", style = EstiloTitulo, fontSize = 17.sp, color = TCores.Branco,
                        modifier = Modifier.semantics { heading() })
                    Text("ASSISTENTE DE VOZ", style = EstiloTitulo, fontSize = 9.sp, color = TCores.Cinza)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Bem-vindo de volta", fontSize = 11.sp, color = TCores.Cinza)
                    Text(nome, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TCores.Branco)
                    Text(
                        if (status.internet != "sem internet") "● Online" else "● Offline",
                        fontSize = 11.sp, color = if (status.internet != "sem internet") TCores.Verde else TCores.Amarelo,
                    )
                }
                IconButton(onClick = aoConfiguracoes) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Configurações", tint = TCores.Ciano)
                }
            }

            // Saudação
            PainelNeon {
                Text(saudacao, fontSize = 13.sp, color = TCores.CinzaClaro)
                Text(nome, style = EstiloTitulo, fontSize = 22.sp, color = TCores.Branco)
                Text(
                    "Toque no microfone para falar comigo, ou escolha uma ação abaixo.",
                    fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
                )
            }

            // Guardiã + status do celular
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(340.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, TCores.Ciano.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                ) {
                    Image(
                        painter = painterResource(R.drawable.trynnity_guardia),
                        contentDescription = "Trynnity, guardiã androide de armadura preta e capa longa, com cérebro holográfico azul sobre a mão",
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(0f, -0.5f),
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier.fillMaxWidth().height(90.dp).align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, TCores.Fundo.copy(alpha = 0.92f))))
                    )
                    Text(
                        if (com.druk.lmplayground.BuildConfig.DEV) "DEV · teste 0.3" else "Versão de teste 0.3",
                        fontSize = 11.sp,
                        color = if (com.druk.lmplayground.BuildConfig.DEV) TCores.Amarelo else TCores.Ciano,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                            .border(1.dp, TCores.Ciano.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                PainelNeon(Modifier.weight(1f).height(340.dp)) {
                    TituloSecao("Status do celular")
                    LinhaStatus("Bateria", status.bateria, status.corBateria)
                    LinhaStatus("Espaço livre", status.espaco, status.corEspaco)
                    LinhaStatus("Internet", status.internet, if (status.internet == "sem internet") TCores.Amarelo else TCores.Verde)
                    LinhaStatus("IA", status.ia, TCores.Verde)
                    LinhaStatus("Segurança Android", status.patch, status.corPatch)
                    Text("Dados reais do aparelho.", fontSize = 10.sp, color = TCores.Cinza)
                }
            }

            // Mapa
            PainelNeon {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TituloSecao("Mapa de alertas", TCores.Ciano)
                    Spacer(Modifier.weight(1f))
                    Text(
                        situacao?.let { "${it.terremotos.size} terremotos · ${it.tempestades.size} tempestades" } ?: "carregando…",
                        fontSize = 11.sp, color = TCores.CinzaClaro,
                    )
                }
                MapaMundi(situacao, regiao = false, modifier = Modifier.fillMaxWidth().height(170.dp), aoTocar = aoMapa)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    PontoLegenda(TCores.Vermelho, "Terremoto")
                    PontoLegenda(Color(0xFF39A0FF), "Tempestade")
                    PontoLegenda(TCores.Verde, "Você")
                }
            }

            // Atividades recentes (reais)
            PainelNeon {
                TituloSecao("Atividades recentes")
                if (Atividades.itens.isEmpty()) {
                    Text("Nada ainda. Converse com a Trynnity e o que ela fizer aparece aqui.", fontSize = 13.sp, color = TCores.CinzaClaro)
                }
                Atividades.itens.take(4).forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val (icone, cor) = iconeAtividade(a.tipo)
                        Icon(icone, contentDescription = null, tint = cor, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.size(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.texto, fontSize = 13.sp, color = TCores.Branco)
                            Text(Atividades.haQuanto(a.quando), fontSize = 11.sp, color = TCores.Cinza)
                        }
                    }
                }
            }

            // Ações rápidas
            TituloSecao("Ações rápidas")
            acoes.chunked(2).forEach { linha ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    linha.forEach { acao -> CartaoAcao(acao, Modifier.weight(1f)) }
                }
            }

            // Barra "Olá, Trynnity"
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(TCores.Fundo2)
                    .border(1.dp, TCores.Ciano.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    .clickable(role = Role.Button, onClick = aoModoLive)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = TCores.Roxo, modifier = Modifier.size(32.dp))
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Olá, Trynnity!", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TCores.Branco)
                    Text("Como posso ajudar?", fontSize = 12.sp, color = TCores.CinzaClaro, maxLines = 1)
                }
                Text(
                    "Falar", fontSize = 13.sp, color = TCores.Ciano,
                    modifier = Modifier
                        .border(1.dp, TCores.Ciano, RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
        }

        BarraTrynnity(
            selecionada = AbaTrynnity.INICIO,
            aoInicio = {},
            aoRotinas = aoRotinas,
            aoMicrofone = aoModoLive,
            aoNoticias = aoNoticias,
            aoMais = aoConfiguracoes,
        )
    }
}

@Composable
private fun LinhaStatus(rotulo: String, valor: String, cor: Color) {
    Column {
        Text(rotulo, fontSize = 11.sp, color = TCores.Cinza)
        Text(valor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cor, lineHeight = 17.sp)
    }
}

@Composable
private fun PontoLegenda(cor: Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(cor))
        Spacer(Modifier.size(5.dp))
        Text(texto, fontSize = 11.sp, color = TCores.CinzaClaro)
    }
}

private fun iconeAtividade(t: TipoAtividade): Pair<ImageVector, Color> = when (t) {
    TipoAtividade.NUVEM -> Icons.Outlined.Cloud to TCores.Ciano
    TipoAtividade.CELULAR -> Icons.Outlined.Memory to TCores.Verde
    TipoAtividade.MEMORIA -> Icons.Outlined.Bookmark to TCores.Roxo
    TipoAtividade.FALHA -> Icons.Outlined.ErrorOutline to TCores.Amarelo
    TipoAtividade.NOTICIAS -> Icons.Outlined.Newspaper to TCores.AzulNeon
    TipoAtividade.MAPA -> Icons.Outlined.Public to TCores.Vermelho
    TipoAtividade.AGENDA -> Icons.Outlined.CalendarMonth to TCores.Amarelo
    TipoAtividade.ROTINA -> Icons.Outlined.Sync to TCores.Roxo
    TipoAtividade.WHATSAPP -> Icons.Outlined.Forum to TCores.Verde
}

@Composable
private fun CartaoAcao(acao: AcaoRapida, modifier: Modifier) {
    Column(
        modifier
            .heightIn(min = 108.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(TCores.Fundo2.copy(alpha = 0.85f))
            .border(1.dp, TCores.Ciano.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = acao.aoTocar)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(acao.icone, contentDescription = null, tint = acao.cor, modifier = Modifier.size(26.dp))
            if (acao.emBreve) {
                Spacer(Modifier.weight(1f))
                Text(
                    "em breve", fontSize = 10.sp, color = TCores.Amarelo,
                    modifier = Modifier
                        .border(1.dp, TCores.Amarelo.copy(alpha = 0.5f), CircleShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Text(acao.nome, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TCores.Branco)
        Text(acao.descricao, fontSize = 11.sp, color = TCores.Cinza, lineHeight = 15.sp)
    }
}
