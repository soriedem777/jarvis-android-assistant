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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.druk.lmplayground.R
import java.util.Calendar

private data class AcaoRapida(
    val nome: String,
    val descricao: String,
    val icone: ImageVector,
    val cor: Color,
    val emBreve: Boolean,
    val aoTocar: () -> Unit,
)

/** Painel principal do Trynnity (tela A da referência). */
@Composable
fun PainelScreen(
    nome: String,
    aoConversar: () -> Unit,
    aoModoLive: () -> Unit,
    aoModelos: () -> Unit,
    aoConfiguracoes: () -> Unit,
    aoEmBreve: (String) -> Unit,
) {
    val hora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val saudacao = when (hora) {
        in 5..11 -> "Bom dia"
        in 12..17 -> "Boa tarde"
        else -> "Boa noite"
    }

    val acoes = listOf(
        AcaoRapida("Conversar por texto", "Nuvem com troca automática", Icons.Outlined.Forum, TCores.Ciano, false, aoConversar),
        AcaoRapida("Modelo local", "Baixar e escolher (offline)", Icons.Outlined.Memory, TCores.Verde, false, aoModelos),
        AcaoRapida("Rotinas", "Sempre que… · Automático", Icons.Outlined.Sync, TCores.Roxo, true) { aoEmBreve("Rotinas") },
        AcaoRapida("Agenda", "Compromissos · Lembretes", Icons.Outlined.CalendarMonth, TCores.Amarelo, true) { aoEmBreve("Agenda") },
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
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
                }
                IconButton(onClick = aoConfiguracoes) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Configurações", tint = TCores.Ciano)
                }
            }

            // Saudação
            PainelNeon {
                Text(
                    "$saudacao, $nome".uppercase(), style = EstiloTitulo, fontSize = 15.sp, color = TCores.Branco,
                )
                Text(
                    "Toque no microfone para falar comigo por voz, ou escolha uma ação abaixo.",
                    fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp,
                )
            }

            // Guardiã
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(460.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, TCores.Ciano.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.trynnity_guardia),
                    contentDescription = "Trynnity, guardiã androide de armadura preta e capa longa, com cérebro holográfico azul sobre a mão",
                    contentScale = ContentScale.Crop,
                    alignment = BiasAlignment(0f, -0.6f),
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, TCores.Fundo.copy(alpha = 0.92f))))
                )
                Text(
                    "Versão de teste 0.1",
                    fontSize = 12.sp, color = TCores.Ciano,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                        .border(1.dp, TCores.Ciano.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            // Ações rápidas
            TituloSecao("Ações rápidas")
            acoes.chunked(2).forEach { linha ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    linha.forEach { acao -> CartaoAcao(acao, Modifier.weight(1f)) }
                }
            }

            // Aviso honesto do que ainda falta
            PainelNeon(corBorda = TCores.Amarelo.copy(alpha = 0.5f)) {
                TituloSecao("Em construção", TCores.Amarelo)
                Text(
                    "Rotinas e memória, agenda, notícias, mapa de alertas e saúde do celular chegam nas próximas versões.",
                    fontSize = 13.sp, color = TCores.CinzaClaro, lineHeight = 19.sp,
                )
            }
            Spacer(Modifier.height(24.dp))
        }

        BarraTrynnity(
            selecionada = AbaTrynnity.INICIO,
            aoInicio = {},
            aoRotinas = { aoEmBreve("Rotinas") },
            aoMicrofone = aoModoLive,
            aoNoticias = { aoEmBreve("Notícias") },
            aoMais = aoConfiguracoes,
        )
    }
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
