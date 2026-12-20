package com.druk.lmplayground.trynnity

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class Terremoto(val lat: Double, val lon: Double, val magnitude: Double, val lugar: String, val quando: Long, val link: String)
data class Tempestade(val lat: Double, val lon: Double, val titulo: String, val quando: String)
data class ClimaLocal(
    val temperatura: Double, val descricao: String, val vento: Double, val chuva: Double,
    val maxima: Double? = null, val minima: Double? = null, val chanceChuva: Int? = null,
)
data class Lugar(val lat: Double, val lon: Double, val nome: String, val real: Boolean)

/** Situação do mundo: terremotos (USGS), tempestades (NASA EONET) e clima local (Open-Meteo). Fontes públicas, sem chave. */
data class SituacaoMundo(
    val terremotos: List<Terremoto>,
    val tempestades: List<Tempestade>,
    val lugar: Lugar,
    val clima: ClimaLocal?,
    val erros: List<String>,
    val atualizadoEm: Long,
)

object DadosMundo {
    /** Usado quando o celular não informa a localização. */
    val PADRAO = Lugar(-18.9186, -48.2772, "Uberlândia (padrão)", real = false)

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private var cache: SituacaoMundo? = null
    private var contorno: List<FloatArray>? = null

    /** Contorno dos países (lon,lat alternados), lido de um arquivo do app. Domínio público. */
    fun contorno(context: Context): List<FloatArray> {
        contorno?.let { return it }
        val linhas = context.assets.open("trynnity_mundo.txt").bufferedReader().readLines()
        val lista = linhas.mapNotNull { linha ->
            val pts = linha.trim().split(' ').filter { it.isNotEmpty() }
            if (pts.size < 3) return@mapNotNull null
            val arr = FloatArray(pts.size * 2)
            pts.forEachIndexed { i, p ->
                val (x, y) = p.split(',')
                arr[i * 2] = x.toFloat(); arr[i * 2 + 1] = y.toFloat()
            }
            arr
        }
        contorno = lista
        return lista
    }

    fun ultimaSituacao(): SituacaoMundo? = cache

    suspend fun situacao(context: Context, forcar: Boolean = false): SituacaoMundo {
        cache?.let { if (!forcar && System.currentTimeMillis() - it.atualizadoEm < 10 * 60_000) return it }
        return coroutineScope {
            val erros = java.util.Collections.synchronizedList(mutableListOf<String>())
            val lugarA = async { localDoAparelho(context) }
            val quakesA = async { runCatching { terremotos() }.onFailure { erros += "terremotos indisponíveis" }.getOrDefault(emptyList()) }
            val stormsA = async { runCatching { tempestades() }.onFailure { erros += "tempestades indisponíveis" }.getOrDefault(emptyList()) }
            val lugar = lugarA.await()
            val clima = runCatching { clima(lugar.lat, lugar.lon) }.onFailure { erros += "clima indisponível" }.getOrNull()
            SituacaoMundo(quakesA.await(), stormsA.await(), lugar, clima, erros.toList(), System.currentTimeMillis())
                .also { cache = it }
        }
    }

    private suspend fun baixar(url: String): String = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url(url).header("User-Agent", "Trynnity/0.1 (Android)").build()).execute().use { r ->
            if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
            r.body?.string().orEmpty()
        }
    }

    /** Terremotos de magnitude 2,5 ou mais nas últimas 24 horas. */
    suspend fun terremotos(): List<Terremoto> {
        val json = JSONObject(baixar("https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/2.5_day.geojson"))
        val feats = json.optJSONArray("features") ?: return emptyList()
        return (0 until feats.length()).mapNotNull { i ->
            val f = feats.getJSONObject(i)
            val p = f.optJSONObject("properties") ?: return@mapNotNull null
            val c = f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
            Terremoto(c.getDouble(1), c.getDouble(0), p.optDouble("mag", 0.0), p.optString("place"), p.optLong("time"), p.optString("url"))
        }.sortedByDescending { it.magnitude }
    }

    /** Tempestades fortes em andamento (ciclones, furacões, tufões). */
    suspend fun tempestades(): List<Tempestade> {
        val json = JSONObject(baixar("https://eonet.gsfc.nasa.gov/api/v3/events?category=severeStorms&status=open&limit=60"))
        val evs = json.optJSONArray("events") ?: return emptyList()
        return (0 until evs.length()).mapNotNull { i ->
            val e = evs.getJSONObject(i)
            val geos = e.optJSONArray("geometry") ?: return@mapNotNull null
            if (geos.length() == 0) return@mapNotNull null
            val g = geos.getJSONObject(geos.length() - 1)
            val c = g.optJSONArray("coordinates") ?: return@mapNotNull null
            if (g.optString("type") != "Point") return@mapNotNull null
            Tempestade(c.getDouble(1), c.getDouble(0), e.optString("title"), g.optString("date").take(10))
        }
    }

    suspend fun clima(lat: Double, lon: Double): ClimaLocal {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,weather_code,wind_speed_10m,precipitation" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&forecast_days=1&timezone=auto"
        val j = JSONObject(baixar(url))
        val c = j.getJSONObject("current")
        val d = j.optJSONObject("daily")
        fun primeiro(nome: String): Double? = d?.optJSONArray(nome)?.optDouble(0)?.takeIf { !it.isNaN() }
        return ClimaLocal(
            c.optDouble("temperature_2m"), descreverTempo(c.optInt("weather_code")),
            c.optDouble("wind_speed_10m"), c.optDouble("precipitation", 0.0),
            primeiro("temperature_2m_max"), primeiro("temperature_2m_min"), primeiro("precipitation_probability_max")?.toInt(),
        )
    }

    fun temLocalizacao(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun localDoAparelho(context: Context): Lugar {
        if (!temLocalizacao(context)) return PADRAO
        val lm = context.getSystemService(LocationManager::class.java) ?: return PADRAO
        var loc: Location? = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (loc == null && runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
            loc = withTimeoutOrNull(8_000) {
                suspendCancellableCoroutine<Location?> { cont ->
                    lm.getCurrentLocation(LocationManager.NETWORK_PROVIDER, null, ContextCompat.getMainExecutor(context)) { l ->
                        if (cont.isActive) cont.resume(l)
                    }
                }
            }
        }
        val l = loc ?: return PADRAO
        val nome = withContext(Dispatchers.IO) {
            runCatching {
                @Suppress("DEPRECATION")
                Geocoder(context, Locale("pt", "BR")).getFromLocation(l.latitude, l.longitude, 1)
                    ?.firstOrNull()?.let { it.subAdminArea ?: it.locality ?: it.adminArea }
            }.getOrNull()
        } ?: "Sua região"
        return Lugar(l.latitude, l.longitude, nome, real = true)
    }

    /** Distância em km entre dois pontos. */
    fun distanciaKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }

    fun descreverTempo(codigo: Int): String = when (codigo) {
        0 -> "céu limpo"
        1, 2 -> "poucas nuvens"
        3 -> "nublado"
        45, 48 -> "neblina"
        in 51..57 -> "garoa"
        in 61..67 -> "chuva"
        in 71..77 -> "neve"
        in 80..82 -> "pancadas de chuva"
        in 85..86 -> "pancadas de neve"
        95 -> "tempestade"
        96, 99 -> "tempestade com granizo"
        else -> "tempo variável"
    }

    /** Resumo curto para a IA quando o usuário pergunta sobre terremotos, tempestades ou o tempo. */
    fun resumoParaIa(s: SituacaoMundo): String {
        val sb = StringBuilder("\n\nDADOS REAIS AGORA (fontes USGS, NASA EONET e Open-Meteo):")
        s.clima?.let {
            sb.append("\nTempo em ${s.lugar.nome}: ${"%.0f".format(it.temperatura)} °C, ${it.descricao}, vento ${"%.0f".format(it.vento)} km/h")
            if (it.maxima != null && it.minima != null) sb.append("; hoje máxima ${"%.0f".format(it.maxima)} °C e mínima ${"%.0f".format(it.minima)} °C")
            if (it.chanceChuva != null) sb.append("; chance de chuva ${it.chanceChuva}%")
            sb.append(".")
        }
        val perto = s.terremotos.filter { distanciaKm(s.lugar.lat, s.lugar.lon, it.lat, it.lon) < 2000 }
        sb.append("\nTerremotos nas últimas 24 h (magnitude 2,5+): ${s.terremotos.size} no mundo; ${perto.size} a menos de 2000 km do usuário.")
        s.terremotos.take(5).forEach { sb.append("\n- M${"%.1f".format(it.magnitude)} ${it.lugar}") }
        sb.append("\nTempestades fortes em andamento: ${s.tempestades.size}.")
        s.tempestades.take(5).forEach { sb.append("\n- ${it.titulo}") }
        return sb.toString()
    }
}
