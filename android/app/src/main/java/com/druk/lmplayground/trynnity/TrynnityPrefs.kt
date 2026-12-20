package com.druk.lmplayground.trynnity

import android.content.Context
import android.content.SharedPreferences

/**
 * Preferências do Trynnity guardadas só neste celular.
 * Registra o aceite dos Termos e da Política de Privacidade (versão e data),
 * que serve de prova do consentimento exigido pela LGPD.
 */
object TrynnityPrefs {
    const val ARQUIVO = "trynnity_prefs"

    /** Aumente este número quando os Termos ou a Política mudarem: o app pede um novo aceite. */
    const val VERSAO_TERMOS = 1

    private const val CHAVE_VERSAO_ACEITA = "termos_versao_aceita"
    private const val CHAVE_ACEITO_EM = "termos_aceitos_em"
    private const val CHAVE_NOME = "nome"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)

    fun aceitouTermos(context: Context): Boolean =
        prefs(context).getInt(CHAVE_VERSAO_ACEITA, 0) >= VERSAO_TERMOS

    fun registrarAceite(context: Context, nome: String) {
        prefs(context).edit()
            .putInt(CHAVE_VERSAO_ACEITA, VERSAO_TERMOS)
            .putLong(CHAVE_ACEITO_EM, System.currentTimeMillis())
            .putString(CHAVE_NOME, nome.trim())
            .apply()
    }

    fun nome(context: Context): String =
        prefs(context).getString(CHAVE_NOME, null)?.takeIf { it.isNotBlank() } ?: "Comandante"
}
