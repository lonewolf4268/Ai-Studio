package com.aistudio.app.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.speech.RecognizerIntent
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aistudio.app.R
import com.aistudio.app.data.model.Attachment
import com.aistudio.app.data.model.ChatMessage
import com.aistudio.app.data.model.ChatSession
import com.aistudio.app.data.model.MessageSender
import com.aistudio.app.ui.components.*
import com.aistudio.app.ui.viewmodel.ChatViewModel
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ChatScreen(
    viewModel: ChatViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var isSettingsOpen by remember { mutableStateOf(false) }
    var isTemplatesOpen by remember { mutableStateOf(false) }
    var sessionToEdit by remember { mutableStateOf<ChatSession?>(null) }

    val currentSession = remember(uiState.sessions, uiState.currentSessionId) {
        uiState.sessions.find { it.id == uiState.currentSessionId }
    }

    // Auto scroll to bottom when new messages arrive or when streaming
    LaunchedEffect(uiState.messages.size, uiState.streamingText) {
        if (uiState.autoScroll && (uiState.messages.isNotEmpty() || uiState.streamingText.isNotEmpty())) {
            val targetIndex = (uiState.messages.size + (if (uiState.isStreaming) 1 else 0)) - 1
            if (targetIndex >= 0) {
                listState.animateScrollToItem(targetIndex)
            }
        }
    }

    // Camera Capture Launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            try {
                val outputStream = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
                val bytes = outputStream.toByteArray()
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val base64DataUrl = "data:image/jpeg;base64,$base64"
                val filename = "Photo_${System.currentTimeMillis()}.jpg"

                val attachment = Attachment(
                    uri = "camera://$filename",
                    mimeType = "image/jpeg",
                    name = filename,
                    base64Data = base64DataUrl
                )
                viewModel.addAttachment(attachment)
                Toast.makeText(context, "Photo attached successfully", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to capture photo: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Camera Permission Launcher
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            cameraLauncher.launch()
        } else {
            Toast.makeText(context, "Camera permission is required to capture photos", Toast.LENGTH_LONG).show()
        }
    }

    // Gallery Image Picker Launcher
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        for (uri in uris) {
            try {
                val contentResolver = context.contentResolver
                val mimeType = contentResolver.getType(uri) ?: "image/jpeg"
                val inputStream: InputStream? = contentResolver.openInputStream(uri)
                val bytes = inputStream?.readBytes()
                if (bytes != null) {
                    val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    val base64DataUrl = "data:$mimeType;base64,$base64"
                    val filename = "Image_${System.currentTimeMillis()}.${mimeType.substringAfter("/")}"
                    val attachment = Attachment(
                        uri = uri.toString(),
                        mimeType = mimeType,
                        name = filename,
                        base64Data = base64DataUrl
                    )
                    viewModel.addAttachment(attachment)
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Could not load image: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    var isListeningSpeech by remember { mutableStateOf(false) }

    // Speech Recognition Launcher
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListeningSpeech = false
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (!matches.isNullOrEmpty()) {
                val spokenText = matches[0]
                inputText = if (inputText.isBlank()) spokenText else "$inputText $spokenText"
                Toast.makeText(context, "Speech added to prompt", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Microphone Permission Launcher for Speech-to-Text
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            try {
                isListeningSpeech = true
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Dictate prompt to Gemini AI...")
                }
                speechLauncher.launch(intent)
            } catch (e: Exception) {
                isListeningSpeech = false
                Toast.makeText(context, "Speech recognition is not available on this device", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Microphone permission is required for voice dictation", Toast.LENGTH_LONG).show()
        }
    }

    val startVoiceInput: () -> Unit = {
        if (androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            try {
                isListeningSpeech = true
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Dictate prompt to Gemini AI...")
                }
                speechLauncher.launch(intent)
            } catch (e: Exception) {
                isListeningSpeech = false
                Toast.makeText(context, "Speech recognition is not available on this device", Toast.LENGTH_SHORT).show()
            }
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Export Transcript Action (PDF, Text, or Markdown File)
    val handleExportTranscript: (String) -> Unit = { format ->
        coroutineScope.launch {
            try {
                val file = viewModel.exportTranscriptFile(context, format)
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val mimeType = when (format.lowercase()) {
                    "pdf" -> "application/pdf"
                    "md" -> "text/markdown"
                    else -> "text/plain"
                }
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TITLE, file.name)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooserTitle = when (format.lowercase()) {
                    "pdf" -> "Export Chat as PDF Document"
                    "md" -> "Export Chat as Markdown"
                    else -> "Export Chat as Text File"
                }
                val shareIntent = Intent.createChooser(sendIntent, chooserTitle)
                context.startActivity(shareIntent)
            } catch (e: Exception) {
                Toast.makeText(context, "Export error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val activePersonaName = remember(uiState.systemInstruction) {
        val sys = uiState.systemInstruction.trim()
        val matched = personaPresets.find { it.instruction.trim() == sys }
        matched?.name ?: if (sys.isNotBlank()) "Custom" else "General AI"
    }

    val activeCustomProvider = remember(uiState.activeCustomProviderId, uiState.customProviders) {
        uiState.customProviders.find { it.id == uiState.activeCustomProviderId }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            NavDrawerContent(
                sessions = uiState.sessions,
                currentSessionId = uiState.currentSessionId,
                selectedCategory = uiState.categoryFilter,
                searchQuery = uiState.searchQuery,
                onSearchQueryChange = { viewModel.setSearchQuery(it) },
                onCategorySelect = { viewModel.setCategoryFilter(it) },
                onSessionSelect = { sessionId ->
                    viewModel.selectSession(sessionId)
                    coroutineScope.launch { drawerState.close() }
                },
                onNewChatClick = {
                    viewModel.createNewSession(uiState.categoryFilter.takeIf { it != "All" } ?: "General")
                    coroutineScope.launch { drawerState.close() }
                },
                onTogglePin = { viewModel.togglePinSession(it) },
                onEditSession = { sessionToEdit = it },
                onDeleteSession = { viewModel.deleteSession(it) }
            )
        }
    ) {
        Scaffold(
            topBar = {
                ChatTopBar(
                    title = currentSession?.title ?: "AI Studio",
                    category = currentSession?.category ?: "General",
                    activePersona = activePersonaName,
                    onMenuClick = { coroutineScope.launch { drawerState.open() } },
                    onOpenSettings = { isSettingsOpen = true },
                    onOpenTemplates = { isTemplatesOpen = true },
                    onClearChat = { viewModel.clearChat() },
                    onExportTranscript = handleExportTranscript,
                    onToggleDarkMode = { viewModel.toggleDarkMode() },
                    isDarkMode = uiState.isDarkMode ?: false
                )
            },
            bottomBar = {
                ChatInputBar(
                    inputText = inputText,
                    onInputTextChange = { inputText = it },
                    stagedAttachments = uiState.stagedAttachments,
                    onRemoveAttachment = { viewModel.removeAttachment(it) },
                    onPickImage = { imagePickerLauncher.launch("image/*") },
                    onTakePhoto = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    onVoiceInputClick = startVoiceInput,
                    onOpenTemplates = { isTemplatesOpen = true },
                    selectedModel = uiState.modelName,
                    availableModels = uiState.availableModels,
                    customProviders = uiState.customProviders,
                    activeCustomProviderId = uiState.activeCustomProviderId,
                    isRefreshingModels = uiState.isRefreshingModels,
                    onSelectModel = { viewModel.updateModel(it) },
                    onSelectCustomProvider = { viewModel.selectCustomProvider(it) },
                    onSaveCustomProvider = { viewModel.saveCustomProvider(it, activate = true) },
                    onDeleteCustomProvider = { viewModel.deleteCustomProvider(it) },
                    onFetchCustomModels = { url, key, type ->
                        viewModel.fetchCustomProviderModels(url, key, type)
                    },
                    onRefreshModels = { viewModel.refreshAvailableModels() },
                    onSend = {
                        val text = inputText
                        inputText = ""
                        viewModel.sendMessage(text)
                    },
                    onStopStreaming = { viewModel.stopStreaming() },
                    isStreaming = uiState.isStreaming,
                    isLoading = uiState.isLoading,
                    isListening = isListeningSpeech
                )
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                if (uiState.messages.isEmpty() && !uiState.isStreaming) {
                    // Studio Welcome / Empty State with atmospheric glow & interactive quick-start cards
                    val glowPrimary = MaterialTheme.colorScheme.primary
                    val glowSecondary = MaterialTheme.colorScheme.secondary

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(bottom = 18.dp)
                                .drawBehind {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                glowPrimary.copy(alpha = 0.24f),
                                                glowSecondary.copy(alpha = 0.12f),
                                                Color.Transparent
                                            )
                                        ),
                                        radius = size.maxDimension * 0.85f
                                    )
                                }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                tonalElevation = 4.dp,
                                shadowElevation = 10.dp,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                )
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.app_launcher_icon),
                                    contentDescription = "AI Studio app icon",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(104.dp)
                                        .clip(RoundedCornerShape(28.dp))
                                )
                            }
                        }

                        Text(
                            text = "Welcome to AI Studio",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Multimodal reasoning, code synthesis, and instant visual analysis.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 360.dp)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Active Model & Persona Pill
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .minimumInteractiveComponentSize()
                                .clickable { isSettingsOpen = true }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (activeCustomProvider != null) {
                                        "${activeCustomProvider.name} (${activeCustomProvider.modelId}) • $activePersonaName"
                                    } else {
                                        "${uiState.modelName} • $activePersonaName"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Interactive Quick-Start Cards
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.widthIn(max = 460.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                WelcomeQuickCard(
                                    icon = Icons.Default.Code,
                                    title = "Write & Explain Code",
                                    subtitle = "Architecture, snippets & debug",
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        viewModel.sendMessage("Write a clean Kotlin coroutine example with structured error handling and explain how it works.")
                                    }
                                )
                                WelcomeQuickCard(
                                    icon = Icons.Default.ImageSearch,
                                    title = "Analyze an Image",
                                    subtitle = "OCR, diagrams & visual Q&A",
                                    accentColor = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        imagePickerLauncher.launch("image/*")
                                    }
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                WelcomeQuickCard(
                                    icon = Icons.Default.Lightbulb,
                                    title = "Brainstorm Ideas",
                                    subtitle = "Product plans & outlines",
                                    accentColor = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        viewModel.sendMessage("Help me outline a step-by-step product plan and key features for a modern mobile app.")
                                    }
                                )
                                WelcomeQuickCard(
                                    icon = Icons.Default.AutoAwesome,
                                    title = "Prompt Templates",
                                    subtitle = "Reuse curated workflows",
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        isTemplatesOpen = true
                                    }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("chat_message_list"),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)
                    ) {
                        // Render historical and active messages from Room database
                        items(uiState.messages, key = { it.id }) { msg ->
                            val isMsgStreaming = uiState.isStreaming && msg.id == uiState.streamingMessageId
                            val displayMsg = if (isMsgStreaming && uiState.streamingText.isNotBlank()) {
                                msg.copy(message = uiState.streamingText)
                            } else {
                                msg
                            }
                            MessageItemView(
                                message = displayMsg,
                                isStreaming = isMsgStreaming,
                                onRetry = { viewModel.retryMessage(msg.id) },
                                onEdit = { newText -> viewModel.editMessage(msg.id, newText) },
                                onDelete = { viewModel.deleteMessage(msg.id) },
                                onReaction = { reaction -> viewModel.setReaction(msg.id, reaction) },
                                onSuggestionClick = { suggestion ->
                                    viewModel.sendMessage(suggestion)
                                },
                                onOpenSettings = { isSettingsOpen = true }
                            )
                        }

                        // Render active streaming message fallback item if not yet present in uiState.messages
                        if (uiState.isStreaming && uiState.streamingMessageId != null && uiState.messages.none { it.id == uiState.streamingMessageId }) {
                            item(key = uiState.streamingMessageId) {
                                val tempMsg = ChatMessage(
                                    id = uiState.streamingMessageId!!,
                                    sessionId = uiState.currentSessionId,
                                    sender = MessageSender.AI,
                                    message = if (uiState.streamingText.isNotBlank()) uiState.streamingText else "Thinking...",
                                    timestamp = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
                                    createdAt = System.currentTimeMillis()
                                )
                                MessageItemView(
                                    message = tempMsg,
                                    isStreaming = true,
                                    onRetry = {},
                                    onEdit = {},
                                    onDelete = {},
                                    onReaction = {},
                                    onSuggestionClick = {}
                                )
                            }
                        }
                    }
                }

                // Scroll to bottom floating button if scrolled up
                val showScrollButton by remember {
                    derivedStateOf {
                        listState.firstVisibleItemIndex > 2
                    }
                }

                AnimatedVisibility(
                    visible = showScrollButton,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            coroutineScope.launch {
                                val total = uiState.messages.size + (if (uiState.isStreaming) 1 else 0)
                                if (total > 0) listState.animateScrollToItem(total - 1)
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = CircleShape,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                        modifier = Modifier.testTag("scroll_to_bottom_button")
                    ) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Scroll to Bottom")
                    }
                }
            }
        }
    }

    // Settings Dialog
    if (isSettingsOpen) {
        ServerSettingsDialog(
            currentApiKey = uiState.apiKey,
            currentModel = uiState.modelName,
            currentInstruction = uiState.systemInstruction,
            availableModels = uiState.availableModels,
            customProviders = uiState.customProviders,
            activeCustomProviderId = uiState.activeCustomProviderId,
            onSelectCustomProvider = { viewModel.selectCustomProvider(it) },
            onSaveCustomProvider = { viewModel.saveCustomProvider(it, activate = true) },
            onDeleteCustomProvider = { viewModel.deleteCustomProvider(it) },
            onFetchCustomModels = { url, key, type ->
                viewModel.fetchCustomProviderModels(url, key, type)
            },
            onDismiss = { isSettingsOpen = false },
            onSave = { apiKey, model, instruction ->
                if (apiKey != uiState.apiKey) {
                    viewModel.updateApiKey(apiKey)
                }
                if (model != uiState.modelName) {
                    viewModel.updateModel(model)
                }
                viewModel.updateSystemInstruction(instruction)
            }
        )
    }

    // Session Edit Dialog
    sessionToEdit?.let { session ->
        EditSessionDialog(
            session = session,
            onDismiss = { sessionToEdit = null },
            onSave = { title, category, tags ->
                viewModel.renameSession(session.id, title, category, tags)
                sessionToEdit = null
            }
        )
    }

    // Prompt Templates Dialog
    if (isTemplatesOpen) {
        PromptTemplatesDialog(
            templates = uiState.templates,
            onSelectTemplate = { prompt ->
                inputText = prompt
            },
            onSaveTemplates = { newTemplates ->
                viewModel.saveTemplates(newTemplates)
            },
            onDismiss = { isTemplatesOpen = false }
        )
    }
}

@Composable
private fun WelcomeQuickCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        tonalElevation = 1.dp,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
