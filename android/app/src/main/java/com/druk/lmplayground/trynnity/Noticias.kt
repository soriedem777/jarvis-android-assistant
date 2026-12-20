package com.druk.lmplayground.trynnity

import android.content.Context
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.jsoup.Jsoup
import org.xmlpull.v1.XmlPullParser
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

data class Noticia(val titulo: String, val fonte: String, val link: String, val quando: Long)

/**
 * Notícias por RSS: Google Notícias (Brasil) e os sites que o usuário adicionar.
 * Nada de conta nem chave; as listas ficam só neste celular.
 */
object Noticias {
    const val GOOGLE = "https://news.google.com/rss?hl=pt-BR&gl=BR&ceid=BR:pt-419"
    private const val PREFS = TrynnityPrefs.ARQUIVO

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private var cache: Pair<Long, List<Noticia>>? = null
    var ultimosErros: List<String> = emptyList()
        private set

    fun usarGoogle(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("noticias_google", true)

    fun definirGoogle(context: Context, ligado: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("noticias_google", ligado).apply()
        cache = null
    }

    fun sites(context: Context): List<String> {
        val s = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("noticias_sites", "[]") ?: "[]"
        return runCatching { JSONArray(s).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrDefault(emptyList())
    }

    private fun salvarSites(context: Context, lista: List<String>) {
        val a = JSONArray(); lista.forEach { a.put(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("noticias_sites", a.toString()).apply()
        cache = null
    }

    /** Aceita "g1.globo.com", "https://site.com/feed" etc. Devolve o endereço guardado ou null se inválido. */
    fun adicionarSite(context: Context, entrada: String): String? {
        var u = entrada.trim()
        if (u.isEmpty() || u.contains(' ')) return null
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        if (u.toHttpUrlOrNull() == null) return null
        val atual = sites(context)
        if (atual.any { it.equals(u, ignoreCase = true) }) return u
        salvarSites(context, atual + u)
        return u
    }

    fun removerSite(context: Context, url: String) = salvarSites(context, sites(context) - url)

    suspend fun buscar(context: Context, forcar: Boolean = false): List<Noticia> {
        cache?.let { (t, l) -> if (!forcar && System.currentTimeMillis() - t < 10 * 60_000 && l.isNotEmpty()) return l }
        val fontes = (if (usarGoogle(context)) listOf(GOOGLE) else emptyList()) + sites(context)
        val erros = java.util.Collections.synchronizedList(mutableListOf<String>())
        val todas = coroutineScope {
            fontes.map { url ->
                async {
                    runCatching { lerFonte(url) }
                        .onFailure { erros += nomeDoSite(url) }
                        .getOrDefault(emptyList())
                }
            }.awaitAll().flatten()
        }
        ultimosErros = erros.toList()
        val lista = todas.distinctBy { it.titulo.lowercase() }.sortedByDescending { it.quando }.take(80)
        cache = System.currentTimeMillis() to lista
        return lista
    }

    fun nomeDoSite(url: String): String =
        if (url == GOOGLE) "Google Notícias"
        else url.removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore('/')

    private suspend fun baixar(url: String): Pair<String, String> = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Android) Trynnity/0.1").build()).execute().use { r ->
            if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
            (r.header("Content-Type").orEmpty()) to r.body?.string().orEmpty()
        }
    }

    /** Lê um feed; se o endereço for uma página comum, procura o feed dela. */
    private suspend fun lerFonte(url: String): List<Noticia> {
        val (tipo, corpo) = baixar(url)
        val pareceFeed = tipo.contains("xml") || corpo.trimStart().let { it.startsWith("<?xml") || it.startsWith("<rss") || it.startsWith("<feed") }
        if (pareceFeed) return analisar(corpo, nomeDoSite(url))
        val doc = Jsoup.parse(corpo, url)
        val feed = doc.select("link[type=application/rss+xml], link[type=application/atom+xml]").firstOrNull()?.absUrl("href")
        val alvo = feed?.takeIf { it.isNotBlank() } ?: (url.trimEnd('/') + "/feed")
        val (_, corpoFeed) = baixar(alvo)
        return analisar(corpoFeed, nomeDoSite(url))
    }

    /** RSS 2.0 e Atom. */
    private fun analisar(xml: String, fontePadrao: String): List<Noticia> {
        val p = Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        p.setInput(xml.reader())
        val lista = mutableListOf<Noticia>()
        var dentro = false
        var titulo = ""; var link = ""; var data = ""; var fonte = ""
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "item", "entry" -> { dentro = true; titulo = ""; link = ""; data = ""; fonte = "" }
                    "title" -> if (dentro) titulo = p.nextText()
                    "link" -> if (dentro) {
                        val href = p.getAttributeValue(null, "href")
                        link = href ?: p.nextText()
                    }
                    "pubDate", "published", "updated", "dc:date" -> if (dentro && data.isEmpty()) data = p.nextText()
                    "source" -> if (dentro) fonte = p.nextText()
                }
                XmlPullParser.END_TAG -> if (p.name == "item" || p.name == "entry") {
                    dentro = false
                    var t = Jsoup.parse(titulo).text().trim()
                    val f = fonte.ifBlank { fontePadrao }
                    // Google Notícias põe " - Fonte" no fim do título.
                    if (fonte.isNotBlank() && t.endsWith(" - $fonte")) t = t.removeSuffix(" - $fonte")
                    if (t.isNotEmpty()) lista += Noticia(t, f, link.trim(), lerData(data))
                }
            }
            ev = p.next()
        }
        return lista
    }

    private val formatos = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss zzz", "EEE, dd MMM yyyy HH:mm Z",
        "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd'T'HH:mm:ss.SSSXXX", "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )

    private fun lerData(s: String): Long {
        val t = s.trim()
        if (t.isEmpty()) return 0
        for (f in formatos) {
            runCatching { return SimpleDateFormat(f, Locale.US).parse(t)?.time ?: 0 }
        }
        return 0
    }

    /** Manchetes para a IA quando o usuário pergunta sobre notícias. */
    fun resumoParaIa(lista: List<Noticia>): String {
        if (lista.isEmpty()) return "\n\nNOTÍCIAS: não consegui buscar agora."
        val sb = StringBuilder("\n\nMANCHETES REAIS DE AGORA (use só estas, cite a fonte, não invente):")
        lista.take(10).forEach { sb.append("\n- ").append(it.titulo).append(" (").append(it.fonte).append(")") }
        return sb.toString()
    }
}
