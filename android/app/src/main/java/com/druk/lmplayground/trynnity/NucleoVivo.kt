package com.druk.lmplayground.trynnity

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Um "neurônio" da rede em volta do núcleo, em coordenadas relativas ao centro (-1..1). */
private data class Neuronio(val x: Float, val y: Float, val fase: Float)

private val NEURONIOS: List<Neuronio> = Random(7).let { r ->
    List(30) {
        val ang = r.nextFloat() * 2f * PI.toFloat()
        val raio = 0.55f + r.nextFloat() * 0.6f
        Neuronio(cos(ang) * raio, sin(ang) * raio * 0.95f, r.nextFloat() * 6.28f)
    }
}

/** Cada neurônio liga aos dois mais próximos. */
private val LIGACOES: List<Pair<Int, Int>> = buildList {
    NEURONIOS.forEachIndexed { i, a ->
        NEURONIOS.indices.filter { it != i }
            .sortedBy { j -> hypot(NEURONIOS[j].x - a.x, NEURONIOS[j].y - a.y) }
            .take(2)
            .forEach { j -> if (none { (p, q) -> (p == j && q == i) }) add(i to j) }
    }
}

/**
 * Núcleo animado da Trynnity no Modo Live: esfera de energia, anéis girando,
 * raios e uma rede de neurônios que pisca. A cor e a agitação mudam com o estado:
 * ouvindo (ciano), pensando (roxo), falando (laranja), parada (azul apagado).
 * [nivel] = volume da voz captada (0..1).
 */
@Composable
fun NucleoVivo(estado: EstadoLive, nivel: Float, modifier: Modifier = Modifier) {
    val reduzir = TrynnityConfig.reduzirAnimacoes.value
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(reduzir) {
        if (reduzir) return@LaunchedEffect
        val inicio = withFrameNanos { it }
        while (true) withFrameNanos { agora -> t = (agora - inicio) / 1_000_000_000f }
    }

    val corNucleo = when (estado) {
        EstadoLive.OUVINDO -> Color(0xFF00CFFF)
        EstadoLive.PENSANDO -> Color(0xFFA99CFF)
        EstadoLive.FALANDO -> Color(0xFFFF7A1A)
        else -> Color(0xFF2A6A9A)
    }
    val atividade = when (estado) {
        EstadoLive.OUVINDO -> 0.55f + 0.45f * nivel
        EstadoLive.PENSANDO -> 0.8f
        EstadoLive.FALANDO -> 1f
        else -> 0.15f
    }
    val velocidade = when (estado) {
        EstadoLive.PENSANDO -> 2.2f
        EstadoLive.FALANDO -> 1.5f
        EstadoLive.OUVINDO -> 1.2f
        else -> 0.35f
    }

    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height * 0.46f)
        val r = min(size.width, size.height) * 0.42f
        val tt = t * velocidade
        // Fala: "voz" sintética para o núcleo pulsar no ritmo
        val voz = when (estado) {
            EstadoLive.FALANDO -> (0.5f + 0.5f * sin(t * 11f) * sin(t * 3.7f + 1f)).coerceIn(0f, 1f)
            EstadoLive.OUVINDO -> nivel
            else -> 0f
        }

        neuronios(c, r * 1.15f, tt, atividade, corNucleo)
        aneis(c, r, tt, atividade, corNucleo)
        if (atividade > 0.5f && !reduzir) raios(c, r, t, atividade, corNucleo)
        esfera(c, r, tt, voz, atividade, corNucleo)
        onda(t, voz, atividade, corNucleo)
    }
}

internal fun DrawScope.neuronios(c: Offset, escala: Float, t: Float, atividade: Float, cor: Color) {
    fun pos(n: Neuronio) = Offset(c.x + n.x * escala, c.y + n.y * escala * 0.9f)
    LIGACOES.forEach { (i, j) ->
        val a = NEURONIOS[i]; val b = NEURONIOS[j]
        val brilho = (0.08f + atividade * 0.45f * (0.5f + 0.5f * sin(t * 2.5f + a.fase + b.fase))).coerceIn(0f, 1f)
        drawLine(Color(0xFF00A8FF).copy(alpha = brilho), pos(a), pos(b), strokeWidth = 1.4f)
        // Sinal viajando pela ligação
        if (atividade > 0.4f) {
            val f = ((t * 0.7f + a.fase) % 1f + 1f) % 1f
            val p = Offset(pos(a).x + (pos(b).x - pos(a).x) * f, pos(a).y + (pos(b).y - pos(a).y) * f)
            drawCircle(cor.copy(alpha = 0.8f * atividade), radius = 2.6f, center = p)
        }
    }
    NEURONIOS.forEach { n ->
        val pisca = (0.25f + 0.75f * atividade * (0.5f + 0.5f * sin(t * 3.1f + n.fase))).coerceIn(0f, 1f)
        drawCircle(Color(0xFF7FE3FF).copy(alpha = pisca * 0.35f), radius = 7f, center = pos(n))
        drawCircle(Color(0xFFBFF3FF).copy(alpha = pisca), radius = 2.6f, center = pos(n))
    }
}

internal fun DrawScope.aneis(c: Offset, r: Float, t: Float, atividade: Float, cor: Color) {
    val ciano = Color(0xFF00CFFF)
    // Anel tracejado interno
    rotate(t * 25f, c) {
        drawCircle(
            ciano.copy(alpha = 0.35f + 0.4f * atividade), radius = r * 0.6f, center = c,
            style = Stroke(2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
        )
    }
    // Régua de marcações
    rotate(-t * 9f, c) {
        for (k in 0 until 72) {
            val ang = k * 5f * PI.toFloat() / 180f
            val longo = k % 6 == 0
            val r1 = r * 0.76f; val r2 = r * (if (longo) 0.83f else 0.79f)
            drawLine(
                ciano.copy(alpha = if (longo) 0.7f else 0.3f),
                Offset(c.x + cos(ang) * r1, c.y + sin(ang) * r1),
                Offset(c.x + cos(ang) * r2, c.y + sin(ang) * r2),
                strokeWidth = if (longo) 2.2f else 1.2f,
            )
        }
    }
    // Arcos externos na cor do estado
    rotate(t * 16f, c) {
        val tam = Size(r * 1.9f, r * 1.9f)
        val canto = Offset(c.x - r * 0.95f, c.y - r * 0.95f)
        for (k in 0 until 3) {
            drawArc(cor.copy(alpha = 0.45f + 0.5f * atividade), k * 120f, 70f, false, canto, tam,
                style = Stroke(3.5f, cap = StrokeCap.Round))
        }
    }
    // Arco que cresce com a atividade
    val tam2 = Size(r * 1.04f, r * 1.04f)
    drawArc(Color(0xFFFFC400).copy(alpha = 0.8f), -90f + t * 40f, 40f + 220f * atividade, false,
        Offset(c.x - r * 0.52f, c.y - r * 0.52f), tam2, style = Stroke(2.5f, cap = StrokeCap.Round))
    // Ponto orbitando
    val ang = t * 1.3f
    val orb = Offset(c.x + cos(ang) * r * 1.05f, c.y + sin(ang) * r * 1.05f)
    drawCircle(Color(0xFFFFC400).copy(alpha = 0.35f), radius = 12f, center = orb)
    drawCircle(Color(0xFFFFE08A), radius = 4.5f, center = orb)
}

internal fun DrawScope.raios(c: Offset, r: Float, t: Float, atividade: Float, cor: Color) {
    // Muda o desenho ~8 vezes por segundo: parece um relâmpago piscando
    val rnd = Random((t * 8f).toInt())
    val quantos = 2 + (atividade * 3).toInt()
    repeat(quantos) {
        val ang = rnd.nextFloat() * 2f * PI.toFloat()
        val path = Path()
        var raio = r * 0.32f
        path.moveTo(c.x + cos(ang) * raio, c.y + sin(ang) * raio)
        var a = ang
        while (raio < r * 0.95f) {
            raio += r * (0.06f + rnd.nextFloat() * 0.08f)
            a += (rnd.nextFloat() - 0.5f) * 0.35f
            path.lineTo(c.x + cos(a) * raio, c.y + sin(a) * raio)
        }
        val alpha = (0.35f + 0.6f * rnd.nextFloat()) * atividade
        drawPath(path, cor.copy(alpha = alpha * 0.4f), style = Stroke(6f, cap = StrokeCap.Round))
        drawPath(path, Color.White.copy(alpha = alpha), style = Stroke(1.6f, cap = StrokeCap.Round))
    }
}

internal fun DrawScope.esfera(c: Offset, r: Float, t: Float, voz: Float, atividade: Float, cor: Color) {
    val pulso = 0.5f + 0.5f * sin(t * 2.4f)
    val raio = r * 0.3f * (1f + 0.06f * pulso + 0.18f * voz)
    // Clarão (flash) quando a voz sobe
    val flash = if (voz > 0.75f) (voz - 0.75f) * 4f else 0f
    drawCircle(
        Brush.radialGradient(listOf(cor.copy(alpha = 0.45f * atividade + 0.1f + 0.3f * flash), Color.Transparent), c, raio * 2.6f),
        radius = raio * 2.6f, center = c,
    )
    drawCircle(
        Brush.radialGradient(
            listOf(Color.White, cor.copy(alpha = 0.95f), cor.copy(alpha = 0.55f), Color(0xFF020609)),
            c, raio,
        ),
        radius = raio, center = c,
    )
    // "Continentes" girando dentro da esfera, como um planeta de energia
    for (k in 0 until 5) {
        val a = t * 0.8f + k * 1.26f
        val p = Offset(c.x + cos(a) * raio * 0.55f, c.y + sin(a * 0.7f) * raio * 0.35f)
        drawCircle(Color.White.copy(alpha = 0.18f + 0.2f * abs(sin(a))), radius = raio * 0.18f, center = p)
    }
    drawCircle(Color.White.copy(alpha = 0.5f + 0.4f * flash), radius = raio, center = c, style = Stroke(1.5f))
}

internal fun DrawScope.onda(t: Float, voz: Float, atividade: Float, cor: Color) {
    val base = size.height * 0.92f
    val largura = size.width
    val amp = size.height * 0.05f * (0.15f + atividade * 0.4f + voz * 0.9f)
    val path = Path()
    val passos = 64
    for (i in 0..passos) {
        val x = largura * i / passos
        val env = sin(PI.toFloat() * i / passos)
        val y = base - amp * env * (sin(i * 0.45f + t * 6f) * 0.6f + sin(i * 0.17f - t * 3f) * 0.4f)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, cor.copy(alpha = 0.3f), style = Stroke(6f))
    drawPath(path, cor.copy(alpha = 0.9f), style = Stroke(2f))
}
