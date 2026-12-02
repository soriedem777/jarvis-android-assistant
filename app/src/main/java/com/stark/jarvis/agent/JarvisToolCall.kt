package com.stark.jarvis.agent

import org.json.JSONObject

data class JarvisToolCall(
    val name: String,
    val index: Int = -1,
    val text: String = "",
    val direction: String = "forward",
    val packageName: String = "",
    val title: String = "",
    val description: String = "",
    val triggerAtMillis: Long = 0L,
    val memoryId: String = "",
    val url: String = "",
    val phoneNumber: String = ""
) {
    companion object {
        private const val MARKER = "<jarvis_tool>"
        private const val END_MARKER = "</jarvis_tool>"
        private val PACKAGE_PATTERN = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")

        /** Accept exactly one bounded JSON tool object from the local model. */
        fun parse(modelText: String): JarvisToolCall? = runCatching {
            val start = modelText.indexOf(MARKER)
            if (start < 0) return null
            val end = modelText.indexOf(END_MARKER, start + MARKER.length)
            if (end < 0) return null
            if (modelText.indexOf(MARKER, start + MARKER.length) >= 0) return null
            val raw = modelText.substring(start + MARKER.length, end).trim()
            if (raw.length > 8_000) return null
            val json = JSONObject(raw)
            val name = json.optString("name")
            if (!JarvisToolRegistry.contains(name)) return null

            fun validIndex(): Int? = json.optInt("index", -1).takeIf { it in 1..250 }
            when (name) {
                "read_screen" -> JarvisToolCall(name)
                "tap" -> JarvisToolCall(name, index = validIndex() ?: return null)
                "type_text" -> {
                    val index = validIndex() ?: return null
                    val text = json.optString("text").takeIf { it.isNotBlank() && it.length <= 4000 } ?: return null
                    JarvisToolCall(name, index = index, text = text)
                }
                "scroll" -> {
                    val direction = json.optString("direction", "forward")
                    if (direction !in setOf("forward", "backward")) return null
                    JarvisToolCall(name, direction = direction)
                }
                "open_app" -> {
                    val packageName = json.optString("package")
                    if (!PACKAGE_PATTERN.matches(packageName)) return null
                    JarvisToolCall(name, packageName = packageName)
                }
                "open_url" -> {
                    val value = json.optString("url").trim().take(2048)
                    val uri = java.net.URI(value)
                    val query = uri.query
                    if (!uri.scheme.equals("https", ignoreCase = true) ||
                        uri.host.isNullOrBlank() || uri.userInfo != null ||
                        (query?.length ?: 0) > 1024 ||
                        (uri.port != -1 && uri.port != 443)
                    ) return null
                    JarvisToolCall(name, url = uri.toASCIIString())
                }
                "dial_phone" -> {
                    val number = json.optString("number").trim().take(32)
                    val digits = number.count { it.isDigit() }
                    if (!number.matches(Regex("[+0-9 ()-]{6,32}")) || digits !in 6..15) return null
                    JarvisToolCall(name, phoneNumber = number)
                }
                "set_reminder" -> {
                    val title = json.optString("title").trim().take(120)
                    val trigger = json.optLong("triggerAtMillis", 0L)
                    if (title.isBlank() || trigger <= 0L) return null
                    JarvisToolCall(name, title = title, description = json.optString("description").take(500), triggerAtMillis = trigger)
                }
                "remember" -> {
                    val title = json.optString("title").trim().take(120)
                    val content = json.optString("content").trim().take(2000)
                    val category = json.optString("category", "user").take(40)
                    if (title.isBlank() || content.isBlank()) return null
                    JarvisToolCall(name, title = title, description = content, direction = category)
                }
                "forget_memory" -> {
                    val id = json.optString("id").take(180)
                    if (id.isBlank()) return null
                    JarvisToolCall(name, packageName = id, memoryId = id)
                }
                else -> null
            }
        }.getOrNull()
    }
}
