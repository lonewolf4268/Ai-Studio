package com.aistudio.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.app.ui.theme.JetBrainsMonoFontFamily

/**
 * Custom Compose Markdown renderer supporting bold, italics, headers (#, ##, ###),
 * blockquotes (>), dividers (---), bullet lists, numbered lists, inline code (`code`), and links.
 */
@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: TextUnit = 14.sp,
    isOnPrimary: Boolean = false
) {
    val lines = markdown.lines()
    val inlineCodeBg = if (isOnPrimary) {
        Color.White.copy(alpha = 0.18f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    }
    val inlineCodeFg = if (isOnPrimary) {
        Color.White
    } else {
        MaterialTheme.colorScheme.primary
    }
    val linkColor = if (isOnPrimary) {
        Color.White
    } else {
        MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        for (line in lines) {
            val trimmed = line.trim()

            when {
                // Horizontal Divider
                trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = textColor.copy(alpha = 0.2f)
                    )
                }
                // Headers
                trimmed.startsWith("# ") -> {
                    Text(
                        text = parseMarkdownInline(trimmed.substring(2), textColor, inlineCodeBg, inlineCodeFg, linkColor),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = (fontSize.value + 4).sp
                        ),
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                }
                trimmed.startsWith("## ") -> {
                    Text(
                        text = parseMarkdownInline(trimmed.substring(3), textColor, inlineCodeBg, inlineCodeFg, linkColor),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = (fontSize.value + 2).sp
                        ),
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }
                trimmed.startsWith("### ") -> {
                    Text(
                        text = parseMarkdownInline(trimmed.substring(4), textColor, inlineCodeBg, inlineCodeFg, linkColor),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = (fontSize.value + 1).sp
                        ),
                        modifier = Modifier.padding(top = 3.dp, bottom = 1.dp)
                    )
                }
                // Blockquote
                trimmed.startsWith("> ") -> {
                    Row(
                        modifier = Modifier
                            .padding(vertical = 3.dp)
                            .height(IntrinsicSize.Min)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(
                                    if (isOnPrimary) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.primary,
                                    RoundedCornerShape(2.dp)
                                )
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = parseMarkdownInline(trimmed.substring(2), textColor.copy(alpha = 0.88f), inlineCodeBg, inlineCodeFg, linkColor),
                            fontSize = fontSize,
                            fontStyle = FontStyle.Italic,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 1.dp)
                        )
                    }
                }
                // Bullet List
                trimmed.startsWith("* ") || trimmed.startsWith("- ") -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 2.dp)
                    ) {
                        Text(
                            text = "•",
                            color = if (isOnPrimary) Color.White else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = fontSize,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = parseMarkdownInline(trimmed.substring(2), textColor, inlineCodeBg, inlineCodeFg, linkColor),
                            fontSize = fontSize,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                // Numbered List (e.g. "1. " or "1. item")
                trimmed.matches(Regex("^\\d+\\.\\s*.*")) -> {
                    val dotIdx = trimmed.indexOf('.')
                    val num = trimmed.substring(0, dotIdx + 1)
                    val content = trimmed.substring(dotIdx + 1).trim()

                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 2.dp)
                    ) {
                        Text(
                            text = num,
                            color = if (isOnPrimary) Color.White else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = fontSize,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        if (content.isNotBlank()) {
                            Text(
                                text = parseMarkdownInline(content, textColor, inlineCodeBg, inlineCodeFg, linkColor),
                                fontSize = fontSize,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
                // Regular Paragraph line
                else -> {
                    if (trimmed.isNotBlank()) {
                        Text(
                            text = parseMarkdownInline(trimmed, textColor, inlineCodeBg, inlineCodeFg, linkColor),
                            fontSize = fontSize,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 1.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

/**
 * Parses inline markdown styling: **bold**, *italic*, `code`, and [links](url).
 */
private fun parseMarkdownInline(
    text: String,
    defaultColor: Color,
    inlineCodeBg: Color,
    inlineCodeFg: Color,
    linkColor: Color
): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        val len = text.length

        while (i < len) {
            when {
                // Bold (**text**)
                i + 1 < len && text[i] == '*' && text[i + 1] == '*' -> {
                    val endIdx = text.indexOf("**", i + 2)
                    if (endIdx != -1) {
                        val boldText = text.substring(i + 2, endIdx)
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = defaultColor)) {
                            append(boldText)
                        }
                        i = endIdx + 2
                        continue
                    }
                }
                // Italic (*text*)
                text[i] == '*' -> {
                    val endIdx = text.indexOf('*', i + 1)
                    if (endIdx != -1) {
                        val italicText = text.substring(i + 1, endIdx)
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = defaultColor)) {
                            append(italicText)
                        }
                        i = endIdx + 1
                        continue
                    }
                }
                // Inline Code (`code`, ‘code’, `code', etc.)
                text[i] == '`' || text[i] == '‘' || text[i] == '´' -> {
                    var endIdx = -1
                    for (k in i + 1 until len) {
                        val ch = text[k]
                        if (ch == '`' || ch == '’' || ch == '\'' || ch == '´') {
                            endIdx = k
                            break
                        }
                    }
                    if (endIdx != -1) {
                        val codeText = text.substring(i + 1, endIdx)
                        withStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                background = inlineCodeBg,
                                color = inlineCodeFg,
                                fontWeight = FontWeight.Medium
                            )
                        ) {
                            append(" $codeText ")
                        }
                        i = endIdx + 1
                        continue
                    }
                }
                // Links ([text](url))
                text[i] == '[' -> {
                    val closeBracket = text.indexOf(']', i + 1)
                    if (closeBracket != -1 && closeBracket + 1 < len && text[closeBracket + 1] == '(') {
                        val closeParen = text.indexOf(')', closeBracket + 2)
                        if (closeParen != -1) {
                            val label = text.substring(i + 1, closeBracket)
                            withStyle(
                                SpanStyle(
                                    color = linkColor,
                                    fontWeight = FontWeight.Medium,
                                    textDecoration = TextDecoration.Underline
                                )
                            ) {
                                append(label)
                            }
                            i = closeParen + 1
                            continue
                        }
                    }
                }
            }

            append(text[i])
            i++
        }
    }
}
