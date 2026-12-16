package com.aistudio.app.data.model

import java.io.Serializable

enum class MessageSender {
    YOU,
    AI,
    APP
}

enum class AiProviderType(val label: String) {
    GEMINI("Google Gemini"),
    OPENAI_COMPATIBLE("OpenAI-Compatible"),
    ANTHROPIC("Anthropic Claude")
}

data class CustomAiProvider(
    val id: String,
    val name: String,
    val providerType: AiProviderType = AiProviderType.OPENAI_COMPATIBLE,
    val baseUrl: String,
    val apiKey: String,
    val modelId: String,
    val supportsVision: Boolean = true
) : Serializable

data class Attachment(
    val uri: String,
    val mimeType: String,
    val name: String,
    val extractedText: String? = null,
    val base64Data: String? = null
) : Serializable

data class ChatMessage(
    val id: String,
    val sessionId: String,
    val sender: MessageSender,
    val message: String,
    val timestamp: String,
    val createdAt: Long = System.currentTimeMillis(),
    val attachments: List<Attachment> = emptyList(),
    val reaction: String? = null, // "thumbs-up" | "thumbs-down"
    val suggestions: List<String> = emptyList()
) : Serializable

data class ChatSession(
    val id: String,
    val title: String,
    val category: String = "General",
    val tags: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) : Serializable

data class PromptTemplate(
    val id: String,
    val title: String,
    val prompt: String
) : Serializable

data class GeminiModelOption(
    val id: String,
    val displayName: String,
    val description: String,
    val category: String = "Gemini"
) : Serializable

object DefaultGeminiModels {
    val chatModels: List<GeminiModelOption> = listOf(
        // Gemini 2.5 (Recommended / Stable)
        GeminiModelOption("gemini-2.5-flash", "Gemini 2.5 Flash", "Recommended • Fast & multimodal", "Gemini 2.5"),
        GeminiModelOption("gemini-2.5-pro", "Gemini 2.5 Pro", "Stable Pro reasoning & coding", "Gemini 2.5"),
        GeminiModelOption("gemini-2.5-flash-lite", "Gemini 2.5 Flash-Lite", "Lightweight & low latency", "Gemini 2.5"),
        // Gemini 4 Series
        GeminiModelOption("gemini-4-hydrogen", "Gemini 4 Hydrogen", "Next-gen Gemini 4 Hydrogen", "Gemini 4"),
        GeminiModelOption("gemini-4-carbon", "Gemini 4 Carbon", "Gemini 4 Carbon reasoning model", "Gemini 4"),
        GeminiModelOption("gemini-4-argon", "Gemini 4 Argon", "Gemini 4 Argon model", "Gemini 4"),
        GeminiModelOption("gemini-4-neon", "Gemini 4 Neon", "Gemini 4 Neon model", "Gemini 4"),
        // Gemini 3.x Series
        GeminiModelOption("gemini-3.8-flash", "Gemini 3.8 Flash", "Fast high-capability multimodal", "Gemini 3.x"),
        GeminiModelOption("gemini-3.7-flash", "Gemini 3.7 Flash", "Fast multimodal reasoning", "Gemini 3.x"),
        GeminiModelOption("gemini-3.6-flash", "Gemini 3.6 Flash", "Fast general-purpose assistant", "Gemini 3.x"),
        GeminiModelOption("gemini-3.5-flash", "Gemini 3.5 Flash", "Intelligent & fast", "Gemini 3.x"),
        GeminiModelOption("gemini-3.5-flash-lite", "Gemini 3.5 Flash Lite", "Lightweight & responsive", "Gemini 3.x"),
        GeminiModelOption("gemini-3.1-pro-preview", "Gemini 3.1 Pro Preview", "Advanced reasoning & coding", "Gemini 3.x"),
        GeminiModelOption("gemini-3.1-pro-preview-customtools", "Gemini 3.1 Pro Custom Tools", "Optimized for custom tool use", "Gemini 3.x"),
        GeminiModelOption("gemini-3.1-flash-lite", "Gemini 3.1 Flash Lite", "Fast lightweight preview", "Gemini 3.x"),
        GeminiModelOption("gemini-3-flash-preview", "Gemini 3 Flash Preview", "Gemini 3 Flash preview", "Gemini 3.x"),
        // Omni & Latest Aliases
        GeminiModelOption("gemini-omni-1.2-flash", "Gemini Omni 1.2 Flash", "Omni 1.2 multimodal flash", "Omni & Gemma"),
        GeminiModelOption("gemini-omni-1.1-flash", "Gemini Omni 1.1 Flash", "Omni 1.1 multimodal flash", "Omni & Gemma"),
        GeminiModelOption("gemini-omni-flash-preview", "Gemini Omni Flash Preview", "Omni multimodal preview", "Omni & Gemma"),
        GeminiModelOption("gemini-flash-latest", "Gemini Flash Latest", "Always latest Flash release", "Gemini 2.5"),
        GeminiModelOption("gemini-pro-latest", "Gemini Pro Latest", "Always latest Pro release", "Gemini 2.5"),
        GeminiModelOption("gemini-flash-lite-latest", "Gemini Flash-Lite Latest", "Always latest Flash-Lite", "Gemini 2.5"),
        // Gemma 4 Open Models
        GeminiModelOption("gemma-4-31b-it", "Gemma 4 31B IT", "Open instruction-tuned 31B", "Omni & Gemma"),
        GeminiModelOption("gemma-4-26b-a4b-it", "Gemma 4 26B A4B IT", "Efficient MoE instruction-tuned", "Omni & Gemma")
    )

    fun displayNameFor(modelId: String, models: List<GeminiModelOption> = chatModels): String {
        return models.find { it.id == modelId }?.displayName ?: modelId
    }
}
