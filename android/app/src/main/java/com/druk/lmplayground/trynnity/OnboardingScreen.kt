package com.druk.lmplayground.trynnity

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.druk.lmplayground.R

/**
 * Primeiro acesso (LGPD): a caixa de aceite vem desmarcada e o botão
 * "Começar" fica bloqueado até a pessoa marcar.
 */
@Composable
fun OnboardingScreen(
    aoAbrirTermos: () -> Unit,
    aoAbrirPrivacidade: () -> Unit,
    aoComecar: (nome: String) -> Unit,
) {
    var nome by rememberSaveable { mutableStateOf("") }
    var aceito by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(TCores.Fundo)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        Box(Modifier.fillMaxWidth().height(340.dp)) {
            Image(
                painter = painterResource(R.drawable.trynnity_guardia),
                contentDescription = "Trynnity, guardiã androide de armadura preta com cérebro holográfico",
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(0f, -0.75f),
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, TCores.Fundo)))
            )
        }

        Column(
            Modifier.padding(horizontal = 20.dp).offset(y = (-32).dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("TRYNNITY IA", style = EstiloTitulo, fontSize = 26.sp, color = TCores.Branco)
            Text(
                "Antes de começar, veja como seus dados são usados.",
                fontSize = 15.sp, color = TCores.CinzaClaro,
            )

            OutlinedTextField(
                value = nome,
                onValueChange = { nome = it.take(40) },
                label = { Text("Como a Trynnity deve chamar você?") },
                placeholder = { Text("Ex.: Comandante") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            PainelNeon {
                TituloSecao("Seus dados, resumido")
                listOf(
                    "Conversas, memória e rotinas ficam guardadas só neste celular.",
                    "Agenda, contatos e localização só com a sua permissão, que pode ser retirada a qualquer momento.",
                    "Quando usa a IA na nuvem, o texto do pedido vai para o provedor que você escolher.",
                    "A IA pode errar. Confira o que for importante, principalmente saúde, dinheiro e leis.",
                    "Você pode apagar tudo nas Configurações.",
                ).forEach { item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•", color = TCores.Ciano, fontSize = 14.sp)
                        Text(item, color = TCores.Branco.copy(alpha = 0.85f), fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }

            val estiloLink = TextLinkStyles(
                SpanStyle(color = TCores.Ciano, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline)
            )
            val textoAceite = buildAnnotatedString {
                append("Li e concordo com os ")
                withLink(LinkAnnotation.Clickable("termos", estiloLink) { aoAbrirTermos() }) { append("Termos de Uso") }
                append(" e a ")
                withLink(LinkAnnotation.Clickable("privacidade", estiloLink) { aoAbrirPrivacidade() }) { append("Política de Privacidade") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = aceito,
                    onCheckedChange = { aceito = it },
                    colors = CheckboxDefaults.colors(checkedColor = TCores.Ciano, uncheckedColor = TCores.CinzaClaro),
                    modifier = Modifier.semantics {
                        contentDescription = "Li e concordo com os Termos de Uso e a Política de Privacidade"
                    },
                )
                Text(textoAceite, color = TCores.Branco, fontSize = 15.sp, lineHeight = 21.sp)
            }

            Button(
                onClick = { if (aceito) aoComecar(nome) },
                enabled = aceito,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TCores.AzulEletrico,
                    contentColor = TCores.Branco,
                    disabledContainerColor = Color(0xFF0B1118),
                    disabledContentColor = TCores.Cinza,
                ),
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) {
                Text("Começar", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            if (!aceito) {
                Text(
                    "Marque a caixa acima para continuar.",
                    color = TCores.CinzaClaro,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
