package com.rdxlabs.stonks.android.home.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle

/**
 * Minimal chat-markdown renderer: **bold**, *italic*, _italic_,
 * __underline__, ~~strikethrough~~, `inline code`, ``` code blocks ```,
 * [links](url) and bare URLs. Links open in the browser when tapped.
 */
@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBackground = MaterialTheme.colorScheme.surfaceContainerHighest
    androidx.compose.material3.Text(
        text = parseMarkdown(text, linkColor, codeBackground),
        modifier = modifier,
        style = style,
        color = color,
    )
}

internal fun parseMarkdown(
    text: String,
    linkColor: Color,
    codeBackground: Color,
): AnnotatedString = buildAnnotatedString {
    appendMarkdown(text, SpanStyle(), linkColor, codeBackground)
}

private fun AnnotatedString.Builder.appendMarkdown(
    text: String,
    base: SpanStyle,
    linkColor: Color,
    codeBackground: Color,
) {
    val parts = text.split("```")
    parts.forEachIndexed { index, part ->
        if (index % 2 == 1) {
            withStyle(
                SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground),
            ) { append(part.trim('\n')) }
        } else {
            appendInline(part, base, linkColor, codeBackground)
        }
    }
}

private class InlineRule(
    val regex: Regex,
    val span: SpanStyle? = null,
    val isLink: Boolean = false,
)

private val INLINE_RULES = listOf(
    InlineRule(Regex("\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)"), isLink = true),
    InlineRule(Regex("\\*\\*([^*]+)\\*\\*"), SpanStyle(fontWeight = FontWeight.Bold)),
    InlineRule(Regex("__([^_]+)__"), SpanStyle(textDecoration = TextDecoration.Underline)),
    InlineRule(Regex("~~([^~]+)~~"), SpanStyle(textDecoration = TextDecoration.LineThrough)),
    InlineRule(Regex("`([^`]+)`"), SpanStyle(fontFamily = FontFamily.Monospace)),
    InlineRule(Regex("\\*([^*]+)\\*"), SpanStyle(fontStyle = FontStyle.Italic)),
    InlineRule(Regex("_([^_]+)_"), SpanStyle(fontStyle = FontStyle.Italic)),
    InlineRule(Regex("https?://[^\\s<>()\\]]+"), isLink = true),
)

private fun AnnotatedString.Builder.appendInline(
    text: String,
    base: SpanStyle,
    linkColor: Color,
    codeBackground: Color,
) {
    var index = 0
    while (index < text.length) {
        var earliest: MatchResult? = null
        var earliestRule: InlineRule? = null
        for (rule in INLINE_RULES) {
            val match = rule.regex.find(text, index) ?: continue
            if (earliest == null || match.range.first < earliest.range.first) {
                earliest = match
                earliestRule = rule
            }
        }
        val match = earliest ?: break
        val rule = earliestRule ?: break
        if (match.range.first > index) {
            withStyle(base) { append(text.substring(index, match.range.first)) }
        }
        if (rule.isLink) {
            val isMarkdownLink = match.groups.size > 2 && match.groups[1] != null
            val label: String
            val rawUrl: String
            if (isMarkdownLink) {
                label = match.groupValues[1]
                rawUrl = match.groupValues[2]
            } else {
                rawUrl = match.value.trimEnd('.', ',', '!', '?', ';', ':')
                label = rawUrl
            }
            withLink(LinkAnnotation.Url(rawUrl)) {
                withStyle(
                    SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                ) { append(label) }
            }
            if (!isMarkdownLink && match.value.length > rawUrl.length) {
                withStyle(base) { append(match.value.substring(rawUrl.length)) }
            }
            index = match.range.last + 1
        } else {
            val inner = match.groupValues[1]
            val merged = base.merge(rule.span ?: SpanStyle())
            val style = if (rule.span?.fontFamily == FontFamily.Monospace) {
                merged.copy(background = codeBackground)
            } else {
                merged
            }
            appendInline(inner, style, linkColor, codeBackground)
            index = match.range.last + 1
        }
    }
    if (index < text.length) {
        withStyle(base) { append(text.substring(index)) }
    }
}
