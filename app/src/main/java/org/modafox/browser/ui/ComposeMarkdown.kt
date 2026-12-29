package org.modafox.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.ui.theme.LocalModaFoxColors

internal sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class BulletItem(val indentLevel: Int, val text: String) : MarkdownBlock
    data class OrderedItem(val indentLevel: Int, val number: String, val text: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class CodeBlock(val code: String) : MarkdownBlock
    data object Divider : MarkdownBlock
}

internal object ComposeMarkdownParser {
    private val headingRegex = Regex("""^(#{1,6})\s+(.*)$""")
    private val hrRegex = Regex("""^([-*_])\s*\1\s*\1[\s\-*_]*$""")
    private val bulletRegex = Regex("""^(\s*)[-*+]\s+(.*)$""")
    private val orderedRegex = Regex("""^(\s*)(\d+)\.\s+(.*)$""")
    private val quoteRegex = Regex("""^>\s?(.*)$""")
    private val fenceRegex = Regex("""^```.*$""")

    fun parseBlocks(markdown: String): List<MarkdownBlock> {
        val lines = markdown.replace("\r\n", "\n").replace("\r", "\n").lines()
        val blocks = ArrayList<MarkdownBlock>()
        val paragraphBuf = StringBuilder()
        var i = 0

        fun flushParagraph() {
            val text = paragraphBuf.toString().trim()
            if (text.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(text))
            }
            paragraphBuf.setLength(0)
        }

        while (i < lines.size) {
            val rawLine = lines[i]
            val trimmed = rawLine.trim()

            if (trimmed.isEmpty()) {
                flushParagraph()
                i++
                continue
            }

            if (fenceRegex.matches(trimmed)) {
                flushParagraph()
                i++
                val codeBuf = StringBuilder()
                while (i < lines.size && !fenceRegex.matches(lines[i].trim())) {
                    if (codeBuf.isNotEmpty()) codeBuf.append('\n')
                    codeBuf.append(lines[i])
                    i++
                }
                if (i < lines.size) i++
                blocks.add(MarkdownBlock.CodeBlock(codeBuf.toString()))
                continue
            }

            if (hrRegex.matches(trimmed)) {
                flushParagraph()
                blocks.add(MarkdownBlock.Divider)
                i++
                continue
            }

            headingRegex.matchEntire(trimmed)?.let { m ->
                flushParagraph()
                val level = m.groupValues[1].length
                val text = m.groupValues[2].trim().trimEnd('#').trim()
                blocks.add(MarkdownBlock.Heading(level, text))
                i++
                continue
            }

            if (quoteRegex.matches(trimmed)) {
                flushParagraph()
                val quoteLines = ArrayList<String>()
                while (i < lines.size) {
                    val qm = quoteRegex.matchEntire(lines[i].trim()) ?: break
                    quoteLines.add(qm.groupValues[1])
                    i++
                }
                blocks.add(MarkdownBlock.Quote(quoteLines.joinToString("\n").trim()))
                continue
            }

            bulletRegex.matchEntire(rawLine)?.let { m ->
                flushParagraph()
                val indent = (m.groupValues[1].length / 2).coerceAtMost(4)
                blocks.add(MarkdownBlock.BulletItem(indent, m.groupValues[2].trim()))
                i++
                continue
            }

            orderedRegex.matchEntire(rawLine)?.let { m ->
                flushParagraph()
                val indent = (m.groupValues[1].length / 2).coerceAtMost(4)
                blocks.add(MarkdownBlock.OrderedItem(indent, m.groupValues[2], m.groupValues[3].trim()))
                i++
                continue
            }

            if (paragraphBuf.isNotEmpty()) paragraphBuf.append(' ')
            paragraphBuf.append(trimmed)
            i++
        }

        flushParagraph()
        return blocks
    }
}

private val InlineTokenRegex = Regex(
    """`([^`]+)`|\[([^\]]+)]\((https?://[^)\s]+)\)|\*\*([^*]+)\*\*|__([^_]+)__|~~([^~]+)~~|\*([^*]+)\*|(https?://[^\s<>)\]]+)"""
)

internal fun buildMarkdownAnnotatedString(
    text: String,
    linkColor: Color,
    codeBgColor: Color
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    val linkStyles = TextLinkStyles(
        style = SpanStyle(
            color = linkColor,
            textDecoration = TextDecoration.Underline
        )
    )
    for (match in InlineTokenRegex.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val codeText = match.groups[1]?.value
        val linkLabel = match.groups[2]?.value
        val linkUrl = match.groups[3]?.value
        val boldStar = match.groups[4]?.value
        val boldUnder = match.groups[5]?.value
        val strike = match.groups[6]?.value
        val italic = match.groups[7]?.value
        val bareUrl = match.groups[8]?.value

        when {
            codeText != null -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = codeBgColor
                    )
                )
                append(" $codeText ")
                pop()
            }
            linkLabel != null && linkUrl != null -> {
                pushLink(LinkAnnotation.Url(url = linkUrl, styles = linkStyles))
                append(linkLabel)
                pop()
            }
            boldStar != null || boldUnder != null -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                append(boldStar ?: boldUnder.orEmpty())
                pop()
            }
            strike != null -> {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                append(strike)
                pop()
            }
            italic != null -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(italic)
                pop()
            }
            bareUrl != null -> {
                val cleaned = bareUrl.trimEnd('.', ',', ';', ':')
                val trailing = bareUrl.removePrefix(cleaned)
                pushLink(LinkAnnotation.Url(url = cleaned, styles = linkStyles))
                append(cleaned)
                pop()
                if (trailing.isNotEmpty()) append(trailing)
            }
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

@Composable
fun ComposeMarkdown(
    markdown: String,
    modifier: Modifier = Modifier,
    bodyFontSize: TextUnit = 14.sp,
    lineHeight: TextUnit = 20.sp,
    selectable: Boolean = false
) {
    val blocks = remember(markdown) { ComposeMarkdownParser.parseBlocks(markdown) }
    val content: @Composable () -> Unit = {
        MarkdownBlockList(
            blocks = blocks,
            bodyFontSize = bodyFontSize,
            lineHeight = lineHeight,
            modifier = modifier
        )
    }
    if (selectable) {
        SelectionContainer { content() }
    } else {
        content()
    }
}

@Composable
private fun MarkdownBlockList(
    blocks: List<MarkdownBlock>,
    bodyFontSize: TextUnit,
    lineHeight: TextUnit,
    modifier: Modifier = Modifier
) {
    val colors = LocalModaFoxColors.current
    val linkColor = colors.primary
    val codeBg = colors.surfaceVariant

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> (bodyFontSize.value + 6f).sp
                        2 -> (bodyFontSize.value + 3.5f).sp
                        3 -> (bodyFontSize.value + 1.5f).sp
                        else -> bodyFontSize
                    }
                    val topSpace = if (index == 0) 0.dp else if (block.level <= 2) 8.dp else 4.dp
                    Column(Modifier.fillMaxWidth().padding(top = topSpace)) {
                        Text(
                            text = buildMarkdownAnnotatedString(block.text, linkColor, codeBg),
                            color = colors.onSurface,
                            fontSize = size,
                            lineHeight = (size.value * 1.3f).sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (block.level <= 2) {
                            Spacer(Modifier.height(6.dp))
                            HorizontalDivider(color = colors.divider.copy(alpha = 0.6f))
                        }
                    }
                }

                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = buildMarkdownAnnotatedString(block.text, linkColor, codeBg),
                        color = colors.onSurface,
                        fontSize = bodyFontSize,
                        lineHeight = lineHeight
                    )
                }

                is MarkdownBlock.BulletItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indentLevel * 14).dp)
                    ) {
                        Text(
                            text = "•",
                            color = colors.primary,
                            fontSize = bodyFontSize,
                            lineHeight = lineHeight,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = buildMarkdownAnnotatedString(block.text, linkColor, codeBg),
                            color = colors.onSurface,
                            fontSize = bodyFontSize,
                            lineHeight = lineHeight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.OrderedItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indentLevel * 14).dp)
                    ) {
                        Text(
                            text = "${block.number}.",
                            color = colors.primary,
                            fontSize = bodyFontSize,
                            lineHeight = lineHeight,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = buildMarkdownAnnotatedString(block.text, linkColor, codeBg),
                            color = colors.onSurface,
                            fontSize = bodyFontSize,
                            lineHeight = lineHeight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.primary)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = buildMarkdownAnnotatedString(block.text, linkColor, codeBg),
                            color = colors.secondaryText,
                            fontSize = bodyFontSize,
                            lineHeight = lineHeight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.CodeBlock -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceVariant)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = block.code,
                            color = colors.onSurface,
                            fontSize = (bodyFontSize.value - 1f).coerceAtLeast(11f).sp,
                            lineHeight = (lineHeight.value - 1f).coerceAtLeast(15f).sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                MarkdownBlock.Divider -> {
                    HorizontalDivider(
                        color = colors.divider.copy(alpha = 0.7f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}
