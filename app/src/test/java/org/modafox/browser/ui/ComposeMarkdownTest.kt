package org.modafox.browser.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposeMarkdownTest {

    @Test
    fun parseBlocks_handlesHeadingsListsQuotesCodeAndDividers() {
        val md = """
            # Release v1.9.0

            Summary line one
            and line two.

            ## Highlights
            - **Passwords:** Encrypted vault
              - Nested bullet
            1. First step
            2. Second step

            > Important note

            ```kotlin
            val ok = true
            ```

            ---
        """.trimIndent()

        val blocks = ComposeMarkdownParser.parseBlocks(md)
        assertEquals(
            listOf(
                MarkdownBlock.Heading(1, "Release v1.9.0"),
                MarkdownBlock.Paragraph("Summary line one and line two."),
                MarkdownBlock.Heading(2, "Highlights"),
                MarkdownBlock.BulletItem(0, "**Passwords:** Encrypted vault"),
                MarkdownBlock.BulletItem(1, "Nested bullet"),
                MarkdownBlock.OrderedItem(0, "1", "First step"),
                MarkdownBlock.OrderedItem(0, "2", "Second step"),
                MarkdownBlock.Quote("Important note"),
                MarkdownBlock.CodeBlock("val ok = true"),
                MarkdownBlock.Divider
            ),
            blocks
        )
    }

    @Test
    fun buildMarkdownAnnotatedString_stripsSyntaxAndPreservesLinkAnnotations() {
        val result = buildMarkdownAnnotatedString(
            text = "See **bold**, *italic*, `code`, [ModaFox](https://modafox.org) and https://example.com.",
            linkColor = Color.Blue,
            codeBgColor = Color.LightGray
        )
        assertEquals("See bold, italic,  code , ModaFox and https://example.com.", result.text)
        val links = result.getLinkAnnotations(0, result.length)
        assertEquals(2, links.size)
        assertTrue(links.any { it.item.toString().contains("https://modafox.org") })
        assertTrue(links.any { it.item.toString().contains("https://example.com") })
    }
}
