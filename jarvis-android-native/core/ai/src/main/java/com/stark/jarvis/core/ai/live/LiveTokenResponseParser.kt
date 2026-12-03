package com.stark.jarvis.core.ai.live

import org.json.JSONException
import org.json.JSONObject

/**
 * Validates the HTTP response before any JSON parsing. In particular, HTML error pages
 * (including proxy pages returned with HTTP 200) must never reach JSONObject.
 */
internal fun parseLiveTokenResponse(httpCode: Int, contentType: String, raw: String): String {
    val body = raw.trimStart()
    val looksLikeHtml = body.startsWith("<!doctype", ignoreCase = true) ||
        body.startsWith("<html", ignoreCase = true) ||
        body.startsWith("<head", ignoreCase = true) ||
        body.startsWith("<body", ignoreCase = true)

    if (looksLikeHtml || contentType.contains("text/html", ignoreCase = true)) {
        val reason = if (httpCode in 200..299) {
            "O servidor remoto retornou uma página HTML em vez de JSON."
        } else {
            "O servidor remoto retornou uma página HTML de erro."
        }
        throw IllegalStateException(
            "$reason HTTP $httpCode; Content-Type: ${contentType.ifBlank { "não informado" }}. " +
                "Verifique a rota /api/jarvis/live-token e a implantação do backend."
        )
    }

    if (httpCode !in 200..299) {
        val errorMessage = if (body.startsWith("{")) {
            runCatching {
                val errorJson = JSONObject(raw)
                errorJson.optString("error").takeIf { it.isNotBlank() }
                    ?: errorJson.optString("message").takeIf { it.isNotBlank() }
            }.getOrNull()
        } else null
        throw IllegalStateException(
            errorMessage ?: "Servidor recusou token Live (HTTP $httpCode; Content-Type: ${contentType.ifBlank { "não informado" }})"
        )
    }

    if (body.isBlank()) {
        throw IllegalStateException("Servidor retornou resposta vazia ao solicitar o token Live (HTTP $httpCode).")
    }
    if (!body.startsWith("{")) {
        throw IllegalStateException(
            "Resposta inesperada do servidor ao solicitar token Live (HTTP $httpCode; " +
                "Content-Type: ${contentType.ifBlank { "não informado" }}). Era esperado um objeto JSON."
        )
    }

    val parsed = try {
        JSONObject(raw)
    } catch (parseError: JSONException) {
        throw IllegalStateException(
            "O servidor retornou JSON inválido ao solicitar o token Live (HTTP $httpCode).",
            parseError
        )
    }
    return parsed.optString("token").takeIf { it.isNotBlank() }
        ?: throw IllegalStateException("Token Live ausente ou vazio na resposta JSON do servidor.")
}
