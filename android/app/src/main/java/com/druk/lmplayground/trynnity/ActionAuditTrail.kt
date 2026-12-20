package com.druk.lmplayground.trynnity

import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Base64

enum class AuditRisk { READ_ONLY, REVERSIBLE, SENSITIVE }
enum class AuditStatus { PLANNED, STARTED, SUCCEEDED, FAILED, BLOCKED, CANCELLED }

data class ActionAuditEntry(
    val id: String, val actionKey: String, val status: AuditStatus,
    val risk: AuditRisk, val summary: String, val occurredAt: Long,
)

interface ActionAuditTrail {
    fun append(entry: ActionAuditEntry)
    fun recent(limit: Int = 50): List<ActionAuditEntry>
}

/** Bounded local journal. Secrets and long numeric identifiers are redacted before persistence. */
class FileActionAuditTrail(private val file: File, private val maxEntries: Int = 200) : ActionAuditTrail {
    private val lock = Any()
    init { require(maxEntries in 1..2_000) }

    override fun append(entry: ActionAuditEntry) = synchronized(lock) {
        val bounded = (readAll() + entry.copy(
            actionKey = safeKey(entry.actionKey),
            summary = redact(entry.summary).take(300),
        )).takeLast(maxEntries)
        file.parentFile?.mkdirs()
        val data = bounded.joinToString("\n", postfix = if (bounded.isEmpty()) "" else "\n", transform = ::encode)
        val temp = File(file.parentFile ?: file.absoluteFile.parentFile, file.name + ".tmp")
        temp.writeText(data)
        if (!temp.renameTo(file)) { file.writeText(data); temp.delete() }
    }

    override fun recent(limit: Int): List<ActionAuditEntry> = synchronized(lock) {
        require(limit >= 0)
        readAll().takeLast(limit)
    }

    private fun readAll(): List<ActionAuditEntry> = runCatching {
        if (!file.isFile) emptyList() else file.readLines().mapNotNull(::decode)
    }.getOrDefault(emptyList())

    private fun encode(e: ActionAuditEntry) = listOf(
        b64(e.id), e.occurredAt.toString(), e.status.name, e.risk.name,
        b64(safeKey(e.actionKey)), b64(redact(e.summary).take(300)),
    ).joinToString("|")

    private fun decode(line: String): ActionAuditEntry? = runCatching {
        val p = line.split("|"); require(p.size == 6)
        ActionAuditEntry(
            id = unb64(p[0]),
            actionKey = unb64(p[4]),
            status = AuditStatus.valueOf(p[2]),
            risk = AuditRisk.valueOf(p[3]),
            summary = unb64(p[5]),
            occurredAt = p[1].toLong(),
        )
    }.getOrNull()

    private fun b64(s: String) = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(s.toByteArray(StandardCharsets.UTF_8))
    private fun unb64(s: String) = String(Base64.getUrlDecoder().decode(s), StandardCharsets.UTF_8)
    private fun safeKey(s: String) = s.filter { it.isLetterOrDigit() || it in "._-" }.take(80).ifBlank { "unknown" }
    private fun redact(value: String): String {
        var s = value.replace(Regex("(?i)(api[_-]?key|access[_-]?token|password|senha)\\s*[:=]\\s*[^\\s,;]+"), "$1=[redigido]")
        s = s.replace(Regex("(?i)Bearer\\s+[A-Za-z0-9._~+/=-]+"), "Bearer [redigido]")
        return s.replace(Regex("\\b\\d{8,}\\b"), "[número omitido]")
    }
}

class InMemoryActionAuditTrail : ActionAuditTrail {
    private val entries = mutableListOf<ActionAuditEntry>()
    @Synchronized override fun append(entry: ActionAuditEntry) { entries += entry }
    @Synchronized override fun recent(limit: Int): List<ActionAuditEntry> {
        require(limit >= 0); return entries.takeLast(limit)
    }
}
