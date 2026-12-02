package com.stark.jarvis.service

/** Pure privacy filters for accessibility text. No Android APIs or persistent storage. */
object JarvisScreenSanitizer {
    // Financial applications are intentionally excluded from screen observation.
    private val blockedPackages = setOf(
        "com.nu.production", "com.nubank", "com.bradesco", "com.itau",
        "com.santander", "br.com.santander", "com.caixa", "br.gov.caixa.tem",
        "br.com.bb.android", "com.mercadopago", "br.com.mercadopago",
        "com.picpay", "br.com.picpay", "com.bancointer", "br.com.bancointer",
        "br.com.intermedium", "com.inter", "com.c6bank", "br.com.c6bank",
        "com.paypal", "com.paypal.android.p2pmobile", "com.google.android.apps.walletnfcrel"
    )

    private val sensitivePatterns = listOf(
        Regex("(?<!\\d)\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}(?!\\d)"), // CPF
        Regex("(?<!\\d)\\d{2}\\.?\\d{3}\\.?\\d{3}/?\\d{4}-?\\d{2}(?!\\d)"), // CNPJ
        Regex("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", RegexOption.IGNORE_CASE),
        Regex("(?<!\\d)(?:\\+?55\\s?)?(?:\\(?\\d{2}\\)?\\s?)?9?\\d{4}[-\\s]?\\d{4}(?!\\d)"),
        Regex("(?<!\\d)(?:\\d[ -]?){13,19}(?!\\d)") // card/account-like long digit strings
    )

    fun isBlockedPackage(packageName: String): Boolean = blockedPackages.any { prefix ->
        packageName == prefix || packageName.startsWith("$prefix.")
    }

    fun redactSensitiveText(value: String): Pair<String, Boolean> {
        var result = value
        var changed = false
        for (pattern in sensitivePatterns) {
            val next = pattern.replace(result, "[DADO SENSÍVEL OCULTADO]")
            if (next != result) changed = true
            result = next
        }
        return result to changed
    }
}
