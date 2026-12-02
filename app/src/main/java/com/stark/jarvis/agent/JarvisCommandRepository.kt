package com.stark.jarvis.agent

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class JarvisQuickCommand(
    val id: String,
    val title: String,
    val prompt: String
)

data class JarvisRoutine(
    val id: String,
    val title: String,
    val steps: List<String>
)

/**
 * Stores user-created prompts locally using Android Keystore-backed encryption.
 * Routines are intentionally step-driven: each step requires a separate user action.
 */
class JarvisCommandRepository(context: Context) {
    companion object {
        private const val PREFS_NAME = "jarvis_command_center_secure"
        private const val KEY_QUICK_COMMANDS = "quick_commands"
        private const val KEY_ROUTINES = "routines"
        private const val MAX_QUICK_COMMANDS = 30
        private const val MAX_ROUTINES = 20
        private const val MAX_STEPS = 10
    }

    @Suppress("DEPRECATION")
    private val prefs by lazy {
        val masterKey = MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context.applicationContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    @Synchronized
    fun quickCommands(): List<JarvisQuickCommand> = runCatching {
        val array = JSONArray(prefs.getString(KEY_QUICK_COMMANDS, "[]"))
        buildList<JarvisQuickCommand> {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                val prompt = item.optString("prompt").trim()
                if (title.isNotBlank() && prompt.isNotBlank()) {
                    add(JarvisQuickCommand(item.optString("id"), title, prompt))
                }
            }
        }
    }.getOrDefault(emptyList())

    @Synchronized
    fun routines(): List<JarvisRoutine> = runCatching {
        val array = JSONArray(prefs.getString(KEY_ROUTINES, "[]"))
        buildList<JarvisRoutine> {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                val stepsArray = item.optJSONArray("steps") ?: JSONArray()
                val steps = buildList<String> {
                    for (j in 0 until stepsArray.length()) {
                        val step = stepsArray.optString(j).trim()
                        if (step.isNotBlank()) add(step)
                    }
                }
                if (title.isNotBlank() && steps.isNotEmpty()) {
                    add(JarvisRoutine(item.optString("id"), title, steps.take(MAX_STEPS)))
                }
            }
        }
    }.getOrDefault(emptyList())

    @Synchronized
    fun addQuickCommand(titleInput: String, promptInput: String): Boolean {
        val title = titleInput.trim().take(40)
        val prompt = promptInput.trim().take(500)
        if (title.isBlank() || prompt.isBlank()) return false
        val current = quickCommands()
        if (current.size >= MAX_QUICK_COMMANDS ||
            current.any { it.title.equals(title, ignoreCase = true) }
        ) return false
        val updated = current + JarvisQuickCommand(UUID.randomUUID().toString(), title, prompt)
        saveQuickCommands(updated)
        return true
    }

    @Synchronized
    fun removeQuickCommand(id: String) {
        saveQuickCommands(quickCommands().filterNot { it.id == id })
    }

    @Synchronized
    fun addRoutine(titleInput: String, stepsInput: List<String>): Boolean {
        val title = titleInput.trim().take(40)
        val steps = stepsInput.map { it.trim().take(500) }.filter { it.isNotBlank() }.take(MAX_STEPS)
        if (title.isBlank() || steps.isEmpty()) return false
        val current = routines()
        if (current.size >= MAX_ROUTINES ||
            current.any { it.title.equals(title, ignoreCase = true) }
        ) return false
        val updated = current + JarvisRoutine(UUID.randomUUID().toString(), title, steps)
        saveRoutines(updated)
        return true
    }

    @Synchronized
    fun removeRoutine(id: String) {
        saveRoutines(routines().filterNot { it.id == id })
    }

    private fun saveQuickCommands(items: List<JarvisQuickCommand>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().put("id", item.id).put("title", item.title).put("prompt", item.prompt))
        }
        prefs.edit().putString(KEY_QUICK_COMMANDS, array.toString()).apply()
    }

    private fun saveRoutines(items: List<JarvisRoutine>) {
        val array = JSONArray()
        items.forEach { item ->
            val steps = JSONArray()
            item.steps.forEach { step -> steps.put(step) }
            array.put(JSONObject().put("id", item.id).put("title", item.title).put("steps", steps))
        }
        prefs.edit().putString(KEY_ROUTINES, array.toString()).apply()
    }
}
