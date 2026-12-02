package com.stark.jarvis.core.database

import com.stark.jarvis.core.security.KeystoreSecretStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** Room repository that encrypts memory title/content with a non-exportable Android Keystore key. */
class MemoryRepository(
    private val dao: MemoryDao,
    private val secretStore: KeystoreSecretStore = KeystoreSecretStore("jarvis_memory_v1")
) {
    fun observeAll(): Flow<List<MemoryEntity>> = dao.getAllMemories().map { rows -> rows.map { migrateAndDecode(it) } }

    suspend fun recent(limit: Int = 8): List<MemoryEntity> =
        dao.getRecentMemories(limit.coerceIn(1, 50)).map { migrateAndDecode(it) }

    suspend fun remember(category: String, title: String, content: String, confidence: Float = 0.8f) {
        require(title.isNotBlank() && content.isNotBlank())
        // Fail closed: if Keystore encryption fails, do not persist plaintext.
        dao.insertMemory(MemoryEntity(
            id = UUID.randomUUID().toString(),
            category = category.take(40),
            title = encrypt(title.take(120)),
            content = encrypt(content.take(2000)),
            createdAt = System.currentTimeMillis(),
            confidence = confidence.coerceIn(0f, 1f)
        ))
    }

    suspend fun forget(id: String) = dao.deleteById(id)
    suspend fun forgetAll() = dao.deleteAll()

    private fun encrypt(value: String): String = PREFIX + secretStore.encrypt(value)

    private suspend fun migrateAndDecode(row: MemoryEntity): MemoryEntity {
        val needsMigration = !row.title.startsWith(PREFIX) || !row.content.startsWith(PREFIX)
        if (needsMigration) {
            val migrated = runCatching {
                row.copy(
                    title = if (row.title.startsWith(PREFIX)) row.title else encrypt(row.title),
                    content = if (row.content.startsWith(PREFIX)) row.content else encrypt(row.content)
                )
            }.getOrNull() ?: return row.copy(title = "[memória não protegida]", content = "[conteúdo indisponível]")
            dao.insertMemory(migrated)
            return decode(migrated)
        }
        return decode(row)
    }

    private fun decode(row: MemoryEntity): MemoryEntity = row.copy(
        title = decrypt(row.title),
        content = decrypt(row.content)
    )

    private fun decrypt(value: String): String = when {
        value.startsWith(PREFIX) -> runCatching { secretStore.decrypt(value.removePrefix(PREFIX)) }
            .getOrElse { "[conteúdo cifrado indisponível neste dispositivo]" }
        else -> value // compatibility with any pre-encryption local rows
    }

    companion object { private const val PREFIX = "enc:v1:" }
}
