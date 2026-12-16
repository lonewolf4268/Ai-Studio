package com.aistudio.app.data.remote

import android.net.Uri
import com.aistudio.app.data.model.AiProviderType
import com.aistudio.app.data.model.Attachment
import com.aistudio.app.data.model.ChatMessage
import com.aistudio.app.data.model.CustomAiProvider
import com.aistudio.app.data.model.MessageSender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object EndpointValidator {

    data class ValidationResult(
        val isValid: Boolean,
        val normalizedUrl: String = "",
        val isLocalHost: Boolean = false,
        val errorMessage: String? = null
    )

    fun isLocalOrLanHost(host: String): Boolean {
        val h = host.lowercase().trim('[', ']')
        if (h == "localhost" || h == "127.0.0.1" || h == "::1" || h == "10.0.2.2" || h.endsWith(".local")) {
            return true
        }
        val parts = h.split(".")
        if (parts.size == 4) {
            val octets = parts.mapNotNull { it.toIntOrNull() }
            if (octets.size == 4) {
                val (a, b, _, _) = octets
                if (a == 10) return true
                if (a == 192 && b == 168) return true
                if (a == 172 && b in 16..31) return true
                if (a == 127) return true
            }
        }
        return false
    }

    fun validateBaseUrl(rawUrl: String): ValidationResult {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) {
            return ValidationResult(false, errorMessage = "Base URL is required.")
        }
        val uri = try {
            Uri.parse(trimmed)
        } catch (_: Exception) {
            return ValidationResult(false, errorMessage = "Invalid URL format.")
        }

        val scheme = uri.scheme?.lowercase() ?: ""
        val host = uri.host ?: ""
        if (host.isBlank()) {
            return ValidationResult(false, errorMessage = "Please enter a valid URL with a host (e.g. https://api.openai.com/v1).")
        }

        val isLocal = isLocalOrLanHost(host)
        return when (scheme) {
            "https" -> ValidationResult(true, normalizedUrl = trimmed, isLocalHost = isLocal)
            "http" -> {
                if (isLocal) {
                    ValidationResult(true, normalizedUrl = trimmed, isLocalHost = true)
                } else {
                    ValidationResult(
                        false,
                        isLocalHost = false,
                        errorMessage = "Remote endpoints must use HTTPS. HTTP is only allowed for localhost or local LAN hosts (e.g. 192.168.x.x, 10.0.2.2)."
                    )
                }
            }
            else -> ValidationResult(false, errorMessage = "URL must start with https:// (or http:// for local servers).")
        }
    }

    fun resolveChatCompletionsUrl(baseUrl: String): String {
        val clean = baseUrl.trim().trimEnd('/')
        return when {
            clean.endsWith("/chat/completions") -> clean
            clean.endsWith("/v1") || clean.endsWith("/v1beta") || Regex(".*/v\\d+$").matches(clean) -> "$clean/chat/completions"
            else -> "$clean/v1/chat/completions"
        }
    }

    fun resolveModelsUrl(baseUrl: String): String {
        val clean = baseUrl.trim().trimEnd('/')
        return when {
            clean.endsWith("/chat/completions") -> clean.removeSuffix("/chat/completions") + "/models"
            clean.endsWith("/models") -> clean
            clean.endsWith("/v1") || clean.endsWith("/v1beta") || Regex(".*/v\\d+$").matches(clean) -> "$clean/models"
            else -> "$clean/v1/models"
        }
    }

    fun resolveAnthropicMessagesUrl(baseUrl: String): String {
        val clean = baseUrl.trim().trimEnd('/')
        return when {
            clean.endsWith("/messages") -> clean
            clean.endsWith("/v1") -> "$clean/messages"
            else -> "$clean/v1/messages"
        }
    }
}

/**
 * Streaming client for custom OpenAI-compatible and Anthropic AI endpoints.
 */
class CustomAiService(
    private val getSystemInstruction: () -> String
) {

    fun streamChatResponse(
        provider: CustomAiProvider,
        history: List<ChatMessage>,
        attachments: List<Attachment>,
        userPrompt: String
    ): Flow<String> = flow {
        val urlCheck = EndpointValidator.validateBaseUrl(provider.baseUrl)
        if (!urlCheck.isValid) {
            throw IllegalArgumentException(urlCheck.errorMessage ?: "Invalid endpoint URL.")
        }
        if (provider.modelId.isBlank()) {
            throw IllegalArgumentException("Model ID is missing for ${provider.name}.")
        }
        if (!urlCheck.isLocalHost && provider.apiKey.isBlank()) {
            throw IllegalArgumentException("API Key is required for ${provider.name}. Edit the provider to add your API key.")
        }

        when (provider.providerType) {
            AiProviderType.ANTHROPIC -> {
                streamAnthropic(provider, urlCheck.normalizedUrl, history, attachments, userPrompt) { chunk ->
                    emit(chunk)
                }
            }
            AiProviderType.OPENAI_COMPATIBLE, AiProviderType.GEMINI -> {
                streamOpenAiCompatible(provider, urlCheck.normalizedUrl, history, attachments, userPrompt) { chunk ->
                    emit(chunk)
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun streamOpenAiCompatible(
        provider: CustomAiProvider,
        baseUrl: String,
        history: List<ChatMessage>,
        attachments: List<Attachment>,
        userPrompt: String,
        onChunk: suspend (String) -> Unit
    ) {
        val endpoint = EndpointValidator.resolveChatCompletionsUrl(baseUrl)
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            doInput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "text/event-stream")
            if (provider.apiKey.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer ${provider.apiKey.trim()}")
            }
            connectTimeout = 60000
            readTimeout = 60000
        }

        val messagesArr = JSONArray()
        val sysInstruction = getSystemInstruction().trim()
        if (sysInstruction.isNotBlank()) {
            messagesArr.put(JSONObject().apply {
                put("role", "system")
                put("content", sysInstruction)
            })
        }

        val sanitized = collectSanitizedTurns(history, attachments, userPrompt)
        for (turn in sanitized) {
            val role = if (turn.isUser) "user" else "assistant"
            val msgObj = JSONObject().apply {
                put("role", role)
                if (turn.isUser && provider.supportsVision && turn.attachments.any { !it.base64Data.isNullOrBlank() }) {
                    val contentArr = JSONArray()
                    for (att in turn.attachments) {
                        val dataUrl = toImageDataUrl(att)
                        if (dataUrl != null) {
                            contentArr.put(JSONObject().apply {
                                put("type", "image_url")
                                put("image_url", JSONObject().apply { put("url", dataUrl) })
                            })
                        }
                    }
                    val combinedText = buildTurnText(turn)
                    if (combinedText.isNotBlank()) {
                        contentArr.put(JSONObject().apply {
                            put("type", "text")
                            put("text", combinedText)
                        })
                    }
                    put("content", contentArr)
                } else {
                    put("content", buildTurnText(turn))
                }
            }
            messagesArr.put(msgObj)
        }

        val requestBody = JSONObject().apply {
            put("model", provider.modelId.trim())
            put("messages", messagesArr)
            put("stream", true)
            put("temperature", 0.7)
        }

        try {
            OutputStreamWriter(conn.outputStream, "UTF-8").use { writer ->
                writer.write(requestBody.toString())
                writer.flush()
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                throw Exception(parseErrorMessage(conn, code))
            }

            val contentType = conn.contentType?.lowercase() ?: ""
            val reader = BufferedReader(InputStreamReader(conn.inputStream, "UTF-8"))
            if (contentType.contains("application/json") && !contentType.contains("event-stream")) {
                // Non-streaming JSON fallback if server ignores stream=true
                val fullResp = reader.use { it.readText() }
                val json = JSONObject(fullResp)
                val content = json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content", "") ?: ""
                if (content.isNotBlank()) onChunk(content)
            } else {
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val trimmed = line!!.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val payload = trimmed.substring(5).trim()
                    if (payload == "[DONE]") break
                    try {
                        val chunkJson = JSONObject(payload)
                        val delta = chunkJson.optJSONArray("choices")
                            ?.optJSONObject(0)
                            ?.optJSONObject("delta")
                        val text = delta?.optString("content", "") ?: ""
                        if (text.isNotEmpty()) {
                            onChunk(text)
                        }
                    } catch (_: Exception) {}
                }
            }
        } finally {
            try {
                conn.disconnect()
            } catch (_: Exception) {}
        }
    }

    private suspend fun streamAnthropic(
        provider: CustomAiProvider,
        baseUrl: String,
        history: List<ChatMessage>,
        attachments: List<Attachment>,
        userPrompt: String,
        onChunk: suspend (String) -> Unit
    ) {
        val endpoint = EndpointValidator.resolveAnthropicMessagesUrl(baseUrl)
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            doInput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("x-api-key", provider.apiKey.trim())
            setRequestProperty("anthropic-version", "2023-06-01")
            connectTimeout = 60000
            readTimeout = 60000
        }

        val messagesArr = JSONArray()
        val sanitized = collectSanitizedTurns(history, attachments, userPrompt)
        for (turn in sanitized) {
            val role = if (turn.isUser) "user" else "assistant"
            val msgObj = JSONObject().apply {
                put("role", role)
                if (turn.isUser && provider.supportsVision && turn.attachments.any { !it.base64Data.isNullOrBlank() }) {
                    val blocks = JSONArray()
                    for (att in turn.attachments) {
                        val (mime, b64) = extractMimeAndBase64(att) ?: continue
                        blocks.put(JSONObject().apply {
                            put("type", "image")
                            put("source", JSONObject().apply {
                                put("type", "base64")
                                put("media_type", mime)
                                put("data", b64)
                            })
                        })
                    }
                    val combinedText = buildTurnText(turn)
                    if (combinedText.isNotBlank()) {
                        blocks.put(JSONObject().apply {
                            put("type", "text")
                            put("text", combinedText)
                        })
                    }
                    put("content", blocks)
                } else {
                    put("content", buildTurnText(turn))
                }
            }
            messagesArr.put(msgObj)
        }

        val requestBody = JSONObject().apply {
            put("model", provider.modelId.trim())
            put("max_tokens", 4096)
            put("stream", true)
            put("messages", messagesArr)
            val sysInstruction = getSystemInstruction().trim()
            if (sysInstruction.isNotBlank()) {
                put("system", sysInstruction)
            }
        }

        try {
            OutputStreamWriter(conn.outputStream, "UTF-8").use { writer ->
                writer.write(requestBody.toString())
                writer.flush()
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                throw Exception(parseErrorMessage(conn, code))
            }

            val reader = BufferedReader(InputStreamReader(conn.inputStream, "UTF-8"))
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val trimmed = line!!.trim()
                if (!trimmed.startsWith("data:")) continue
                val payload = trimmed.substring(5).trim()
                if (payload == "[DONE]") break
                try {
                    val event = JSONObject(payload)
                    if (event.optString("type") == "content_block_delta") {
                        val delta = event.optJSONObject("delta")
                        if (delta?.optString("type") == "text_delta") {
                            val text = delta.optString("text", "")
                            if (text.isNotEmpty()) onChunk(text)
                        }
                    }
                } catch (_: Exception) {}
            }
        } finally {
            try {
                conn.disconnect()
            } catch (_: Exception) {}
        }
    }

    suspend fun fetchModelsFromEndpoint(
        baseUrl: String,
        apiKey: String,
        providerType: AiProviderType
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        val check = EndpointValidator.validateBaseUrl(baseUrl)
        if (!check.isValid) {
            return@withContext Result.failure(IllegalArgumentException(check.errorMessage ?: "Invalid URL"))
        }

        if (providerType == AiProviderType.ANTHROPIC) {
            return@withContext Result.success(
                listOf(
                    "claude-sonnet-4-20250514",
                    "claude-3-7-sonnet-latest",
                    "claude-3-5-haiku-latest"
                )
            )
        }

        val modelsUrl = EndpointValidator.resolveModelsUrl(check.normalizedUrl)
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(modelsUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                if (apiKey.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                }
                connectTimeout = 15000
                readTimeout = 15000
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(Exception(parseErrorMessage(conn, code)))
            }

            val body = BufferedReader(InputStreamReader(conn.inputStream, "UTF-8")).use { it.readText() }
            val json = JSONObject(body)
            val dataArr = json.optJSONArray("data") ?: json.optJSONArray("models")
            val ids = mutableListOf<String>()
            if (dataArr != null) {
                for (i in 0 until dataArr.length()) {
                    val obj = dataArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", obj.optString("name", "")).trim()
                    if (id.isNotBlank()) ids.add(id)
                }
            }
            Result.success(ids.distinct().sorted())
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Exception) {}
        }
    }

    suspend fun generateSuggestions(
        provider: CustomAiProvider,
        history: List<ChatMessage>
    ): List<String> = withContext(Dispatchers.IO) {
        if (history.isEmpty()) return@withContext emptyList()
        val urlCheck = EndpointValidator.validateBaseUrl(provider.baseUrl)
        if (!urlCheck.isValid) return@withContext emptyList()
        if (!urlCheck.isLocalHost && provider.apiKey.isBlank()) return@withContext emptyList()

        try {
            val promptText = "Based on the following conversation, provide 3 short follow-up questions the user might ask next. Format strictly as a JSON array of 3 strings under 8 words each.\n\n" +
                history.takeLast(4).joinToString("\n") { "${it.sender.name}: ${it.message}" }

            val collected = StringBuilder()
            if (provider.providerType == AiProviderType.ANTHROPIC) {
                streamAnthropic(provider, urlCheck.normalizedUrl, emptyList(), emptyList(), promptText) {
                    collected.append(it)
                }
            } else {
                streamOpenAiCompatible(provider, urlCheck.normalizedUrl, emptyList(), emptyList(), promptText) {
                    collected.append(it)
                }
            }
            val text = collected.toString()
            val start = text.indexOf('[')
            val end = text.lastIndexOf(']')
            if (start != -1 && end > start) {
                val arr = JSONArray(text.substring(start, end + 1))
                val out = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i, "").trim()
                    if (item.isNotBlank()) out.add(item)
                }
                return@withContext out.take(3)
            }
        } catch (_: Exception) {}
        emptyList()
    }

    private data class SanitizedTurn(
        val isUser: Boolean,
        val text: String,
        val attachments: List<Attachment>
    )

    private fun collectSanitizedTurns(
        history: List<ChatMessage>,
        currentAttachments: List<Attachment>,
        currentPrompt: String
    ): List<SanitizedTurn> {
        val usable = history.filter {
            (it.sender == MessageSender.YOU || it.sender == MessageSender.AI) &&
                it.message.trim() != "Thinking..." &&
                !(it.message.isBlank() && it.attachments.isEmpty())
        }
        val firstUserIdx = usable.indexOfFirst { it.sender == MessageSender.YOU }
        val trimmedHistory = if (firstUserIdx != -1) usable.subList(firstUserIdx, usable.size) else emptyList()

        val turns = mutableListOf<SanitizedTurn>()
        for (msg in trimmedHistory) {
            val isUser = msg.sender == MessageSender.YOU
            if (turns.isNotEmpty() && turns.last().isUser == isUser) {
                val prev = turns.removeAt(turns.lastIndex)
                turns.add(
                    prev.copy(
                        text = listOf(prev.text, msg.message).filter { it.isNotBlank() }.joinToString("\n\n"),
                        attachments = prev.attachments + if (isUser) msg.attachments else emptyList()
                    )
                )
            } else {
                turns.add(SanitizedTurn(isUser, msg.message, if (isUser) msg.attachments else emptyList()))
            }
        }

        val needsCurrent = (currentPrompt.isNotBlank() || currentAttachments.isNotEmpty()) && (
            turns.isEmpty() || !turns.last().isUser || turns.last().text != currentPrompt
            )
        if (needsCurrent) {
            if (turns.isNotEmpty() && turns.last().isUser) {
                val prev = turns.removeAt(turns.lastIndex)
                turns.add(
                    prev.copy(
                        text = listOf(prev.text, currentPrompt).filter { it.isNotBlank() }.joinToString("\n\n"),
                        attachments = prev.attachments + currentAttachments
                    )
                )
            } else {
                turns.add(SanitizedTurn(true, currentPrompt.ifBlank { "Hello" }, currentAttachments))
            }
        }

        if (turns.isEmpty()) {
            turns.add(SanitizedTurn(true, currentPrompt.ifBlank { "Hello" }, currentAttachments))
        }
        return turns
    }

    private fun buildTurnText(turn: SanitizedTurn): String {
        val ocrParts = turn.attachments.mapNotNull { att ->
            att.extractedText?.takeIf { it.isNotBlank() }?.let { "[Extracted text from ${att.name}]:\n$it" }
        }
        return (ocrParts + listOf(turn.text)).filter { it.isNotBlank() }.joinToString("\n\n")
    }

    private fun extractMimeAndBase64(att: Attachment): Pair<String, String>? {
        val raw = att.base64Data ?: return null
        val clean = if (raw.contains(",")) raw.substringAfter(",") else raw
        if (clean.isBlank()) return null
        val mime = att.mimeType.ifBlank { "image/jpeg" }
        return mime to clean.trim()
    }

    private fun toImageDataUrl(att: Attachment): String? {
        val (mime, b64) = extractMimeAndBase64(att) ?: return null
        return "data:$mime;base64,$b64"
    }

    private fun parseErrorMessage(conn: HttpURLConnection, code: Int): String {
        return try {
            val stream = conn.errorStream ?: conn.inputStream
            val errText = BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() }
            val json = JSONObject(errText)
            json.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
                ?: "API request failed with HTTP $code"
        } catch (_: Exception) {
            "API request failed with HTTP $code"
        }
    }
}
