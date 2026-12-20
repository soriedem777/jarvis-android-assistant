package com.druk.lmplayground.trynnity

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Retângulo do mapa em graus. */
private data class Vista(val lonMin: Double, val lonMax: Double, val latMin: Double, val latMax: Double)

private val VISTA_MUNDO = Vista(-180.0, 180.0, -58.0, 84.0)

private fun vistaRegiao(l: Lugar): Vista = Vista(l.lon - 18, l.lon + 18, l.lat - 13, l.lat + 13)

/** Projeção simples (equiretangular) dentro da área desenhada. */
private class Projecao(val v: Vista, w: Float, h: Float) {
    private val escala = minOf(w / (v.lonMax - v.lonMin), h / (v.latMax - v.latMin)).toFloat()
    private val dx = (w - escala * (v.lonMax - v.lonMin).toFloat()) / 2f
    private val dy = (h - escala * (v.latMax - v.latMin).toFloat()) / 2f
    fun x(lon: Double) = dx + ((lon - v.lonMin) * escala).toFloat()
    fun y(lat: Double) = dy + ((v.latMax - lat) * escala).toFloat()
    fun dentro(lat: Double, lon: Double) = lon in v.lonMin..v.lonMax && lat in v.latMin..v.latMax
}

/**
 * Mapa mundi neon: terremotos em vermelho e tempestades em azul, pulsando.
 * [regiao] = mostrar só a região do celular.
 */
@Composable
fun MapaMundi(
    situacao: SituacaoMundo?,
    regiao: Boolean,
    modifier: Modifier = Modifier,
    aoTocar: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val contorno = remember { runCatching { DadosMundo.contorno(context) }.getOrDefault(emptyList()) }
    val lugar = situacao?.lugar ?: DadosMundo.PADRAO
    val vista = if (regiao) vistaRegiao(lugar) else VISTA_MUNDO
    val pulsar = !TrynnityConfig.reduzirAnimacoes.value
    // Relógio próprio (não depende da "escala de animação" do Android, que em alguns
    // celulares, como Oppo com economia de energia, congela as animações e deixa os pontos parados).
    val agora by produceState(System.currentTimeMillis(), pulsar) {
        while (true) {
            value = System.currentTimeMillis()
            delay(if (pulsar) 40L else 60_000L)
        }
    }
    val fase = (agora % 1600L) / 1600f
    val nQuakes = situacao?.terremotos?.size ?: 0
    val nStorms = situacao?.tempestades?.size ?: 0
    val descricao = if (regiao) "Mapa da região de ${lugar.nome}" else "Mapa mundi com $nQuakes terremotos e $nStorms tempestades"

    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF030B14))
            .border(1.dp, TCores.Ciano.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .then(if (aoTocar != null) Modifier.clickable(role = Role.Button, onClick = aoTocar) else Modifier)
            .semantics { contentDescription = descricao }
    ) {
        // Camada fixa: continentes (só redesenha quando a vista muda).
        Canvas(Modifier.fillMaxSize()) {
            val p = Projecao(vista, size.width, size.height)
            val path = Path()
            contorno.forEach { anel ->
                var i = 0
                while (i < anel.size) {
                    val x = p.x(anel[i].toDouble()); val y = p.y(anel[i + 1].toDouble())
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    i += 2
                }
                path.close()
            }
            drawPath(path, Color(0xFF0B2A4A))
            drawPath(path, TCores.AzulNeon.copy(alpha = 0.55f), style = Stroke(width = if (regiao) 1.6f else 0.8f))
        }
        // Camada animada: pontos.
        Canvas(Modifier.fillMaxSize()) {
            val p = Projecao(vista, size.width, size.height)
            val f = if (pulsar) fase else 0.5f
            situacao?.tempestades?.forEach { t ->
                if (p.dentro(t.lat, t.lon)) ponto(Offset(p.x(t.lon), p.y(t.lat)), Color(0xFF39A0FF), if (regiao) 6f else 3f, f)
            }
            situacao?.terremotos?.forEach { q ->
                if (p.dentro(q.lat, q.lon)) {
                    val r = ((q.magnitude - 2.0).coerceAtLeast(0.6) * if (regiao) 3.2 else 1.8).toFloat()
                    val c = Offset(p.x(q.lon), p.y(q.lat))
                    val recente = agora - q.quando in 0L..DIA_MS
                    if (recente && pulsar) {
                        // Terremoto das últimas 24 h: o ponto pisca e solta uma onda.
                        val fq = (f + (q.quando % 5) / 10f) % 1f
                        pontoPiscando(c, TCores.Vermelho, r, fq)
                    } else {
                        // Mais antigo que 24 h (ou animações reduzidas): ponto parado.
                        drawCircle(TCores.Vermelho.copy(alpha = if (recente) 1f else 0.45f), radius = r, center = c)
                    }
                }
            }
            if (p.dentro(lugar.lat, lugar.lon)) {
                val c = Offset(p.x(lugar.lon), p.y(lugar.lat))
                drawCircle(TCores.Verde, radius = if (regiao) 7f else 4f, center = c)
                drawCircle(TCores.Verde.copy(alpha = 0.5f), radius = if (regiao) 14f else 8f, center = c, style = Stroke(2f))
            }
        }
        if (regiao) {
            Text(
                lugar.nome, fontSize = 12.sp, color = TCores.Verde,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
            )
        }
    }
}

private const val DIA_MS = 24L * 60 * 60 * 1000

/** Ponto que pisca (aceso / quase apagado) com uma onda saindo dele. */
private fun DrawScope.pontoPiscando(c: Offset, cor: Color, raio: Float, fase: Float) {
    drawCircle(cor.copy(alpha = 0.6f * (1f - fase)), radius = raio + raio * 3f * fase, center = c, style = Stroke(1.5f))
    val aceso = fase < 0.55f
    drawCircle(cor.copy(alpha = if (aceso) 0.35f else 0.08f), radius = raio * 2f, center = c)
    drawCircle(cor.copy(alpha = if (aceso) 1f else 0.2f), radius = raio, center = c)
}

private fun DrawScope.ponto(c: Offset, cor: Color, raio: Float, fase: Float) {
    drawCircle(cor.copy(alpha = 0.55f * (1f - fase)), radius = raio + raio * 2.2f * fase, center = c)
    drawCircle(cor, radius = raio, center = c)
}

/** Tela do mapa: toque no mapa para alternar entre o mundo e a sua região. */
@Composable
fun MapaScreen(aoVoltar: () -> Unit) {
    val context = LocalContext.current
    TrynnityConfig.garantirCarregado(context)
    val escopo = rememberCoroutineScope()
    var situacao by remember { mutableStateOf(DadosMundo.ultimaSituacao()) }
    var carregando by remember { mutableStateOf(false) }
    var regiao by remember { mutableStateOf(false) }
    var pedido by remember { mutableIntStateOf(0) }

    fun atualizar(forcar: Boolean) {
        carregando = true
        escopo.launch {
            situacao = runCatching { DadosMundo.situacao(context, forcar) }.getOrNull() ?: situacao
            carregando = false
        }
    }
    val permissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        atualizar(forcar = true)
    }
    LaunchedEffect(pedido) { atualizar(forcar = false) }

    Column(Modifier.fillMaxSize().background(TCores.Fundo).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = aoVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = TCores.Ciano) }
            Column(Modifier.weight(1f)) {
                Text("MAPA DE ALERTAS", style = EstiloTitulo, fontSize = 17.sp, color = TCores.Branco, modifier = Modifier.semantics { heading() })
                Text(if (carregando) "Atualizando…" else "Terremotos e tempestades reais", fontSize = 12.sp, color = TCores.Verde)
            }
            IconButton(onClick = { atualizar(forcar = true) }, enabled = !carregando) {
                Icon(Icons.Filled.Refresh, "Atualizar", tint = TCores.Ciano)
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MapaMundi(
                situacao, regiao,
                Modifier.fillMaxWidth().aspectRatio(if (regiao) 1.1f else 1.9f),
                aoTocar = { regiao = !regiao },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Legenda(TCores.Vermelho, "Terremoto")
                Legenda(Color(0xFF39A0FF), "Tempestade")
                Legenda(TCores.Verde, "Você")
            }
            Text(
                if (regiao) "Toque no mapa para voltar ao mundo." else "Toque no mapa para ver a sua região.",
                fontSize = 12.sp, color = TCores.Cinza,
            )
            val s = situacao
            if (s != null && !s.lugar.real) {
                PainelNeon(corBorda = TCores.Amarelo.copy(alpha = 0.5f)) {
                    Text(
                        "Sem a localização do celular, usei Uberlândia como padrão. Permita a localização aproximada para ver a sua região de verdade.",
                        fontSize = 13.sp, color = TCores.CinzaClaro, lineHeight = 18.sp,
                    )
                    OutlinedButton(
                        onClick = { permissao.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Permitir localização aproximada", color = TCores.Ciano) }
                }
            }
            if (s == null) {
                Text(if (carregando) "Buscando dados…" else "Não consegui buscar os dados. Confira a internet e toque em atualizar.",
                    fontSize = 14.sp, color = TCores.CinzaClaro)
            } else {
                s.clima?.let { c ->
                    PainelNeon {
                        TituloSecao("Tempo agora · ${s.lugar.nome}")
                        Text("${"%.0f".format(c.temperatura)} °C · ${c.descricao}", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = TCores.Branco)
                        Text("Vento ${"%.0f".format(c.vento)} km/h · chuva ${"%.1f".format(c.chuva)} mm", fontSize = 13.sp, color = TCores.CinzaClaro)
                    }
                }
                val perto = s.terremotos
                    .map { it to DadosMundo.distanciaKm(s.lugar.lat, s.lugar.lon, it.lat, it.lon) }
                    .filter { it.second < 2000 }
                PainelNeon(corBorda = TCores.Vermelho.copy(alpha = 0.45f)) {
                    TituloSecao("Terremotos · últimas 24 h", TCores.Vermelho)
                    Text(
                        "${s.terremotos.size} no mundo (magnitude 2,5 ou mais). " +
                            if (perto.isEmpty()) "Nenhum a menos de 2000 km de você." else "${perto.size} a menos de 2000 km de você.",
                        fontSize = 13.sp, color = TCores.CinzaClaro, lineHeight = 18.sp,
                    )
                    s.terremotos.take(8).forEach { q ->
                        LinhaEvento(
                            "M ${"%.1f".format(q.magnitude)}", q.lugar,
                            SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR")).format(Date(q.quando)),
                            TCores.Vermelho, q.link,
                        )
                    }
                }
                PainelNeon(corBorda = Color(0xFF39A0FF).copy(alpha = 0.45f)) {
                    TituloSecao("Tempestades fortes em andamento", Color(0xFF39A0FF))
                    if (s.tempestades.isEmpty()) Text("Nenhuma registrada agora.", fontSize = 13.sp, color = TCores.CinzaClaro)
                    s.tempestades.take(8).forEach { t -> LinhaEvento("", t.titulo, t.quando, Color(0xFF39A0FF), null) }
                }
                if (s.erros.isNotEmpty()) Text("Avisos: " + s.erros.joinToString(", "), fontSize = 12.sp, color = TCores.Amarelo)
                Text(
                    "Fontes públicas: USGS (terremotos), NASA EONET (tempestades) e Open-Meteo (tempo). " +
                        "Não substitui alertas da Defesa Civil.",
                    fontSize = 11.sp, color = TCores.Cinza, lineHeight = 15.sp,
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun Legenda(cor: Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(cor))
        Spacer(Modifier.size(6.dp))
        Text(texto, fontSize = 12.sp, color = TCores.CinzaClaro)
    }
}

@Composable
private fun LinhaEvento(etiqueta: String, texto: String, quando: String, cor: Color, link: String?) {
    val context = LocalContext.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .then(
                if (!link.isNullOrBlank()) Modifier.clickable(role = Role.Button) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                } else Modifier
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (etiqueta.isNotEmpty()) {
            Text(etiqueta, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = cor, modifier = Modifier.padding(end = 10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(texto, fontSize = 13.sp, color = TCores.Branco, lineHeight = 17.sp)
            Text(quando, fontSize = 11.sp, color = TCores.Cinza)
        }
    }
}
