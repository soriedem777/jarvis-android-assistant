package com.druk.lmplayground.trynnity

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class Compromisso(
    val id: Long,
    val titulo: String,
    val inicio: Long,
    val fim: Long,
    val diaInteiro: Boolean,
    val local: String,
)

/**
 * Agenda do celular (a mesma do Google Agenda quando a conta Google está sincronizada).
 * Só funciona com a permissão do usuário. Lê, cria, altera e apaga compromissos.
 */
object Agenda {
    private val BR = Locale("pt", "BR")
    val PERMISSOES = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

    fun temPermissao(context: Context): Boolean = PERMISSOES.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    /** A agenda onde criar: a principal da conta Google; se não houver, a primeira que aceita escrita. */
    fun agendaPrincipal(context: Context): Pair<Long, String>? {
        if (!temPermissao(context)) return null
        val proj = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.VISIBLE,
        )
        data class Cal(val id: Long, val google: Boolean, val principal: Boolean, val nome: String)
        val lista = mutableListOf<Cal>()
        context.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, proj, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val acesso = c.getInt(3)
                if (acesso < CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) continue
                if (c.getInt(5) == 0) continue
                lista += Cal(c.getLong(0), c.getString(1) == "com.google", c.getInt(2) == 1, c.getString(4).orEmpty())
            }
        }
        val melhor = lista.firstOrNull { it.google && it.principal }
            ?: lista.firstOrNull { it.google }
            ?: lista.firstOrNull()
        return melhor?.let { it.id to it.nome }
    }

    fun compromissos(context: Context, de: Long, ate: Long): List<Compromisso> {
        if (!temPermissao(context)) return emptyList()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, de); ContentUris.appendId(it, ate)
        }.build()
        val proj = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION,
        )
        val lista = mutableListOf<Compromisso>()
        runCatching {
            context.contentResolver.query(uri, proj, null, null, CalendarContract.Instances.BEGIN + " ASC")?.use { c ->
                while (c.moveToNext()) {
                    lista += Compromisso(
                        c.getLong(0), c.getString(1).orEmpty().ifBlank { "(sem título)" },
                        c.getLong(2), c.getLong(3), c.getInt(4) == 1, c.getString(5).orEmpty(),
                    )
                }
            }
        }
        return lista
    }

    fun doDia(context: Context, dia: Calendar = Calendar.getInstance()): List<Compromisso> {
        val ini = (dia.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val fim = (ini.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
        return compromissos(context, ini.timeInMillis, fim.timeInMillis)
    }

    fun proximosDias(context: Context, dias: Int): List<Compromisso> {
        val ini = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
        val fim = (ini.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, dias) }
        return compromissos(context, ini.timeInMillis, fim.timeInMillis)
    }

    /** Cria o compromisso. Devolve o id ou lança ErroIa com o motivo. */
    fun criar(context: Context, titulo: String, inicio: Long, fim: Long, diaInteiro: Boolean, local: String, lembrarMin: Int?): Long {
        if (!temPermissao(context)) throw ErroIa("a Trynnity ainda não tem permissão para a agenda")
        val (calId, _) = agendaPrincipal(context) ?: throw ErroIa("nenhuma agenda com permissão de escrita no celular")
        val v = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calId)
            put(CalendarContract.Events.TITLE, titulo.trim())
            if (diaInteiro) {
                put(CalendarContract.Events.ALL_DAY, 1)
                put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
                put(CalendarContract.Events.DTSTART, diaUtc(inicio))
                put(CalendarContract.Events.DTEND, diaUtc(inicio) + 24 * 3600_000L)
            } else {
                put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
                put(CalendarContract.Events.DTSTART, inicio)
                put(CalendarContract.Events.DTEND, fim)
            }
            if (local.isNotBlank()) put(CalendarContract.Events.EVENT_LOCATION, local.trim())
            put(CalendarContract.Events.DESCRIPTION, "Criado pela Trynnity")
        }
        val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, v)
            ?: throw ErroIa("o celular não aceitou o compromisso")
        val id = ContentUris.parseId(uri)
        if (lembrarMin != null && lembrarMin >= 0) {
            runCatching {
                context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, ContentValues().apply {
                    put(CalendarContract.Reminders.EVENT_ID, id)
                    put(CalendarContract.Reminders.MINUTES, lembrarMin)
                    put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                })
            }
        }
        return id
    }

    /** Altera só o que vier preenchido. */
    fun alterar(context: Context, id: Long, titulo: String?, inicio: Long?, fim: Long?, local: String?) {
        if (!temPermissao(context)) throw ErroIa("a Trynnity ainda não tem permissão para a agenda")
        val atual = buscar(context, id) ?: throw ErroIa("não achei esse compromisso na agenda")
        val v = ContentValues()
        titulo?.takeIf { it.isNotBlank() }?.let { v.put(CalendarContract.Events.TITLE, it.trim()) }
        local?.let { v.put(CalendarContract.Events.EVENT_LOCATION, it.trim()) }
        if (inicio != null) {
            val dur = (atual.fim - atual.inicio).coerceAtLeast(30 * 60_000L)
            v.put(CalendarContract.Events.DTSTART, inicio)
            v.put(CalendarContract.Events.DTEND, fim ?: (inicio + dur))
        } else if (fim != null) {
            v.put(CalendarContract.Events.DTEND, fim)
        }
        if (v.size() == 0) throw ErroIa("nada para alterar")
        val n = context.contentResolver.update(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), v, null, null)
        if (n <= 0) throw ErroIa("o celular não aceitou a alteração")
    }

    fun apagar(context: Context, id: Long) {
        if (!temPermissao(context)) throw ErroIa("a Trynnity ainda não tem permissão para a agenda")
        val n = context.contentResolver.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), null, null)
        if (n <= 0) throw ErroIa("não achei esse compromisso para apagar")
    }

    fun buscar(context: Context, id: Long): Compromisso? {
        val proj = arrayOf(
            CalendarContract.Events._ID, CalendarContract.Events.TITLE, CalendarContract.Events.DTSTART,
            CalendarContract.Events.DTEND, CalendarContract.Events.ALL_DAY, CalendarContract.Events.EVENT_LOCATION,
        )
        return context.contentResolver.query(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), proj, null, null, null)?.use { c ->
            if (!c.moveToFirst()) null
            else Compromisso(c.getLong(0), c.getString(1).orEmpty(), c.getLong(2), if (c.isNull(3)) c.getLong(2) + 3600_000L else c.getLong(3), c.getInt(4) == 1, c.getString(5).orEmpty())
        }
    }

    private fun diaUtc(local: Long): Long {
        val l = Calendar.getInstance().apply { timeInMillis = local }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear(); set(l.get(Calendar.YEAR), l.get(Calendar.MONTH), l.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    fun descrever(c: Compromisso, comDia: Boolean = true): String {
        val dia = SimpleDateFormat("EEEE, dd/MM", BR).format(Date(c.inicio))
        val hora = SimpleDateFormat("HH:mm", BR)
        val quando = if (c.diaInteiro) "dia inteiro" else "das ${hora.format(Date(c.inicio))} às ${hora.format(Date(c.fim))}"
        return (if (comDia) "$dia, " else "") + "$quando: ${c.titulo}" + if (c.local.isNotBlank()) " (${c.local})" else ""
    }

    /** Lido pela voz: "Hoje você tem 2 compromissos: às 18 horas, Visita com João…" */
    fun resumoFalado(context: Context): String {
        if (!temPermissao(context)) return "Ainda não tenho permissão para ler a sua agenda."
        val hoje = doDia(context)
        if (hoje.isEmpty()) return "Sua agenda de hoje está livre."
        val hora = SimpleDateFormat("HH:mm", BR)
        val itens = hoje.joinToString("; ") {
            if (it.diaInteiro) "o dia todo, ${it.titulo}" else "às ${hora.format(Date(it.inicio))}, ${it.titulo}"
        }
        return "Hoje você tem ${hoje.size} ${if (hoje.size == 1) "compromisso" else "compromissos"}: $itens."
    }

    /** Lista para a IA (com o número de cada um para poder alterar). */
    fun paraIa(context: Context): String {
        if (!temPermissao(context)) {
            return "\n\nAGENDA: sem permissão ainda. Se pedirem algo da agenda, diga para abrir a tela Agenda no painel e tocar em Permitir."
        }
        val cal = agendaPrincipal(context)
        val lista = proximosDias(context, 14)
        val sb = StringBuilder("\n\nAGENDA DO USUÁRIO (${cal?.second ?: "agenda do celular"}), próximos 14 dias:")
        if (lista.isEmpty()) sb.append(" nenhum compromisso.")
        lista.take(40).forEach { sb.append("\n- [id ${it.id}] ").append(descrever(it)) }
        sb.append(
            "\nCOMO MEXER NA AGENDA: para criar, você precisa da DATA e da HORA de início. " +
                "Se o usuário não disse a data, pergunte a data; se não disse a hora, pergunte a hora; nunca invente. " +
                "Se a data e a hora pedidas já passaram, avise numa frase que esse horário já passou e pergunte se é para amanhã ou outro horário antes de criar. " +
                "Depois de apagar, o app relê a agenda e mostra como ela ficou; não diga que vai conferir, o app já confere. " +
                "Se não disser a hora de término, use 1 hora de duração. Use como título exatamente o que ele falou (ex.: 'Visita com João'). " +
                "Quando tiver tudo, confirme numa frase e escreva no final, numa linha só: " +
                "[[AGENDA_CRIAR: {\"titulo\":\"…\",\"inicio\":\"AAAA-MM-DD HH:MM\",\"fim\":\"AAAA-MM-DD HH:MM\",\"local\":\"\",\"lembrar_min\":30}]] " +
                "(para dia inteiro use \"dia_inteiro\":true e \"inicio\":\"AAAA-MM-DD\"). " +
                "Para alterar um compromisso da lista, use o id dele e só os campos que mudam: " +
                "[[AGENDA_MUDAR: {\"id\":123,\"inicio\":\"AAAA-MM-DD HH:MM\",\"fim\":\"AAAA-MM-DD HH:MM\",\"titulo\":\"…\"}]]. " +
                "Para apagar, só se o usuário pedir claramente: primeiro pergunte 'Confirma que quer apagar …?' e, quando ele disser sim, escreva NA MESMA RESPOSTA [[AGENDA_APAGAR: {\"ids\":[123]}]] (vários: {\"ids\":[123,124]}). " +
                "Se houver compromissos repetidos iguais (mesmo título e horário), trate como um só e, ao apagar, inclua todos os ids. " +
                "Se houver dois diferentes e parecidos, pergunte qual pelo horário ou pelo nome. " +
                "NUNCA fale os números de id para o usuário; eles são só para as marcas. " +
                "Nunca diga que agendou, alterou ou apagou sem escrever a marca na mesma resposta; o app confere e confirma depois. " +
                "Não repita uma marca de algo que já foi feito antes na conversa."
        )
        return sb.toString()
    }
}
