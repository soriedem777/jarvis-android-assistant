package com.druk.lmplayground.trynnity

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class ProvedorIa(val rotulo: String) {
    OPENAI("OpenAI (GPT)"),
    GEMINI("Google (Gemini)"),
}

/**
 * Configurações do Trynnity guardadas só neste celular.
 * Os valores ficam em estado observável para a tela reagir na hora (ex.: tamanho do texto).
 */
object TrynnityConfig {
    private const val ARQUIVO = TrynnityPrefs.ARQUIVO
    private var carregado = false

    val escalaTexto = mutableFloatStateOf(1f)
    val usarLocalSemInternet = mutableStateOf(true)
    val reduzirAnimacoes = mutableStateOf(false)
    val legendas = mutableStateOf(true)
    val vibrarAoOuvir = mutableStateOf(true)
    val provedor = mutableStateOf(ProvedorIa.OPENAI)

    fun garantirCarregado(context: Context) {
        if (carregado) return
        val p = context.applicationContext.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)
        escalaTexto.floatValue = p.getFloat("escala_texto", 1f)
        usarLocalSemInternet.value = p.getBoolean("usar_local_sem_internet", true)
        reduzirAnimacoes.value = p.getBoolean("reduzir_animacoes", false)
        legendas.value = p.getBoolean("legendas", true)
        vibrarAoOuvir.value = p.getBoolean("vibrar_ao_ouvir", true)
        provedor.value = runCatching { ProvedorIa.valueOf(p.getString("provedor", null) ?: "") }
            .getOrDefault(ProvedorIa.OPENAI)
        carregado = true
    }

    fun salvar(context: Context) {
        context.applicationContext.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE).edit()
            .putFloat("escala_texto", escalaTexto.floatValue)
            .putBoolean("usar_local_sem_internet", usarLocalSemInternet.value)
            .putBoolean("reduzir_animacoes", reduzirAnimacoes.value)
            .putBoolean("legendas", legendas.value)
            .putBoolean("vibrar_ao_ouvir", vibrarAoOuvir.value)
            .putString("provedor", provedor.value.name)
            .apply()
    }

    /** Volta tudo ao padrão (usado depois de excluir a conta). */
    fun esquecer() {
        carregado = false
    }
}

/**
 * Cofre da chave de API: criptografa com uma chave AES guardada no Android Keystore.
 * A chave de API nunca fica em texto puro no celular e nunca vai para o código do app.
 */
object CofreChave {
    private const val ALIAS = "trynnity_chave_api"
    private const val ARQUIVO = "trynnity_segredos"

    private fun chaveMestra(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun salvar(context: Context, provedor: ProvedorIa, chave: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, chaveMestra())
        val cifrado = cipher.doFinal(chave.trim().toByteArray(Charsets.UTF_8))
        val valor = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(cifrado, Base64.NO_WRAP)
        context.applicationContext.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE).edit()
            .putString(provedor.name, valor).apply()
    }

    fun ler(context: Context, provedor: ProvedorIa): String? {
        val valor = context.applicationContext.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)
            .getString(provedor.name, null) ?: return null
        return runCatching {
            val (iv, dados) = valor.split(":").let { Base64.decode(it[0], Base64.NO_WRAP) to Base64.decode(it[1], Base64.NO_WRAP) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, chaveMestra(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(dados), Charsets.UTF_8)
        }.getOrNull()
    }

    fun temChave(context: Context, provedor: ProvedorIa): Boolean =
        context.applicationContext.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE).contains(provedor.name)

    fun remover(context: Context, provedor: ProvedorIa) {
        context.applicationContext.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE).edit()
            .remove(provedor.name).apply()
    }

    /** Apaga a chave mestra do Keystore: o que sobrou cifrado não pode mais ser lido. */
    fun destruirChaveMestra() {
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS)
        }
    }
}
