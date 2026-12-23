package com.druk.lmplayground.trynnity

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * WhatsApp pelas notificações, SEM automação por acessibilidade.
 *
 * A Trynnity lê as mensagens que chegam como notificação do WhatsApp e, quando
 * o usuário manda, responde usando o botão "Responder" da própria notificação
 * (RemoteInput). É o jeito que o Android oferece oficialmente; não abre o app
 * nem simula toques, então não viola os termos do WhatsApp.
 *
 * A permissão é dada pelo usuário em: Ajustes > Notificações > Acesso a notificações.
 * Nada daqui sai do celular; as mensagens ficam só na memória do app enquanto ele roda.
 */
object WhatsApp {
    private const val PKG = "com.whatsapp"
    private const val PKG_BUSINESS = "com.whatsapp.w4b"
    private const val MAX_CONVERSAS = 20

    /** Uma mensagem recebida numa conversa. */
    data class Msg(val de: String, val texto: String, val quando: Long)

    /** Uma conversa do WhatsApp com o botão de responder guardado (só na memória). */
    class Conversa(val titulo: String) {
        val mensagens = ArrayDeque<Msg>()
        @Volatile var acaoResponder: Notification.Action? = null
        @Volatile var atualizadoEm: Long = 0L
    }

    // chave = título da conversa (nome do contato ou do grupo), em minúsculas
    private val conversas = LinkedHashMap<String, Conversa>()

    @Synchronized
    fun registrar(titulo: String, texto: String, quando: Long, acao: Notification.Action?) {
        val chave = titulo.trim().lowercase(Locale.ROOT)
        if (chave.isBlank()) return
        val c = conversas.getOrPut(chave) { Conversa(titulo.trim()) }
        if (texto.isNotBlank()) {
            c.mensagens.addLast(Msg(titulo.trim(), texto.trim(), quando))
            while (c.mensagens.size > 6) c.mensagens.removeFirst()
        }
        if (acao != null) c.acaoResponder = acao
        c.atualizadoEm = quando
        // Mantém só as conversas mais recentes.
        while (conversas.size > MAX_CONVERSAS) {
            val maisVelha = conversas.entries.minByOrNull { it.value.atualizadoEm }?.key ?: break
            conversas.remove(maisVelha)
        }
    }

    @Synchronized
    fun limpar() = conversas.clear()

    @Synchronized
    private fun recentes(): List<Conversa> =
        conversas.values.sortedByDescending { it.atualizadoEm }

    /** O app tem permissão de ler as notificações? */
    fun temAcesso(context: Context): Boolean {
        val ativos = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        val pacote = context.packageName
        return ativos.split(":").any { it.startsWith("$pacote/") }
    }

    /** Ligado = permissão do sistema + chave do app. */
    fun ligado(context: Context): Boolean =
        TrynnityConfig.whatsappLigado.value && temAcesso(context)

    /** Tela do sistema para o usuário autorizar o acesso às notificações. */
    fun abrirAjustesAcesso(context: Context) {
        val i = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(i) }
    }

    /** Responde a uma conversa pelo botão da notificação (RemoteInput). */
    fun responder(context: Context, conversa: String, texto: String) {
        if (!ligado(context)) throw ErroIa("o WhatsApp pelas notificações ainda não está autorizado")
        if (texto.isBlank()) throw ErroIa("faltou o texto da resposta")
        val alvo = acharConversa(conversa) ?: throw ErroIa("não achei essa conversa nas notificações do WhatsApp")
        val acao = alvo.acaoResponder ?: throw ErroIa("essa notificação do WhatsApp não deixa responder por aqui")
        val entradas = acao.remoteInputs ?: throw ErroIa("não há campo de resposta nessa notificação")
        val intent = Intent()
        val bundle = Bundle()
        entradas.forEach { bundle.putCharSequence(it.resultKey, texto) }
        RemoteInput.addResultsToIntent(entradas, intent, bundle)
        // Marca que é uma resposta direta (algumas versões do WhatsApp exigem).
        RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)
        try {
            acao.actionIntent.send(context, 0, intent)
        } catch (e: PendingIntent.CanceledException) {
            throw ErroIa("a notificação do WhatsApp expirou; abra a conversa e tente de novo")
        }
        Atividades.registrar(context, TipoAtividade.WHATSAPP, "Respondeu no WhatsApp: ${alvo.titulo}")
    }

    @Synchronized
    private fun acharConversa(nome: String): Conversa? {
        val n = nome.trim().lowercase(Locale.ROOT)
        if (n.isBlank()) return null
        return conversas[n]
            ?: conversas.entries.firstOrNull { it.key.contains(n) || n.contains(it.key) }?.value
            ?: conversas.values.sortedByDescending { it.atualizadoEm }
                .firstOrNull { it.titulo.lowercase(Locale.ROOT).contains(n) }
    }

    /** Contexto para a IA: conversas recentes + como responder. */
    fun paraIa(context: Context): String {
        if (!ligado(context)) {
            return "\n\nWHATSAPP: ainda não autorizado. Se pedirem algo do WhatsApp, diga para abrir Configurações > WhatsApp e tocar em Autorizar."
        }
        val lista = recentes()
        val sb = StringBuilder("\n\nWHATSAPP (mensagens recebidas, só o que chegou como notificação):")
        if (lista.isEmpty()) {
            sb.append(" nenhuma mensagem recente guardada.")
        } else {
            val hora = SimpleDateFormat("HH:mm", Locale("pt", "BR"))
            lista.take(8).forEach { c ->
                val ult = c.mensagens.lastOrNull()
                val podeResponder = if (c.acaoResponder != null) "" else " (não dá para responder por aqui)"
                sb.append("\n- ").append(c.titulo).append(podeResponder).append(": ")
                sb.append(ult?.let { "\"${it.texto}\" (${hora.format(it.quando)})" } ?: "sem texto")
            }
        }
        sb.append(
            "\nCOMO RESPONDER NO WHATSAPP: só responda quando o usuário mandar e disser o que escrever. " +
                "Confirme numa frase e escreva no final, numa linha só: " +
                "[[WHATSAPP_RESPONDER: {\"conversa\":\"nome do contato ou grupo\",\"texto\":\"a resposta\"}]]. " +
                "Use como conversa o nome que aparece na lista acima. Nunca invente mensagens que não estão na lista. " +
                "Nunca diga que respondeu sem escrever a marca na mesma resposta; o app envia e confirma depois."
        )
        return sb.toString()
    }
}

/** Serviço que recebe as notificações do WhatsApp. O sistema liga quando o usuário autoriza. */
class WhatsAppListener : NotificationListenerService() {

    override fun onListenerConnected() {
        // Pega o que já está na barra ao conectar.
        runCatching { activeNotifications?.forEach { processar(it) } }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        runCatching { processar(sbn) }
    }

    private fun processar(sbn: StatusBarNotification) {
        val pacote = sbn.packageName
        if (pacote != "com.whatsapp" && pacote != "com.whatsapp.w4b") return
        if (!TrynnityConfig.whatsappLigado.value) return
        val n = sbn.notification ?: return
        // Ignora o resumo ("3 mensagens de 2 conversas") e a notificação de serviço.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (Notification.CATEGORY_SERVICE == n.category) return

        val extras = n.extras ?: return
        val titulo = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val texto = sequencanoDeMensagem(extras).ifBlank {
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        }.trim()
        if (titulo.isBlank()) return
        // Ignora avisos tipo "Verificando novas mensagens" / backup.
        if (texto.isBlank() && n.actions.isNullOrEmpty()) return

        val acao = n.actions?.firstOrNull { it.remoteInputs?.isNotEmpty() == true }
        WhatsApp.registrar(titulo, texto, sbn.postTime, acao)
    }

    /** Em conversas com várias linhas o WhatsApp usa MessagingStyle; pega a última mensagem. */
    private fun sequencanoDeMensagem(extras: Bundle): String {
        val msgs = extras.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return ""
        val ultima = msgs.lastOrNull() as? Bundle ?: return ""
        return ultima.getCharSequence("text")?.toString().orEmpty()
    }
}
