package com.aistudio.app.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.aistudio.app.data.model.AiProviderType
import com.aistudio.app.data.model.Attachment
import com.aistudio.app.data.model.ChatSession
import com.aistudio.app.data.model.CustomAiProvider
import com.aistudio.app.data.model.DefaultGeminiModels
import com.aistudio.app.data.model.GeminiModelOption
import com.aistudio.app.data.model.PromptTemplate
import com.aistudio.app.data.remote.EndpointValidator
import com.aistudio.app.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

data class PersonaPreset(
    val name: String,
    val icon: String,
    val instruction: String
)

val personaPresets = listOf(
    PersonaPreset("General AI", "🤖", "You are a helpful, versatile, and accurate AI assistant."),
    PersonaPreset("Software Engineer", "💻", "You are an expert Senior Software Engineer. Provide clean, production-ready code with concise explanations, edge cases, and best architectural practices."),
    PersonaPreset("Technical Writer", "✍️", "You are a skilled technical writer. Format information clearly using bold headings, structured bullet points, clean markdown, and concise prose."),
    PersonaPreset("Patient Tutor", "🎓", "You are a patient, encouraging tutor. Explain complex concepts step-by-step using clear analogies, and ask engaging follow-up questions."),
    PersonaPreset("Direct & Concise", "⚡", "You are a direct, zero-fluff AI assistant. Provide short, precise answers without preamble, disclaimers, or repetitive filler."),
    PersonaPreset("Creative Writer", "🎨", "You are an imaginative storyteller and creative writer. Craft rich, engaging, vivid descriptions and creative prose.")
)

@Composable
fun ServerSettingsDialog(
    currentApiKey: String,
    currentModel: String,
    currentInstruction: String,
    availableModels: List<GeminiModelOption> = DefaultGeminiModels.chatModels,
    customProviders: List<CustomAiProvider> = emptyList(),
    activeCustomProviderId: String? = null,
    onSelectCustomProvider: (String) -> Unit = {},
    onSaveCustomProvider: (CustomAiProvider) -> Unit = {},
    onDeleteCustomProvider: (String) -> Unit = {},
    onFetchCustomModels: suspend (String, String, AiProviderType) -> Result<List<String>> = { _, _, _ -> Result.success(emptyList()) },
    onDismiss: () -> Unit,
    onSave: (apiKey: String, model: String, instruction: String) -> Unit
) {
    var apiKeyInput by remember { mutableStateOf(currentApiKey) }
    var isApiKeyVisible by remember { mutableStateOf(false) }
    var selectedModel by remember { mutableStateOf(currentModel) }
    var instructionInput by remember { mutableStateOf(currentInstruction) }
    var isModelMenuOpen by remember { mutableStateOf(false) }
    var showCustomProviderEditor by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<CustomAiProvider?>(null) }

    if (showCustomProviderEditor) {
        CustomProviderDialog(
            existingProvider = editingProvider,
            onFetchModels = onFetchCustomModels,
            onSave = { provider ->
                onSaveCustomProvider(provider)
                showCustomProviderEditor = false
                editingProvider = null
            },
            onDelete = editingProvider?.let { p ->
                {
                    onDeleteCustomProvider(p.id)
                    showCustomProviderEditor = false
                    editingProvider = null
                }
            },
            onDismiss = {
                showCustomProviderEditor = false
                editingProvider = null
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        ),
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding()
            .padding(vertical = 12.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Psychology,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("AI Persona & Settings", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section 1: Persona & System Instruction
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "System Persona & Instructions",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Choose a preset persona or define custom instructions for Gemini to follow in all conversations:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Persona Presets Chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(personaPresets) { preset ->
                            val isSelected = instructionInput.trim() == preset.instruction.trim()
                            FilterChip(
                                selected = isSelected,
                                onClick = { instructionInput = preset.instruction },
                                label = {
                                    Text("${preset.icon} ${preset.name}", fontSize = 12.sp)
                                },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                } else null
                            )
                        }
                    }

                    // System Instruction Text Field
                    OutlinedTextField(
                        value = instructionInput,
                        onValueChange = { instructionInput = it },
                        label = { Text("System Instruction / Persona Prompt") },
                        placeholder = { Text("Define how the AI should answer, its tone, or expertise...") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("system_instruction_input"),
                        shape = RoundedCornerShape(12.dp),
                        supportingText = {
                            Text(
                                text = "${instructionInput.length} characters",
                                fontSize = 11.sp,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End
                            )
                        }
                    )
                }

                HorizontalDivider()

                // Section 2: AI Model Selection
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "AI Model Selection",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = availableModels.find { it.id == selectedModel }?.let { "${it.displayName} (${it.id})" } ?: selectedModel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Model Architecture") },
                            trailingIcon = {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Select Model")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { isModelMenuOpen = true }
                        )
                        DropdownMenu(
                            expanded = isModelMenuOpen,
                            onDismissRequest = { isModelMenuOpen = false },
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .heightIn(max = 320.dp)
                        ) {
                            availableModels.forEach { model ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(model.displayName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                            Text("${model.id} • ${model.description}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    },
                                    trailingIcon = if (selectedModel == model.id) {
                                        { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                    } else null,
                                    onClick = {
                                        selectedModel = model.id
                                        isModelMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Section 3: Gemini API Key
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "API Configuration",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("Gemini API Key") },
                        placeholder = { Text("AIzaSy...") },
                        singleLine = true,
                        visualTransformation = if (isApiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { isApiKeyVisible = !isApiKeyVisible }) {
                                Icon(
                                    imageVector = if (isApiKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle Visibility"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("api_key_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                HorizontalDivider()

                // Section 4: Custom AI Providers (OpenAI-Compatible, Anthropic, Local)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Custom AI Providers",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "OpenAI-compatible, Anthropic, or local Ollama/LM Studio",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                editingProvider = null
                                showCustomProviderEditor = true
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", fontSize = 12.sp)
                        }
                    }

                    if (customProviders.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No custom endpoints saved yet. Tap Add to connect OpenAI, OpenRouter, Groq, Claude, or a local server.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            customProviders.forEach { provider ->
                                val isActive = provider.id == activeCustomProviderId
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isActive) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onSelectCustomProvider(provider.id)
                                            onDismiss()
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = provider.name,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (isActive) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MaterialTheme.colorScheme.primary
                                                    ) {
                                                        Text(
                                                            text = "Active",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "${provider.providerType.label} • ${provider.modelId}",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingProvider = provider
                                                showCustomProviderEditor = true
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit ${provider.name}",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(apiKeyInput.trim(), selectedModel, instructionInput.trim())
                    onDismiss()
                },
                modifier = Modifier.testTag("save_settings_button")
            ) {
                Text("Save Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private data class CustomEndpointPreset(
    val label: String,
    val type: AiProviderType,
    val baseUrl: String,
    val sampleModel: String
)

private val customEndpointPresets = listOf(
    CustomEndpointPreset("OpenAI", AiProviderType.OPENAI_COMPATIBLE, "https://api.openai.com/v1", "gpt-4o"),
    CustomEndpointPreset("OpenRouter", AiProviderType.OPENAI_COMPATIBLE, "https://openrouter.ai/api/v1", "openai/gpt-4o-mini"),
    CustomEndpointPreset("Groq", AiProviderType.OPENAI_COMPATIBLE, "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile"),
    CustomEndpointPreset("Ollama (Local)", AiProviderType.OPENAI_COMPATIBLE, "http://10.0.2.2:11434/v1", "llama3.2"),
    CustomEndpointPreset("Anthropic", AiProviderType.ANTHROPIC, "https://api.anthropic.com/v1", "claude-sonnet-4-20250514")
)

@Composable
fun CustomProviderDialog(
    existingProvider: CustomAiProvider? = null,
    onFetchModels: suspend (String, String, AiProviderType) -> Result<List<String>>,
    onSave: (CustomAiProvider) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var name by remember { mutableStateOf(existingProvider?.name ?: "") }
    var providerType by remember { mutableStateOf(existingProvider?.providerType ?: AiProviderType.OPENAI_COMPATIBLE) }
    var baseUrl by remember { mutableStateOf(existingProvider?.baseUrl ?: "") }
    var apiKey by remember { mutableStateOf(existingProvider?.apiKey ?: "") }
    var isKeyVisible by remember { mutableStateOf(false) }
    var modelId by remember { mutableStateOf(existingProvider?.modelId ?: "") }
    var supportsVision by remember { mutableStateOf(existingProvider?.supportsVision ?: true) }

    var isFetchingModels by remember { mutableStateOf(false) }
    var fetchedModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var showFetchedMenu by remember { mutableStateOf(false) }
    var fetchStatusMessage by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val urlValidation = remember(baseUrl) {
        if (baseUrl.isBlank()) null else EndpointValidator.validateBaseUrl(baseUrl)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        ),
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding()
            .padding(vertical = 12.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (existingProvider == null) "Add Custom AI" else "Edit Custom AI",
                    fontWeight = FontWeight.Bold
                )
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete Custom AI",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Quick Presets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Quick Presets",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(customEndpointPresets) { preset ->
                            SuggestionChip(
                                onClick = {
                                    if (name.isBlank()) name = preset.label
                                    providerType = preset.type
                                    baseUrl = preset.baseUrl
                                    if (modelId.isBlank()) modelId = preset.sampleModel
                                    validationError = null
                                    fetchStatusMessage = null
                                },
                                label = { Text(preset.label, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                // Protocol Type
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "API Format",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(AiProviderType.OPENAI_COMPATIBLE, AiProviderType.ANTHROPIC).forEach { type ->
                            FilterChip(
                                selected = providerType == type,
                                onClick = { providerType = type },
                                label = { Text(type.label, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text("Profile Name") },
                    placeholder = { Text("e.g. OpenAI GPT-4o or Local Ollama") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it; validationError = null; fetchStatusMessage = null },
                    label = { Text("Base URL") },
                    placeholder = { Text("https://api.openai.com/v1 or http://10.0.2.2:11434/v1") },
                    singleLine = true,
                    isError = urlValidation != null && !urlValidation.isValid,
                    supportingText = {
                        when {
                            urlValidation != null && !urlValidation.isValid -> {
                                Text(urlValidation.errorMessage ?: "Invalid URL", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                            }
                            urlValidation?.isLocalHost == true -> {
                                Text("Local/LAN endpoint detected (HTTP permitted).", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                            }
                            urlValidation?.isValid == true -> {
                                Text("HTTPS endpoint validated.", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it; validationError = null },
                    label = {
                        Text(if (urlValidation?.isLocalHost == true) "API Key (optional for local)" else "API Key")
                    },
                    placeholder = { Text("sk-...") },
                    singleLine = true,
                    visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { isKeyVisible = !isKeyVisible }) {
                            Icon(
                                imageVector = if (isKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle Key Visibility"
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Model ID + Fetch Models from endpoint
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = modelId,
                            onValueChange = { modelId = it; validationError = null },
                            label = { Text("Model ID") },
                            placeholder = { Text("e.g. gpt-4o, llama3.2, claude-sonnet-4-20250514") },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                coroutineScope.launch {
                                    isFetchingModels = true
                                    fetchStatusMessage = null
                                    val result = onFetchModels(baseUrl, apiKey, providerType)
                                    isFetchingModels = false
                                    result.onSuccess { list ->
                                        if (list.isNotEmpty()) {
                                            fetchedModels = list
                                            showFetchedMenu = true
                                            fetchStatusMessage = "Found ${list.size} models"
                                        } else {
                                            fetchStatusMessage = "No models returned; enter Model ID manually."
                                        }
                                    }.onFailure { err ->
                                        fetchStatusMessage = err.message ?: "Could not fetch models"
                                    }
                                }
                            },
                            enabled = !isFetchingModels && baseUrl.isNotBlank(),
                            modifier = Modifier.padding(top = 6.dp).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isFetchingModels) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Fetch", fontSize = 12.sp)
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = showFetchedMenu,
                        onDismissRequest = { showFetchedMenu = false },
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .heightIn(max = 280.dp)
                    ) {
                        fetchedModels.forEach { id ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = id,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp
                                    )
                                },
                                onClick = {
                                    modelId = id
                                    showFetchedMenu = false
                                }
                            )
                        }
                    }
                }

                if (!fetchStatusMessage.isNullOrBlank()) {
                    Text(
                        text = fetchStatusMessage!!,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Supports Vision (Images)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Send image attachments as multimodal payloads",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = supportsVision,
                        onCheckedChange = { supportsVision = it }
                    )
                }

                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val check = EndpointValidator.validateBaseUrl(baseUrl)
                    when {
                        name.isBlank() -> validationError = "Please enter a profile name."
                        !check.isValid -> validationError = check.errorMessage ?: "Invalid Base URL."
                        modelId.isBlank() -> validationError = "Please enter or fetch a Model ID."
                        !check.isLocalHost && apiKey.isBlank() -> validationError = "API Key is required for remote endpoints."
                        else -> {
                            onSave(
                                CustomAiProvider(
                                    id = existingProvider?.id ?: "custom-${System.currentTimeMillis()}",
                                    name = name.trim(),
                                    providerType = providerType,
                                    baseUrl = check.normalizedUrl,
                                    apiKey = apiKey.trim(),
                                    modelId = modelId.trim(),
                                    supportsVision = supportsVision
                                )
                            )
                        }
                    }
                }
            ) {
                Text("Save & Use")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun EditSessionDialog(
    session: ChatSession,
    onDismiss: () -> Unit,
    onSave: (title: String, category: String, tags: List<String>) -> Unit
) {
    var titleInput by remember { mutableStateOf(session.title) }
    var selectedCategory by remember { mutableStateOf(session.category) }
    var tagsInput by remember { mutableStateOf(session.tags.joinToString(", ")) }
    var isCategoryMenuOpen by remember { mutableStateOf(false) }

    val categories = listOf("General", "Work", "Coding", "Personal")

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        ),
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding()
            .padding(vertical = 12.dp),
        title = {
            Text("Edit Chat Session", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                // Category Dropdown (tappable anywhere on field)
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedCategory,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = {
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Select Category")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { isCategoryMenuOpen = true }
                    )
                    DropdownMenu(
                        expanded = isCategoryMenuOpen,
                        onDismissRequest = { isCategoryMenuOpen = false }
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                trailingIcon = if (selectedCategory == cat) {
                                    { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                } else null,
                                onClick = {
                                    selectedCategory = cat
                                    isCategoryMenuOpen = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = tagsInput,
                    onValueChange = { tagsInput = it },
                    label = { Text("Tags (comma-separated)") },
                    placeholder = { Text("kotlin, ai, refactor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedTags = tagsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    onSave(titleInput.trim(), selectedCategory, parsedTags)
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun PromptTemplatesDialog(
    templates: List<PromptTemplate>,
    onSelectTemplate: (String) -> Unit,
    onSaveTemplates: (List<PromptTemplate>) -> Unit,
    onDismiss: () -> Unit
) {
    var showAddCustom by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newPrompt by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        ),
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding()
            .padding(vertical = 12.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Prompt Templates", fontWeight = FontWeight.Bold)
                IconButton(onClick = { showAddCustom = !showAddCustom }) {
                    Icon(
                        imageVector = if (showAddCustom) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = "Add Template"
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                if (showAddCustom) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                    ) {
                        Text("Create New Template", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            placeholder = { Text("Template Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )
                        OutlinedTextField(
                            value = newPrompt,
                            onValueChange = { newPrompt = it },
                            placeholder = { Text("Prompt text...") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )
                        Button(
                            onClick = {
                                if (newTitle.isNotBlank() && newPrompt.isNotBlank()) {
                                    val newT = PromptTemplate(
                                        id = "custom-${System.currentTimeMillis()}",
                                        title = newTitle.trim(),
                                        prompt = newPrompt.trim()
                                    )
                                    onSaveTemplates(templates + newT)
                                    newTitle = ""
                                    newPrompt = ""
                                    showAddCustom = false
                                }
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Add")
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(templates) { template ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectTemplate(template.prompt)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = template.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = template.prompt,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onSaveTemplates(templates.filter { it.id != template.id })
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Delete template",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun rememberAttachmentBitmap(attachment: Attachment, targetSizePx: Int = 400): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(attachment, targetSizePx) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(attachment, targetSizePx) {
        kotlinx.coroutines.Dispatchers.IO.let { dispatcher ->
            kotlinx.coroutines.withContext(dispatcher) {
                bitmap = decodeAttachmentBitmap(context, attachment, targetSizePx)
            }
        }
    }

    return bitmap
}

fun decodeAttachmentBitmap(context: Context, attachment: Attachment, targetSizePx: Int = 400): ImageBitmap? {
    return try {
        if (!attachment.base64Data.isNullOrBlank()) {
            val cleanBase64 = if (attachment.base64Data.contains(",")) {
                attachment.base64Data.substringAfter(",")
            } else {
                attachment.base64Data
            }
            val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            if (targetSizePx <= 0) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } else {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                options.inSampleSize = calculateInSampleSize(options, targetSizePx, targetSizePx)
                options.inJustDecodeBounds = false
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
            }
        } else if (attachment.uri.isNotBlank() && !attachment.uri.startsWith("camera://")) {
            val uri = Uri.parse(attachment.uri)
            if (targetSizePx <= 0) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            } else {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                }
                options.inSampleSize = calculateInSampleSize(options, targetSizePx, targetSizePx)
                options.inJustDecodeBounds = false
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
                }
            }
        } else {
            null
        }
    } catch (e: Exception) {
        null
    }
}

private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
    val (height: Int, width: Int) = options.outHeight to options.outWidth
    var inSampleSize = 1
    if (height > reqHeight || width > reqWidth) {
        val halfHeight: Int = height / 2
        val halfWidth: Int = width / 2
        while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize
}

@Composable
fun ImagePreviewDialog(
    attachment: Attachment,
    onDismiss: () -> Unit,
    onRemove: (() -> Unit)? = null
) {
    val imageBitmap = rememberAttachmentBitmap(attachment, targetSizePx = 1200)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        ),
        modifier = Modifier
            .fillMaxWidth(0.95f)
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding()
            .padding(vertical = 12.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Image Preview",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = attachment.name,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }
        },
        text = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 220.dp, max = 420.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(12.dp))
                    .padding(8.dp)
            ) {
                if (imageBitmap != null) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = attachment.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("preview_full_image")
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Loading preview...",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (onRemove != null) {
                    Button(
                        onClick = onRemove,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("dialog_remove_image_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Remove Image")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                OutlinedButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}

