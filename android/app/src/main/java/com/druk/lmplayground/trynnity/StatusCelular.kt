package com.druk.lmplayground.trynnity

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Locale

/** Situação real do aparelho, mostrada no painel. Nada é inventado. */
data class StatusCelular(
    val bateria: String,
    val corBateria: Color,
    val espaco: String,
    val corEspaco: Color,
    val internet: String,
    val ia: String,
    val patch: String,
    val corPatch: Color,
) {
    companion object {
        fun ler(context: Context): StatusCelular {
            val bm = context.getSystemService(BatteryManager::class.java)
            val nivel = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            val carregando = bm?.isCharging == true
            val bateria = if (nivel in 0..100) "$nivel%" + (if (carregando) " ⚡" else "") else "—"
            val corBateria = when {
                nivel < 0 -> TCores.Cinza
                nivel <= 15 -> TCores.Vermelho
                nivel <= 30 -> TCores.Amarelo
                else -> TCores.Verde
            }

            val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
            val livre = stat?.availableBytes ?: 0L
            val total = stat?.totalBytes ?: 0L
            val gb = livre / 1_000_000_000.0
            val espaco = if (total > 0) "%.0f GB".format(gb) + " de " + "%.0f GB".format(total / 1_000_000_000.0) else "—"
            val corEspaco = when {
                total == 0L -> TCores.Cinza
                livre < total * 0.05 -> TCores.Vermelho
                livre < total * 0.15 -> TCores.Amarelo
                else -> TCores.Verde
            }

            val cm = context.getSystemService(ConnectivityManager::class.java)
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            val internet = when {
                caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> "sem internet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "dados móveis"
                else -> "conectado"
            }

            TrynnityConfig.garantirCarregado(context)
            val primeiro = TrynnityConfig.ordem.value.firstOrNull {
                it !in TrynnityConfig.desligados.value && CofreChave.temChave(context, it)
            }
            val ia = when {
                internet != "sem internet" && primeiro != null -> primeiro.rotulo.substringBefore(" (")
                TrynnityConfig.usarLocalSemInternet.value -> "offline (celular)"
                else -> "nenhuma ligada"
            }

            // Data da última atualização de segurança do Android.
            val patchData = runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(Build.VERSION.SECURITY_PATCH) }.getOrNull()
            val meses = patchData?.let { ((System.currentTimeMillis() - it.time) / (30L * 24 * 3600 * 1000)).toInt() }
            val patch = patchData?.let { SimpleDateFormat("MMM/yyyy", Locale("pt", "BR")).format(it) } ?: "—"
            val corPatch = when {
                meses == null -> TCores.Cinza
                meses <= 3 -> TCores.Verde
                meses <= 9 -> TCores.Amarelo
                else -> TCores.Vermelho
            }
            return StatusCelular(bateria, corBateria, espaco, corEspaco, internet, ia, patch, corPatch)
        }
    }
}
