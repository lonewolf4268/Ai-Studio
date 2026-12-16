package com.aistudio.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.app.R
import com.aistudio.app.data.model.Attachment
import com.aistudio.app.data.model.ChatMessage
import com.aistudio.app.data.model.MessageSender
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageItemView(
    message: ChatMessage,
    isStreaming: Boolean = false,
    onRetry: () -> Unit,
    onEdit: (String) -> Unit,
    onDelete: () -> Unit,
    onReaction: (String?) -> Unit,
    onSuggestionClick: (String) -> Unit,
    onOpenSettings: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var isEditing by remember { mutableStateOf(false) }
    var editInputText by remember { mutableStateOf(message.message) }
    var isCopied by remember { mutableStateOf(false) }
    var previewAttachment by remember { mutableStateOf<Attachment?>(null) }

    val isUser = message.sender == MessageSender.YOU
    val isAppError = message.sender == MessageSender.APP

    previewAttachment?.let { att ->
        ImagePreviewDialog(
            attachment = att,
            onDismiss = { previewAttachment = null }
        )
    }

    LaunchedEffect(isCopied) {
        if (isCopied) {
            delay(2000)
            isCopied = false
        }
    }

    val copyToClipboard = {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val label = if (isUser) "User Message" else "AI Response"
            clipboard.setPrimaryClip(ClipData.newPlainText(label, message.message))
            isCopied = true
            Toast.makeText(
                context,
                if (isUser) "Message copied to clipboard" else "AI response copied to clipboard",
                Toast.LENGTH_SHORT
            ).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Copy failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        // Sender Header with Avatar Badge & Timestamp
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                start = if (isUser) 56.dp else 2.dp,
                end = if (isUser) 2.dp else 20.dp,
                bottom = 4.dp
            )
        ) {
            if (!isUser) {
                if (isAppError) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.app_launcher_icon),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            Text(
                text = if (isUser) "You" else if (isAppError) "System Alert" else "Gemini AI",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isAppError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )

            if (isStreaming && !isUser) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                        val dotAlpha by infiniteTransition.animateFloat(
                            initialValue = 0.35f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(600, easing = LinearEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "dotAlpha"
                        )
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = dotAlpha), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Streaming",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = message.timestamp,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }

        // Attachments if any
        if (message.attachments.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .padding(
                        start = if (isUser) 56.dp else 0.dp,
                        end = if (isUser) 0.dp else 20.dp,
                        top = 2.dp,
                        bottom = 6.dp
                    )
                    .fillMaxWidth()
            ) {
                items(message.attachments) { att ->
                    val isImage = att.mimeType.startsWith("image/") || att.base64Data != null || att.uri.startsWith("camera://")
                    if (isImage) {
                        MessageImageThumbnail(
                            attachment = att,
                            onClick = { previewAttachment = att }
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = att.name, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Message Bubble with Long-Press to Copy
        val hasCodeBlock = message.message.contains("```")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (isUser) 56.dp else 0.dp,
                    end = if (isUser) 0.dp else 20.dp
                ),
            contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isUser) 18.dp else 6.dp,
                    bottomEnd = if (isUser) 6.dp else 18.dp
                ),
                color = when {
                    isAppError -> MaterialTheme.colorScheme.errorContainer
                    isUser -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = when {
                    isAppError -> BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                    isUser -> null
                    else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                },
                tonalElevation = if (isUser || isAppError) 0.dp else 1.dp,
                modifier = Modifier
                    .then(
                        if (!isUser || hasCodeBlock) {
                            Modifier.fillMaxWidth()
                        } else {
                            Modifier.wrapContentSize(Alignment.CenterEnd)
                        }
                    )
                    .clip(
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isUser) 18.dp else 6.dp,
                            bottomEnd = if (isUser) 6.dp else 18.dp
                        )
                    )
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { copyToClipboard() }
                    )
            ) {
                Column(
                    modifier = Modifier
                        .then(if (!isUser || hasCodeBlock) Modifier.fillMaxWidth() else Modifier.wrapContentSize())
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (isEditing) {
                        OutlinedTextField(
                            value = editInputText,
                            onValueChange = { editInputText = it },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            TextButton(onClick = { isEditing = false }) {
                                Text(
                                    "Cancel",
                                    color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = {
                                    isEditing = false
                                    onEdit(editInputText)
                                },
                                colors = if (isUser) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    ButtonDefaults.buttonColors()
                                }
                            ) {
                                Text("Save & Resend")
                            }
                        }
                    } else {
                        RenderMarkdownContent(
                            markdown = message.message,
                            isUser = isUser,
                            isError = isAppError,
                            isStreaming = isStreaming
                        )

                        if (isAppError && onOpenSettings != null && (message.message.contains("API Key", ignoreCase = true) || message.message.contains("Settings", ignoreCase = true))) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onOpenSettings() },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Configure API Key")
                            }
                        }
                    }
                }
            }
        }

        // Action Toolbar (Copy, Reactions, Retry, Edit, Delete) with full 48dp accessible touch targets
        if (!isStreaming) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(
                    top = 2.dp,
                    start = if (isUser) 56.dp else 0.dp,
                    end = if (isUser) 0.dp else 20.dp
                )
            ) {
                IconButton(
                    onClick = copyToClipboard,
                    modifier = Modifier.testTag("copy_response_button")
                ) {
                    Icon(
                        imageVector = if (isCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = "Copy Response",
                        tint = if (isCopied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }

                if (!isUser && !isAppError) {
                    IconButton(
                        onClick = {
                            val next = if (message.reaction == "thumbs-up") null else "thumbs-up"
                            onReaction(next)
                        }
                    ) {
                        Icon(
                            imageVector = if (message.reaction == "thumbs-up") Icons.Default.ThumbUp else Icons.Default.ThumbUpOffAlt,
                            contentDescription = "Like",
                            tint = if (message.reaction == "thumbs-up") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            val next = if (message.reaction == "thumbs-down") null else "thumbs-down"
                            onReaction(next)
                        }
                    ) {
                        Icon(
                            imageVector = if (message.reaction == "thumbs-down") Icons.Default.ThumbDown else Icons.Default.ThumbDownOffAlt,
                            contentDescription = "Dislike",
                            tint = if (message.reaction == "thumbs-down") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(onClick = onRetry) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Regenerate",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                if (isUser) {
                    IconButton(
                        onClick = {
                            editInputText = message.message
                            isEditing = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Prompt",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.75f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        // Quick follow-up suggestion chips
        if (message.suggestions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp, end = 20.dp)
            ) {
                items(message.suggestions) { suggestion ->
                    SuggestionChip(
                        onClick = { onSuggestionClick(suggestion) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RenderMarkdownContent(
    markdown: String,
    isUser: Boolean,
    isError: Boolean,
    isStreaming: Boolean = false
) {
    val textColor = when {
        isError -> MaterialTheme.colorScheme.onErrorContainer
        isUser -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }

    if (isStreaming && (markdown.isBlank() || markdown.trim() == "Thinking...")) {
        TypingDotsIndicator(color = MaterialTheme.colorScheme.primary)
        return
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (markdown.contains("```")) {
            val segments = markdown.split("```")
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                segments.forEachIndexed { index, segment ->
                    if (index % 2 == 0) {
                        if (segment.isNotBlank()) {
                            MarkdownText(
                                markdown = segment.trim(),
                                textColor = textColor,
                                fontSize = 14.sp,
                                isOnPrimary = isUser,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        val lines = segment.lines()
                        val firstLine = lines.firstOrNull()?.trim() ?: ""
                        val isLang = firstLine.isNotBlank() && firstLine.length <= 15 && firstLine.all { it.isLetterOrDigit() || it == '+' || it == '#' || it == '-' }
                        val lang = if (isLang) firstLine else "code"
                        val codeContent = if (isLang) {
                            if (lines.size > 1) lines.drop(1).joinToString("\n") else ""
                        } else {
                            segment
                        }

                        CodeBlockView(
                            language = lang,
                            code = codeContent,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            MarkdownText(
                markdown = markdown,
                textColor = textColor,
                fontSize = 14.sp,
                isOnPrimary = isUser,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (isStreaming) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                BlinkingCursor(color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun TypingDotsIndicator(color: Color = MaterialTheme.colorScheme.primary) {
    val infiniteTransition = rememberInfiniteTransition(label = "dots")
    val dot1Offset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = EaseInOutQuad),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )
    val dot2Offset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, delayMillis = 140, easing = EaseInOutQuad),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )
    val dot3Offset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, delayMillis = 280, easing = EaseInOutQuad),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(y = dot1Offset.dp)
                .size(6.dp)
                .background(color, CircleShape)
        )
        Box(
            modifier = Modifier
                .offset(y = dot2Offset.dp)
                .size(6.dp)
                .background(color, CircleShape)
        )
        Box(
            modifier = Modifier
                .offset(y = dot3Offset.dp)
                .size(6.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Thinking...",
            style = MaterialTheme.typography.bodySmall,
            color = color.copy(alpha = 0.85f),
            fontStyle = FontStyle.Italic
        )
    }
}

@Composable
fun BlinkingCursor(color: Color = MaterialTheme.colorScheme.primary) {
    val infiniteTransition = rememberInfiniteTransition(label = "cursor")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(450, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlpha"
    )

    Box(
        modifier = Modifier
            .padding(start = 2.dp)
            .size(width = 8.dp, height = 15.dp)
            .background(color.copy(alpha = alpha), RoundedCornerShape(2.dp))
    )
}

@Composable
private fun MessageImageThumbnail(
    attachment: Attachment,
    onClick: () -> Unit
) {
    val imageBitmap = rememberAttachmentBitmap(attachment, targetSizePx = 300)

    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
        modifier = Modifier
            .size(96.dp, 74.dp)
            .clickable { onClick() }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = attachment.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
