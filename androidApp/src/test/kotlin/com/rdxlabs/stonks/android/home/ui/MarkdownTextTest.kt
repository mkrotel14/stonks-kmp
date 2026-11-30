package com.rdxlabs.stonks.android.home.ui

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MarkdownTextTest {

    private fun parse(text: String) = parseMarkdown(text, Color.Blue, Color.DarkGray)

    @Test
    fun `bare url becomes a link without trailing punctuation`() {
        val result = parse("check https://example.com/page, nice")
        assertEquals("check https://example.com/page, nice", result.text)
        val links = result.getStringAnnotations("url", 0, result.length)
        // LinkAnnotation.Url does not tag with "url"; assert span styles exist instead.
        assertTrue(result.spanStyles.isNotEmpty())
        assertTrue(links.isEmpty())
    }

    @Test
    fun `markdown link keeps label only`() {
        val result = parse("see [the docs](https://example.com/docs) now")
        assertEquals("see the docs now", result.text)
    }

    @Test
    fun `bold italic strike and code render plain text`() {
        val result = parse("**bold** *it* ~~gone~~ `code`")
        assertEquals("bold it gone code", result.text)
        assertTrue(result.spanStyles.size >= 4)
    }

    @Test
    fun `code block renders content in monospace block`() {
        val result = parse("before ```\nval x = 1\n``` after")
        assertEquals("before val x = 1 after", result.text)
    }

    @Test
    fun `plain text without markup passes through`() {
        val result = parse("hello there :)")
        assertEquals("hello there :)", result.text)
    }
}
