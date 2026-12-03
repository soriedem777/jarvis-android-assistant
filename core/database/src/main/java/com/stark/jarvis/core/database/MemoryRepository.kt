package com.stark.jarvis.core.database

import com.stark.jarvis.core.security.JarvisDataProtectionPolicy
import com.stark.jarvis.core.security.KeystoreSecretStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/** Room repository that encrypts memory title/content with a non-exportable Android Keystore key. */
class MemoryRepository(
    private val dao: MemoryDao,
    private val secretStore: KeystoreSecretStore = KeystoreSecretStore("jarvis_memory_v1")
) {
    fun observeAll(): Flow<List<MemoryEntity>> =
        dao.getAllMemories().map { rows -> rows.map { migrateAndDecode(it) } }

    suspend fun recent(limit: Int = 8): List<MemoryEntity> =
        dao.getRecentMemories(limit.coerceIn(1, 50)).map { migrateAndDecode(it) }

    /**
     * explicitUserRequest must be true only after the user explicitly asked to save the
     * information. Sensitive identifiers and credentials are rejected until a review UI exists.
     */
    suspend fun remember(
        category: String,
        title: String,
        content: String,
        confidence: Float = 0.8f,
        explicitUserRequest: Boolean = false
    ) {
        val rejection = JarvisDataProtectionPolicy.memoryRejectionReason(
            title = title,
            content = content,
            explicitUserRequest = explicitUserRequest
        )
        require(rejection == null) { rejection ?: "Memória rejeitada pela política de segurança." }

        // Fail closed: if Keystore encryption fails, do not persist plaintext.
        val encryptedTitle = encrypt(title)
        val encryptedContent = encrypt(content)
        dao.insertMemory(
            MemoryEntity(
                id = UUID.randomUUID().toString(),
                category = category.take(40),
                title = encryptedTitle,
                content = encryptedContent,
                createdAt = System.currentTimeMillis(),
                confidence = confidence.coerceIn(0f, 1f)
            )
        )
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
            }.getOrNull()
                ?: return row.copy(
                    title = "[memória antiga não protegida; conteúdo ocultado]",
                    content = "[conteúdo indisponível por falha na proteção]"
                )

            // REPLACE stores the encrypted version before any plaintext is returned to callers.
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
        // Never return legacy plaintext if migration was skipped or failed.
        else -> "[memória antiga não protegida; conteúdo ocultado]"
    }

    companion object { private const val PREFIX = "enc:v1:" }
}
