package com.druk.lmplayground.trynnity

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Cores da identidade visual do Trynnity. */
object TCores {
    val Fundo = Color(0xFF020609)
    val Fundo2 = Color(0xFF06121B)
    val Ciano = Color(0xFF00CFFF)
    val AzulEletrico = Color(0xFF087BFF)
    val AzulNeon = Color(0xFF00A8FF)
    val Verde = Color(0xFF00E5A0)
    val Branco = Color(0xFFF4F8FF)
    val Cinza = Color(0xFF8795A5)
    val CinzaClaro = Color(0xFFAEBBCB)
    val Vermelho = Color(0xFFFF1744)
    val Amarelo = Color(0xFFFFC400)
    val Roxo = Color(0xFF7866FF)
}

/** Título em maiúsculas espaçadas, no estilo HUD. */
val EstiloTitulo = TextStyle(fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)

@Composable
fun TituloSecao(texto: String, cor: Color = TCores.Ciano) {
    Text(texto.uppercase(), style = EstiloTitulo, fontSize = 12.sp, color = cor)
}

/** Painel escuro com borda neon. */
@Composable
fun PainelNeon(
    modifier: Modifier = Modifier,
    corBorda: Color = TCores.Ciano.copy(alpha = 0.35f),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(TCores.Fundo2.copy(alpha = 0.85f))
            .border(1.dp, corBorda, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

enum class AbaTrynnity { INICIO, ROTINAS, NOTICIAS, MAIS }

/** Barra de navegação de baixo, com o microfone grande no centro. */
@Composable
fun BarraTrynnity(
    selecionada: AbaTrynnity,
    aoInicio: () -> Unit,
    aoRotinas: () -> Unit,
    aoMicrofone: () -> Unit,
    aoNoticias: () -> Unit,
    aoMais: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(TCores.Fundo2.copy(alpha = 0.95f))
            .navigationBarsPadding()
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(TCores.Ciano.copy(alpha = 0.3f)))
        Row(
            Modifier.fillMaxWidth().height(76.dp).padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ItemBarra("Início", Icons.Outlined.Home, selecionada == AbaTrynnity.INICIO, aoInicio)
            ItemBarra("Rotinas", Icons.Outlined.Sync, selecionada == AbaTrynnity.ROTINAS, aoRotinas)
            Box(
                Modifier
                    .offset(y = (-18).dp)
                    .size(66.dp)
                    .shadow(18.dp, CircleShape, ambientColor = TCores.Ciano, spotColor = TCores.Ciano)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(TCores.AzulEletrico, TCores.Fundo2)))
                    .border(2.dp, TCores.Ciano, CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "Falar com a Trynnity", onClick = aoMicrofone),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Mic, contentDescription = "Falar com a Trynnity", tint = TCores.Branco, modifier = Modifier.size(28.dp))
            }
            ItemBarra("Notícias", Icons.Outlined.Newspaper, selecionada == AbaTrynnity.NOTICIAS, aoNoticias)
            ItemBarra("Mais", Icons.Outlined.MoreHoriz, selecionada == AbaTrynnity.MAIS, aoMais)
        }
    }
}

@Composable
private fun ItemBarra(rotulo: String, icone: ImageVector, ativo: Boolean, aoTocar: () -> Unit) {
    val cor = if (ativo) TCores.Ciano else TCores.Cinza
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Tab, onClick = aoTocar)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icone, contentDescription = null, tint = cor, modifier = Modifier.size(22.dp))
        Text(rotulo, color = cor, fontSize = 11.sp)
    }
}
