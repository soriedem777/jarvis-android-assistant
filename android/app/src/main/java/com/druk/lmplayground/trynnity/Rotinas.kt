package com.druk.lmplayground.trynnity

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.mutableStateListOf
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.druk.lmplayground.MainActivity
import com.druk.lmplayground.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ItemRotina(val rotulo: String) {
    SAUDACAO("Bom dia e a data"),
    AGENDA("Agenda do dia"),
    TEMPO("Previsão do tempo"),
    NOTICIAS("3 principais notícias"),
    SPOTIFY("Abrir minha playlist no Spotify"),
}

data class Rotina(
    val id: Long,
    val nome: String,
    /** "HH:mm" ou vazio (sem horário). */
    val hora: String,
    /** Dias da semana (Calendar.SUNDAY=1 … SATURDAY=7). */
    val dias: Set<Int>,
    /** Também roda na primeira vez que abrir a Trynnity no dia. */
    val aoAbrir: Boolean,
    val itens: Set<ItemRotina>,
    val spotify: String,
    val ativa: Boolean,
    val ultimaVez: String = "",
)

/**
 * Rotinas ("sempre que eu acordar…"), guardadas só neste celular.
 * No horário, a Trynnity mostra uma notificação; ao tocar, ela fala a rotina.
 * (O Android não deixa um app começar a falar sozinho em segundo plano.)
 */
object Rotinas {
    private const val ARQUIVO = "trynnity_rotinas.json"
    private const val CANAL = "trynnity_rotinas"
    const val EXTRA = "trynnity_rotina"
    private var carregadas = false
    val itens = mutableStateListOf<Rotina>()

    /** Rotina pedida pela notificação, esperando o painel abrir o Modo Live. */
    @Volatile var pendente: Long = 0

    private fun hoje() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun carregar(context: Context) {
        if (carregadas) return
        carregadas = true
        itens.clear()
        runCatching {
            val f = File(context.filesDir, ARQUIVO)
            if (!f.exists()) return@runCatching
            val a = JSONArray(f.readText())
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val dias = o.optJSONArray("dias")?.let { d -> (0 until d.length()).map { d.getInt(it) }.toSet() } ?: (1..7).toSet()
                val its = o.optJSONArray("itens")?.let { d ->
                    (0 until d.length()).mapNotNull { runCatching { ItemRotina.valueOf(d.getString(it)) }.getOrNull() }.toSet()
                } ?: emptySet()
                itens += Rotina(
                    o.getLong("id"), o.optString("nome"), o.optString("hora"), dias, o.optBoolean("aoAbrir"),
                    its, o.optString("spotify"), o.optBoolean("ativa", true), o.optString("ultimaVez"),
                )
            }
        }
    }

    private fun gravar(context: Context) {
        val a = JSONArray()
        itens.forEach { r ->
            a.put(JSONObject()
                .put("id", r.id).put("nome", r.nome).put("hora", r.hora)
                .put("dias", JSONArray(r.dias.toList())).put("aoAbrir", r.aoAbrir)
                .put("itens", JSONArray(r.itens.map { it.name })).put("spotify", r.spotify)
                .put("ativa", r.ativa).put("ultimaVez", r.ultimaVez))
        }
        runCatching { File(context.filesDir, ARQUIVO).writeText(a.toString()) }
    }

    fun salvar(context: Context, r: Rotina) {
        carregar(context)
        val i = itens.indexOfFirst { it.id == r.id }
        if (i >= 0) itens[i] = r else itens += r
        gravar(context)
        agendarTodas(context)
    }

    fun remover(context: Context, r: Rotina) {
        cancelar(context, r)
        itens.removeAll { it.id == r.id }
        gravar(context)
    }

    fun buscar(context: Context, id: Long): Rotina? { carregar(context); return itens.firstOrNull { it.id == id } }

    fun marcarExecutada(context: Context, r: Rotina) {
        val i = itens.indexOfFirst { it.id == r.id }
        if (i >= 0) { itens[i] = itens[i].copy(ultimaVez = hoje()); gravar(context) }
    }

    /** Rotina que deve rodar agora porque é a primeira abertura do app hoje. */
    fun paraPrimeiraAbertura(context: Context): Rotina? {
        carregar(context)
        val dia = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        return itens.firstOrNull { it.ativa && it.aoAbrir && dia in it.dias && it.ultimaVez != hoje() }
    }

    fun descreverGatilho(r: Rotina): String {
        val nomes = mapOf(1 to "dom", 2 to "seg", 3 to "ter", 4 to "qua", 5 to "qui", 6 to "sex", 7 to "sáb")
        val dias = when {
            r.dias.size == 7 -> "todos os dias"
            r.dias == setOf(2, 3, 4, 5, 6) -> "seg a sex"
            else -> r.dias.sorted().joinToString(", ") { nomes[it].orEmpty() }
        }
        val partes = mutableListOf<String>()
        if (r.hora.isNotBlank()) partes += "às ${r.hora}"
        if (r.aoAbrir) partes += "ao abrir a Trynnity pela 1ª vez no dia"
        return (partes.ifEmpty { listOf("só quando você mandar") }).joinToString(" ou ") + " · $dias"
    }

    // ---------- Alarmes ----------

    fun agendarTodas(context: Context) {
        carregar(context)
        itens.forEach { if (it.ativa && it.hora.isNotBlank()) agendar(context, it) else cancelar(context, it) }
    }

    private fun intentAlarme(context: Context, r: Rotina): PendingIntent =
        PendingIntent.getBroadcast(
            context, r.id.toInt(),
            Intent(context, RotinaReceiver::class.java).putExtra(EXTRA, r.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun agendar(context: Context, r: Rotina) {
        val proxima = proximaVez(r) ?: return
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, proxima, intentAlarme(context, r))
    }

    private fun cancelar(context: Context, r: Rotina) {
        context.getSystemService(AlarmManager::class.java)?.cancel(intentAlarme(context, r))
    }

    fun proximaVez(r: Rotina): Long? {
        val partes = r.hora.split(":")
        val h = partes.getOrNull(0)?.toIntOrNull() ?: return null
        val m = partes.getOrNull(1)?.toIntOrNull() ?: 0
        if (r.dias.isEmpty()) return null
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        repeat(8) {
            if (c.timeInMillis > System.currentTimeMillis() + 30_000 && c.get(Calendar.DAY_OF_WEEK) in r.dias) return c.timeInMillis
            c.add(Calendar.DAY_OF_MONTH, 1)
        }
        return null
    }

    fun notificar(context: Context, r: Rotina) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(NotificationChannel(CANAL, "Rotinas da Trynnity", NotificationManager.IMPORTANCE_HIGH))
        val abrir = PendingIntent.getActivity(
            context, r.id.toInt(),
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA, r.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(r.nome.ifBlank { "Rotina" })
            .setContentText("Toque para a Trynnity falar a sua rotina.")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(7000 + r.id.toInt(), n) }
    }

    // ---------- O que a Trynnity fala ----------

    suspend fun montarFala(context: Context, r: Rotina): String {
        val sb = StringBuilder()
        val br = Locale("pt", "BR")
        if (ItemRotina.SAUDACAO in r.itens) {
            val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val oi = when (h) { in 5..11 -> "Bom dia"; in 12..17 -> "Boa tarde"; else -> "Boa noite" }
            sb.append("$oi, ${TrynnityPrefs.nome(context)}. Hoje é ")
                .append(SimpleDateFormat("EEEE, d 'de' MMMM", br).format(Date())).append(". ")
        }
        if (ItemRotina.AGENDA in r.itens) sb.append(Agenda.resumoFalado(context)).append(" ")
        if (ItemRotina.TEMPO in r.itens) {
            val s = runCatching { DadosMundo.situacao(context) }.getOrNull()
            val c = s?.clima
            if (s != null && c != null) {
                sb.append("Em ${s.lugar.nome.removeSuffix(" (padrão)")}, agora faz ${"%.0f".format(c.temperatura)} graus, ${c.descricao}")
                if (c.maxima != null && c.minima != null) sb.append(", com máxima de ${"%.0f".format(c.maxima)} e mínima de ${"%.0f".format(c.minima)}")
                if (c.chanceChuva != null) sb.append(", e ${c.chanceChuva}% de chance de chuva")
                sb.append(". ")
            } else sb.append("Não consegui ver a previsão do tempo agora. ")
        }
        if (ItemRotina.NOTICIAS in r.itens) {
            val n = runCatching { Noticias.buscar(context) }.getOrDefault(emptyList())
            if (n.isNotEmpty()) {
                sb.append("Principais notícias: ")
                n.take(3).forEach { sb.append(it.titulo).append(", de ").append(it.fonte).append(". ") }
            } else sb.append("Não consegui buscar as notícias agora. ")
        }
        if (ItemRotina.SPOTIFY in r.itens) sb.append("Abrindo a sua playlist.")
        return sb.toString().trim().ifBlank { "Rotina ${r.nome} concluída." }
    }

    /** Abre a playlist (link do Spotify) ou só o app do Spotify. Devolve um aviso se não der. */
    fun abrirSpotify(context: Context, link: String): String? {
        val l = link.trim()
        val intent = when {
            l.startsWith("spotify:") || l.contains("open.spotify.com") ->
                Intent(Intent.ACTION_VIEW, android.net.Uri.parse(l))
            else -> context.packageManager.getLaunchIntentForPackage("com.spotify.music")
        } ?: return "O Spotify não está instalado."
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); null
        }.getOrElse { "Não consegui abrir o Spotify." }
    }

    /** Instruções para a IA criar rotinas por voz. */
    fun paraIa(context: Context): String {
        carregar(context)
        val sb = StringBuilder("\n\nROTINAS: ")
        if (itens.isEmpty()) sb.append("nenhuma criada.") else itens.forEach { sb.append("\n- ${it.nome}: ${descreverGatilho(it)}") }
        sb.append(
            "\nSe o usuário pedir algo como 'sempre que eu acordar…' ou 'todo dia às 7h…', crie uma rotina. " +
                "Itens possíveis: SAUDACAO, AGENDA, TEMPO, NOTICIAS, SPOTIFY. " +
                "Se ele disser 'quando eu acordar' sem horário, pergunte a hora que costuma acordar, ou use \"ao_abrir\":true se ele preferir que rode quando abrir a Trynnity. " +
                "Confirme numa frase e escreva no final: " +
                "[[ROTINA_CRIAR: {\"nome\":\"Ao acordar\",\"hora\":\"HH:MM\",\"dias\":\"todos|seg-sex|fds\",\"ao_abrir\":false,\"itens\":[\"SAUDACAO\",\"AGENDA\",\"TEMPO\",\"SPOTIFY\"],\"spotify\":\"link da playlist, se ele der\"}]]. " +
                "Explique que, no horário, aparece uma notificação e ao tocar nela você fala a rotina."
        )
        return sb.toString()
    }
}

/** Disparado no horário da rotina: mostra a notificação e agenda a próxima vez. */
class RotinaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == "android.intent.action.MY_PACKAGE_REPLACED") {
            Rotinas.agendarTodas(context)
            return
        }
        val id = intent.getLongExtra(Rotinas.EXTRA, 0)
        val r = Rotinas.buscar(context, id) ?: return
        if (!r.ativa) return
        Rotinas.notificar(context, r)
        Rotinas.agendar(context, r)
    }
}
