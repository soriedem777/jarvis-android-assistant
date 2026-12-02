package com.stark.jarvis.agent

import android.content.Context
import android.content.Intent
import android.net.Uri

import com.stark.jarvis.core.security.ActionAuthorizationRequest
import com.stark.jarvis.core.security.AuthorizationManager
import com.stark.jarvis.service.JarvisAccessibilityService
import org.json.JSONObject

class JarvisApprovedActionExecutor(private val context: Context, private val authorization: AuthorizationManager) {
    fun approveAndExecute(requestId: String): String {
        val request = authorization.approveAndConsume(requestId) ?: return "Solicitação expirada ou já processada."
        return execute(request)
    }
    fun reject(requestId: String) = authorization.rejectAction(requestId)

    private fun execute(request: ActionAuthorizationRequest): String {
        return try {
            val payload=JSONObject(request.actionPayload)
            val index=payload.optInt("index",-1)
            val expectedPackage=payload.optString("package")
            val ok=when(request.actionType) {
                "set_reminder" -> JarvisReminderScheduler(context).schedule(
                    payload.optString("title"), payload.optString("description"), payload.optLong("triggerAtMillis")
                )
                "open_url" -> {
                    val url = payload.optString("url")
                    val parsed = java.net.URI(url)
                    if (!parsed.scheme.equals("https", true) || parsed.host.isNullOrBlank() ||
                        parsed.userInfo != null || parsed.port != -1 && parsed.port != 443
                    ) false else {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                        true
                    }
                }
                "dial_phone" -> {
                    val number = payload.optString("number")
                    val digits = number.count { it.isDigit() }
                    if (!number.matches(Regex("[+0-9 ()-]{6,32}")) || digits !in 6..15) false else {
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                        true
                    }
                }
                "open_app" -> {
                    val packageName = payload.optString("package")
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                    if (launchIntent == null) false else {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(launchIntent)
                        true
                    }
                }
                "tap" -> JarvisAccessibilityService.executeApprovedTap(index, expectedPackage, payload.optString("expectedText"), payload.optString("expectedDescription"), payload.optString("expectedClass"), payload.optString("expectedBounds"))
                "type_text" -> JarvisAccessibilityService.executeApprovedText(index, payload.optString("text"), expectedPackage, payload.optString("expectedText"), payload.optString("expectedDescription"), payload.optString("expectedClass"), payload.optString("expectedBounds"))
                "scroll" -> JarvisAccessibilityService.executeApprovedScroll(
                    payload.optString("direction") != "backward",
                    expectedPackage,
                    payload.optString("expectedFingerprint")
                )
                else -> false
            }
            if(ok) "Ação aprovada e executada. Confirme o resultado na tela." else "Ação interrompida: o aplicativo ou elemento mudou, ou o Android recusou a operação. Nada mais será executado."
        } catch (_: Exception) { "Não foi possível validar a ação aprovada. Nenhuma outra ação foi executada." }
    }
}
