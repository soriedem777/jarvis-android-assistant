package com.druk.lmplayground.trynnity

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pontos e ligações da guardiã, gerados a partir da própria imagem dela
 * (arquivo assets/trynnity_holo.txt). Coordenadas de 0 a 1.
 */
private class FiguraHolo(
    val x: FloatArray, val y: FloatArray, val brilho: FloatArray,
    val a: IntArray, val b: IntArray,
    val visor: Offset, val peito: Offset, val cerebro: Offset, val proporcao: Float,
) {
    companion object {
        @Volatile private var cache: FiguraHolo? = null

        fun carregar(context: Context): FiguraHolo? {
            cache?.let { return it }
            return runCatching {
                val linhas = context.assets.open("trynnity_holo.txt").bufferedReader().readLines()
                val anc = linhas[0].split(' ').drop(1).map { it.toFloat() }
                val np = linhas[1].split(' ')[1].toInt()
                val x = FloatArray(np); val y = FloatArray(np); val br = FloatArray(np)
                for (i in 0 until np) {
                    val p = linhas[2 + i].split(' ')
                    x[i] = p[0].toInt() / 999f; y[i] = p[1].toInt() / 999f; br[i] = p[2].toInt() / 9f
                }
                val ne = linhas[2 + np].split(' ')[1].toInt()
                val a = IntArray(ne); val b = IntArray(ne)
                for (k in 0 until ne) {
                    val e = linhas[3 + np + k].split(' ')
                    a[k] = e[0].toInt(); b[k] = e[1].toInt()
                }
                FiguraHolo(x, y, br, a, b, Offset(anc[0], anc[1]), Offset(anc[2], anc[3]), Offset(anc[4], anc[5]), anc[6])
            }.getOrNull()?.also { cache = it }
        }
    }
}

private const val FAIXAS = 18

/** Pontos já posicionados para o tamanho da tela, separados em faixas para a varredura. */
private class Camadas(
    val pontosFracos: Array<List<Offset>>,
    val pontosFortes: Array<List<Offset>>,
    val linhas: Array<List<Offset>>,
    val esquerda: Float, val topo: Float, val largura: Float, val altura: Float,
) {
    fun pos(p: Offset) = Offset(esquerda + p.x * largura, topo + p.y * altura)
}

private fun montar(f: FiguraHolo, w: Float, h: Float): Camadas {
    val alt = h * 0.97f
    val larg = alt * f.proporcao
    val esq = (w - larg) / 2f
    val topo = h * 0.015f
    val fracos = Array(FAIXAS) { mutableListOf<Offset>() }
    val fortes = Array(FAIXAS) { mutableListOf<Offset>() }
    val linhas = Array(FAIXAS) { mutableListOf<Offset>() }
    fun faixa(yNorm: Float) = (yNorm * FAIXAS).toInt().coerceIn(0, FAIXAS - 1)
    for (i in f.x.indices) {
        val o = Offset(esq + f.x[i] * larg, topo + f.y[i] * alt)
        (if (f.brilho[i] > 0.7f) fortes else fracos)[faixa(f.y[i])] += o
    }
    for (k in f.a.indices) {
        val i = f.a[k]; val j = f.b[k]
        val l = linhas[faixa((f.y[i] + f.y[j]) / 2f)]
        l += Offset(esq + f.x[i] * larg, topo + f.y[i] * alt)
        l += Offset(esq + f.x[j] * larg, topo + f.y[j] * alt)
    }
    return Camadas(fracos.map { it.toList() }.toTypedArray(), fortes.map { it.toList() }.toTypedArray(),
        linhas.map { it.toList() }.toTypedArray(), esq, topo, larg, alt)
}

/** Neurônios do "cérebro" holográfico sobre a mão. */
private val CEREBRO: List<Offset> = Random(11).let { r ->
    List(34) {
        val a = r.nextFloat() * 2f * PI.toFloat()
        val d = kotlin.math.sqrt(r.nextFloat())
        Offset(cos(a) * d, sin(a) * d * 0.78f)
    }
}

/** Poeira de luz subindo. */
private val POEIRA: List<Triple<Float, Float, Float>> = Random(5).let { r ->
    List(70) { Triple(r.nextFloat(), r.nextFloat(), 0.3f + r.nextFloat()) }
}

/**
 * Holograma da Trynnity para o Modo Live: a guardiã feita de pontos e linhas,
 * visor que pisca, núcleo no peito, cérebro de neurônios na mão mandando
 * "pensamentos" até a cabeça, linha de varredura e poeira de luz.
 */
@Composable
fun HologramaTrynnity(estado: EstadoLive, nivel: Float, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val figura = remember { FiguraHolo.carregar(context) }
    val reduzir = TrynnityConfig.reduzirAnimacoes.value
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(reduzir) {
        if (reduzir) return@LaunchedEffect
        val inicio = withFrameNanos { it }
        while (true) withFrameNanos { agora -> t = (agora - inicio) / 1_000_000_000f }
    }
    // Guardado fora do estado do Compose: recalcula só quando o tamanho muda.
    val camadas = remember { arrayOfNulls<Pair<Size, Camadas>>(1) }

    val cor = when (estado) {
        EstadoLive.OUVINDO -> Color(0xFF00CFFF)
        EstadoLive.PENSANDO -> Color(0xFFA99CFF)
        EstadoLive.FALANDO -> Color(0xFFFF7A1A)
        else -> Color(0xFF2A6A9A)
    }
    val atividade = when (estado) {
        EstadoLive.OUVINDO -> 0.55f + 0.45f * nivel
        EstadoLive.PENSANDO -> 0.85f
        EstadoLive.FALANDO -> 1f
        else -> 0.2f
    }

    Canvas(modifier) {
        val voz = when (estado) {
            EstadoLive.FALANDO -> (0.5f + 0.5f * sin(t * 11f) * sin(t * 3.7f + 1f)).coerceIn(0f, 1f)
            EstadoLive.OUVINDO -> nivel
            else -> 0f
        }
        // Fundo escuro com brilho azul no centro
        drawRect(Brush.radialGradient(
            listOf(Color(0xFF06233D), Color(0xFF030C16), Color(0xFF010407)),
            Offset(size.width / 2f, size.height * 0.4f), size.maxDimension * 0.7f,
        ))
        poeira(t, atividade)
        if (figura == null) {
            // Sem o arquivo da figura: mostra só o núcleo.
            esfera(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.4f, t, voz, atividade, cor)
            return@Canvas
        }
        val cam = camadas[0]?.takeIf { it.first == size }?.second
            ?: montar(figura, size.width, size.height).also { camadas[0] = size to it }

        val peito = cam.pos(figura.peito)
        val visor = cam.pos(figura.visor)
        val cerebro = cam.pos(figura.cerebro)

        // Rede de neurônios ao redor, bem discreta
        neuronios(peito, cam.altura * 0.42f, t * 0.6f, atividade * 0.5f, cor)

        // Figura: linha de varredura descendo e cada faixa piscando de leve
        val varredura = ((t * 0.22f) % 1.3f) - 0.15f
        val azul = Color(0xFF3FC8FF)
        for (k in 0 until FAIXAS) {
            val centro = (k + 0.5f) / FAIXAS
            val dist = (centro - varredura) / 0.07f
            val scan = exp(-dist * dist)
            val tremor = 0.85f + 0.15f * sin(t * 4f + k * 1.7f)
            val base = (0.28f + 0.32f * atividade) * tremor
            val alpha = (base + 0.6f * scan).coerceIn(0f, 1f)
            val corFaixa = if (scan > 0.3f) lerpCor(azul, Color.White, scan * 0.6f) else azul
            if (cam.linhas[k].isNotEmpty()) {
                drawPoints(cam.linhas[k], PointMode.Lines, Color(0xFF0A6FB0).copy(alpha = alpha * 0.55f), strokeWidth = 1f)
            }
            if (cam.pontosFracos[k].isNotEmpty()) {
                drawPoints(cam.pontosFracos[k], PointMode.Points, corFaixa.copy(alpha = alpha * 0.8f), strokeWidth = 2.2f, cap = StrokeCap.Round)
            }
            if (cam.pontosFortes[k].isNotEmpty()) {
                drawPoints(cam.pontosFortes[k], PointMode.Points, corFaixa.copy(alpha = alpha * 0.25f), strokeWidth = 7f, cap = StrokeCap.Round)
                drawPoints(cam.pontosFortes[k], PointMode.Points, Color(0xFFCFF4FF).copy(alpha = alpha), strokeWidth = 3f, cap = StrokeCap.Round)
            }
        }
        // Linha de varredura visível
        val yScan = cam.topo + varredura * cam.altura
        if (varredura in 0f..1f) {
            drawLine(
                Brush.horizontalGradient(listOf(Color.Transparent, azul.copy(alpha = 0.55f), Color.Transparent), cam.esquerda, cam.esquerda + cam.largura),
                Offset(cam.esquerda, yScan), Offset(cam.esquerda + cam.largura, yScan), strokeWidth = 2f,
            )
        }

        // Pensamentos: sinais indo do cérebro (mão) até a cabeça
        pensamentos(cerebro, visor, t, atividade, cor)
        cerebroHolo(cerebro, cam.altura * 0.075f, t, atividade, cor)

        // Núcleo no peito
        val rPeito = cam.altura * 0.1f
        aneis(peito, rPeito, t, atividade, cor)
        if (atividade > 0.5f && !reduzir) raios(peito, rPeito * 1.6f, t, atividade, cor)
        esfera(peito, rPeito, t, voz, atividade, cor)

        // Visor: barra de luz que pisca e acende com a voz
        visorHolo(visor, cam.largura * 0.13f, cam.altura * 0.014f, t, voz, atividade, cor)

        onda(t, voz, atividade, cor)
    }
}

private fun lerpCor(a: Color, b: Color, f: Float) = Color(
    a.red + (b.red - a.red) * f, a.green + (b.green - a.green) * f, a.blue + (b.blue - a.blue) * f, a.alpha,
)

private fun DrawScope.visorHolo(c: Offset, larg: Float, alt: Float, t: Float, voz: Float, atividade: Float, cor: Color) {
    // Piscada rápida a cada ~4 s
    val ciclo = t % 4.2f
    val piscada = if (ciclo < 0.12f) 0.15f else 1f
    val forca = (0.45f + 0.35f * atividade + 0.4f * voz).coerceIn(0f, 1.2f) * piscada
    val corVisor = if (cor == Color(0xFF2A6A9A)) Color(0xFF00CFFF) else cor
    drawRoundRect(
        corVisor.copy(alpha = (0.25f * forca).coerceIn(0f, 1f)),
        Offset(c.x - larg * 0.9f, c.y - alt * 2.2f), Size(larg * 1.8f, alt * 4.4f), CornerRadius(alt * 2f),
    )
    drawRoundRect(
        corVisor.copy(alpha = (0.9f * forca).coerceIn(0f, 1f)),
        Offset(c.x - larg / 2f, c.y - alt / 2f), Size(larg, alt), CornerRadius(alt / 2f),
    )
    drawLine(Color.White.copy(alpha = (0.8f * forca).coerceIn(0f, 1f)),
        Offset(c.x - larg * 0.35f, c.y), Offset(c.x + larg * 0.35f, c.y), strokeWidth = alt * 0.3f)
}

private fun DrawScope.cerebroHolo(c: Offset, r: Float, t: Float, atividade: Float, cor: Color) {
    drawCircle(Brush.radialGradient(listOf(Color(0xFF00A8FF).copy(alpha = 0.35f + 0.3f * atividade), Color.Transparent), c, r * 1.9f),
        radius = r * 1.9f, center = c)
    drawCircle(Color(0xFF00CFFF).copy(alpha = 0.35f), radius = r * 1.25f, center = c, style = Stroke(1.2f))
    val pts = CEREBRO.map { Offset(c.x + it.x * r, c.y + it.y * r) }
    for (i in pts.indices) {
        val j = (i * 7 + 3) % pts.size
        val k = (i * 13 + 5) % pts.size
        val brilho = (0.2f + 0.6f * atividade * (0.5f + 0.5f * sin(t * 4f + i))).coerceIn(0f, 1f)
        drawLine(Color(0xFF7FE3FF).copy(alpha = brilho * 0.6f), pts[i], pts[j], strokeWidth = 0.9f)
        drawLine(Color(0xFF7FE3FF).copy(alpha = brilho * 0.4f), pts[i], pts[k], strokeWidth = 0.9f)
        drawCircle(Color(0xFFCFF4FF).copy(alpha = brilho), radius = 1.8f, center = pts[i])
    }
    // Sinapse acendendo
    val s = pts[((t * 6f).toInt()) % pts.size]
    drawCircle(cor.copy(alpha = 0.9f * atividade), radius = 4f, center = s)
}

private fun DrawScope.pensamentos(de: Offset, ate: Offset, t: Float, atividade: Float, cor: Color) {
    val n = 5
    for (k in 0 until n) {
        val curva = (k - n / 2f) * 0.18f
        val ctrl = Offset((de.x + ate.x) / 2f + (ate.y - de.y) * curva, (de.y + ate.y) / 2f - (ate.x - de.x) * curva - 30f)
        val path = Path().apply { moveTo(de.x, de.y); quadraticBezierTo(ctrl.x, ctrl.y, ate.x, ate.y) }
        drawPath(path, Color(0xFF00A8FF).copy(alpha = 0.08f + 0.22f * atividade), style = Stroke(1.1f))
        if (atividade > 0.3f) {
            val f = ((t * (0.5f + 0.25f * k) + k * 0.31f) % 1f)
            val u = 1f - f
            val p = Offset(
                u * u * de.x + 2 * u * f * ctrl.x + f * f * ate.x,
                u * u * de.y + 2 * u * f * ctrl.y + f * f * ate.y,
            )
            drawCircle(cor.copy(alpha = 0.3f * atividade), radius = 7f, center = p)
            drawCircle(Color.White.copy(alpha = 0.9f * atividade), radius = 2.2f, center = p)
        }
    }
}

private fun DrawScope.poeira(t: Float, atividade: Float) {
    POEIRA.forEach { (x0, y0, vel) ->
        val y = ((y0 - t * 0.03f * vel * (0.5f + atividade)) % 1f + 1f) % 1f
        val x = x0 + 0.01f * sin(t + y0 * 10f)
        drawCircle(Color(0xFF7FD8FF).copy(alpha = 0.15f + 0.35f * vel * (1f - y)), radius = 1.2f + vel, center = Offset(x * size.width, y * size.height))
    }
}
