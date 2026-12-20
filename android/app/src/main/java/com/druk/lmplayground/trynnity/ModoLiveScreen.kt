package com.druk.lmplayground.trynnity

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.druk.lmplayground.R

/** Modo Live: conversa por voz com a Trynnity (etapa 5). */
@Composable
fun ModoLiveScreen(
    aoVoltar: () -> Unit,
    aoTeclado: () -> Unit,
    aoAbrirOffline: () -> Unit,
    rotinaId: Long = 0,
) {
    val context = LocalContext.current
    TrynnityConfig.garantirCarregado(context)
    HistoricoConversa.carregar(context)
    val voz = remember { VozLive(context.applicationContext) }
    DisposableEffect(Unit) {
        voz.iniciar()
        if (rotinaId > 0) voz.executarRotina(rotinaId)
        onDispose { voz.encerrar() }
    }
    val estado by voz.estado
    val parcial by voz.parcial
    val aviso by voz.aviso

    val pedirMicrofone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            voz.tocarMicrofone()
        } else {
            voz.aviso.value = "Sem a permissão do microfone, use o teclado."
        }
    }
    val aoTocarMicrofone = {
        val temPermissao = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (temPermissao) voz.tocarMicrofone() else pedirMicrofone.launch(Manifest.permission.RECORD_AUDIO)
    }

    val (rotulo, dica, cor) = when (estado) {
        EstadoLive.PARADO -> Triple("Pronta", "Toque no microfone e fale.", TCores.Ciano)
        EstadoLive.OUVINDO -> Triple("Ouvindo…", "Fale naturalmente. Toque para terminar.", TCores.Ciano)
        EstadoLive.PENSANDO -> Triple("Pensando…", "Preparando a resposta. Toque no microfone para cancelar.", Color(0xFFA99CFF))
        EstadoLive.FALANDO -> Triple("Falando…", "Toque no microfone para interromper e falar.", TCores.Verde)
        EstadoLive.PAUSADO -> Triple("Pausada", "Ela não está ouvindo. Toque no microfone para voltar.", TCores.Cinza)
    }
    val animado = !TrynnityConfig.reduzirAnimacoes.value &&
        (estado == EstadoLive.OUVINDO || estado == EstadoLive.FALANDO)
    val pulso = rememberInfiniteTransition(label = "pulso")
    val escala by pulso.animateFloat(
        initialValue = 1f, targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "escala",
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF04213A), TCores.Fundo, TCores.Fundo)))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = aoVoltar) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = TCores.Ciano)
            }
            Text("MODO LIVE", style = EstiloTitulo, fontSize = 18.sp, color = TCores.Branco,
                modifier = Modifier.weight(1f).semantics { heading() })
            Text(
                "● AO VIVO", fontSize = 11.sp, color = TCores.Branco,
                modifier = Modifier
                    .padding(end = 12.dp)
                    .border(1.dp, TCores.Vermelho, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(20.dp))
                    .border(1.dp, cor.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            ) {
                // Guardiã bem escura ao fundo; na frente, o núcleo de energia animado.
                Image(
                    painter = painterResource(R.drawable.trynnity_guardia),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = BiasAlignment(0f, -0.7f),
                    alpha = 0.22f,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(Modifier.fillMaxSize().background(
                    Brush.radialGradient(listOf(Color.Transparent, Color(0xEE020609)))
                ))
                NucleoVivo(
                    estado = estado,
                    nivel = voz.nivel.floatValue,
                    modifier = Modifier.fillMaxSize().semantics { contentDescription = "Núcleo da Trynnity: $rotulo" },
                )
            }

            // Estado atual
            PainelNeon(corBorda = cor.copy(alpha = 0.6f)) {
                Text(rotulo.uppercase(), style = EstiloTitulo, fontSize = 14.sp, color = cor,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Text(dica, fontSize = 14.sp, color = TCores.CinzaClaro, lineHeight = 20.sp)
                aviso?.let { Text(it, fontSize = 13.sp, color = TCores.Amarelo, lineHeight = 19.sp) }
            }

            // Legenda ao vivo
            if (TrynnityConfig.legendas.value) {
                PainelNeon {
                    TituloSecao("Legenda ao vivo")
                    val ultimos = HistoricoConversa.itens.takeLast(4)
                    if (ultimos.isEmpty() && parcial.isBlank()) {
                        Text("O que vocês falarem aparece aqui.", fontSize = 13.sp, color = TCores.Cinza)
                    }
                    ultimos.forEach { item ->
                        val meu = item.papel == "user"
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = if (meu) Alignment.End else Alignment.Start) {
                            Text(
                                (if (meu) "Você: " else "Trynnity: ") + textoParaFala(item.texto),
                                fontSize = 15.sp, lineHeight = 21.sp,
                                color = if (meu) TCores.Branco else TCores.Verde.copy(alpha = 0.95f),
                                modifier = Modifier.widthIn(max = 320.dp),
                            )
                            if (item.semNuvem) {
                                OutlinedButton(onClick = aoAbrirOffline) { Text("Abrir configurações", color = TCores.Ciano) }
                            }
                        }
                    }
                    if (parcial.isNotBlank()) {
                        Text("Você: $parcial…", fontSize = 15.sp, color = TCores.Cinza,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                }
            }
        }

        // Controles
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BotaoRedondo(Icons.Outlined.Pause, "Pausar", enabled = estado != EstadoLive.PAUSADO && estado != EstadoLive.PARADO) { voz.pausar() }
            Box(
                Modifier
                    .size(84.dp)
                    .scale(if (animado) escala else 1f)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(cor.copy(alpha = 0.9f), TCores.Fundo2)))
                    .border(2.dp, cor, CircleShape)
                    .clickable(role = Role.Button, onClickLabel = rotulo, onClick = aoTocarMicrofone),
                contentAlignment = Alignment.Center,
            ) {
                val icone = when (estado) {
                    EstadoLive.PENSANDO -> Icons.Outlined.HourglassTop
                    EstadoLive.FALANDO -> Icons.Outlined.RecordVoiceOver
                    EstadoLive.PAUSADO -> Icons.Outlined.MicOff
                    else -> Icons.Outlined.Mic
                }
                Icon(icone, contentDescription = "Microfone: $rotulo", tint = TCores.Branco, modifier = Modifier.size(36.dp))
            }
            BotaoRedondo(Icons.Outlined.Keyboard, "Escrever", enabled = true, aoTocar = aoTeclado)
        }
    }
}

@Composable
private fun BotaoRedondo(
    icone: androidx.compose.ui.graphics.vector.ImageVector,
    rotulo: String,
    enabled: Boolean,
    aoTocar: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = aoTocar,
            enabled = enabled,
            modifier = Modifier.size(56.dp).border(1.dp, TCores.Ciano.copy(alpha = if (enabled) 0.6f else 0.2f), CircleShape),
        ) {
            Icon(icone, contentDescription = rotulo, tint = if (enabled) TCores.Ciano else TCores.Cinza.copy(alpha = 0.5f))
        }
        Text(rotulo, fontSize = 11.sp, color = TCores.Cinza)
    }
}
