package de.notizen.app.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/**
 * Lightweight Markdown preview for headings, paragraphs, lists, quotes, rules,
 * fenced code, bold/italic text, inline code and links. It intentionally does
 * not execute HTML or load remote resources.
 */
@Composable
fun MarkdownPreview(markdown: String, modifier: Modifier = Modifier) {
    val blocks = remember(markdown) { parseMarkdown(markdown) }
    val linkColor = MaterialTheme.colorScheme.primary

    SelectionContainer {
        Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (blocks.isEmpty()) {
                Text(
                    text = "Nichts zu zeigen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                blocks.forEach { block -> MarkdownBlockView(block, linkColor) }
            }
        }
    }
}

@Composable
private fun MarkdownBlockView(block: MarkdownBlock, linkColor: Color) {
    when (block) {
        is MarkdownBlock.Heading -> Text(
            text = inlineMarkdown(block.text, linkColor),
            style = when (block.level) {
                1 -> MaterialTheme.typography.headlineMedium
                2 -> MaterialTheme.typography.headlineSmall
                3 -> MaterialTheme.typography.titleLarge
                4 -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.titleSmall
            },
            fontWeight = FontWeight.Bold,
        )

        is MarkdownBlock.Paragraph -> Text(
            text = inlineMarkdown(block.text, linkColor),
            style = MaterialTheme.typography.bodyLarge,
        )

        is MarkdownBlock.Bullet -> Row(Modifier.fillMaxWidth()) {
            Text(
                text = "•",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = inlineMarkdown(block.text, linkColor),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
        }

        is MarkdownBlock.Ordered -> Row(Modifier.fillMaxWidth()) {
            Text(
                text = "${block.marker}.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = inlineMarkdown(block.text, linkColor),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
        }

        is MarkdownBlock.Quote -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        RoundedCornerShape(2.dp),
                    ),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = inlineMarkdown(block.text, linkColor),
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }

        is MarkdownBlock.Code -> Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = block.lines.joinToString("\n"),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                modifier = Modifier.padding(12.dp),
            )
        }

        MarkdownBlock.Rule -> HorizontalDivider(
            modifier = Modifier.padding(vertical = 2.dp),
        )

        MarkdownBlock.Spacer -> Spacer(Modifier.height(2.dp))
    }
}

private sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class Bullet(val text: String) : MarkdownBlock
    data class Ordered(val marker: String, val text: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class Code(val lines: List<String>) : MarkdownBlock
    data object Rule : MarkdownBlock
    data object Spacer : MarkdownBlock
}

private val ORDERED_LIST = Regex("^(\\d+)\\.\\s+(.*)$")
private val RULE = setOf("---", "***", "___")

private fun parseMarkdown(source: String): List<MarkdownBlock> {
    if (source.isBlank()) return emptyList()

    val lines = source.replace("\r\n", "\n").split('\n')
    val blocks = mutableListOf<MarkdownBlock>()
    var index = 0

    while (index < lines.size) {
        val line = lines[index]
        val trimmed = line.trim()

        when {
            trimmed.startsWith("```") -> {
                val code = mutableListOf<String>()
                index++
                while (index < lines.size && !lines[index].trim().startsWith("```")) {
                    code += lines[index]
                    index++
                }
                if (index < lines.size) index++
                blocks += MarkdownBlock.Code(code)
            }

            trimmed.isEmpty() -> {
                if (blocks.isNotEmpty() && blocks.last() !is MarkdownBlock.Spacer) {
                    blocks += MarkdownBlock.Spacer
                }
                index++
            }

            trimmed in RULE -> {
                blocks += MarkdownBlock.Rule
                index++
            }

            trimmed.startsWith("#") -> {
                val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 6)
                blocks += MarkdownBlock.Heading(
                    level = level,
                    text = trimmed.drop(level).trimStart(),
                )
                index++
            }

            trimmed.startsWith(">") -> {
                val quote = mutableListOf<String>()
                while (index < lines.size && lines[index].trim().startsWith(">")) {
                    quote += lines[index].trim().removePrefix(">").trimStart()
                    index++
                }
                blocks += MarkdownBlock.Quote(quote.joinToString(" "))
            }

            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ") -> {
                blocks += MarkdownBlock.Bullet(trimmed.drop(2))
                index++
            }

            ORDERED_LIST.matches(trimmed) -> {
                val match = ORDERED_LIST.matchEntire(trimmed)
                blocks += MarkdownBlock.Ordered(
                    marker = match?.groupValues?.get(1).orEmpty(),
                    text = match?.groupValues?.get(2).orEmpty(),
                )
                index++
            }

            else -> {
                val paragraph = mutableListOf<String>()
                while (index < lines.size && !isBlockStart(lines[index])) {
                    paragraph += lines[index].trim()
                    index++
                }
                blocks += MarkdownBlock.Paragraph(paragraph.joinToString(" "))
            }
        }
    }

    while (blocks.lastOrNull() is MarkdownBlock.Spacer) blocks.removeLast()
    return blocks
}

private fun isBlockStart(line: String): Boolean {
    val trimmed = line.trim()
    return trimmed.isEmpty() ||
        trimmed.startsWith("```") ||
        trimmed.startsWith("#") ||
        trimmed.startsWith(">") ||
        trimmed.startsWith("- ") ||
        trimmed.startsWith("* ") ||
        trimmed.startsWith("+ ") ||
        trimmed in RULE ||
        ORDERED_LIST.matches(trimmed)
}

private fun inlineMarkdown(text: String, linkColor: Color): AnnotatedString =
    buildAnnotatedString {
        var index = 0
        while (index < text.length) {
            when {
                text.startsWith("**", index) -> {
                    val end = text.indexOf("**", startIndex = index + 2)
                    if (end > index + 2) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(text.substring(index + 2, end))
                        }
                        index = end + 2
                    } else {
                        append(text[index])
                        index++
                    }
                }

                text[index] == '`' -> {
                    val end = text.indexOf('`', index + 1)
                    if (end > index + 1) {
                        withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                            append(text.substring(index + 1, end))
                        }
                        index = end + 1
                    } else {
                        append(text[index])
                        index++
                    }
                }

                text[index] == '*' || text[index] == '_' -> {
                    val marker = text[index]
                    val end = text.indexOf(marker, index + 1)
                    if (end > index + 1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(text.substring(index + 1, end))
                        }
                        index = end + 1
                    } else {
                        append(text[index])
                        index++
                    }
                }

                text[index] == '[' -> {
                    val closeBracket = text.indexOf(']', index + 1)
                    val hasTarget = closeBracket > index + 1 &&
                        closeBracket + 1 < text.length &&
                        text[closeBracket + 1] == '('
                    val closeParen = if (hasTarget) {
                        text.indexOf(')', closeBracket + 2)
                    } else {
                        -1
                    }
                    if (hasTarget && closeParen > closeBracket + 2) {
                        val label = text.substring(index + 1, closeBracket)
                        val target = text.substring(closeBracket + 2, closeParen)
                        withStyle(
                            SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ) {
                            append(label)
                        }
                        if (label != target) {
                            append(" ")
                            withStyle(
                                SpanStyle(
                                    color = linkColor,
                                    textDecoration = TextDecoration.Underline,
                                ),
                            ) {
                                append(target)
                            }
                        }
                        index = closeParen + 1
                    } else {
                        append(text[index])
                        index++
                    }
                }

                else -> {
                    append(text[index])
                    index++
                }
            }
        }
    }
