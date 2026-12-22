package me.weishu.kernelsu.ui.component.markdown

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.gallatinapps.syntaxmp.spans.SyntaxTokenSpan
import com.gallatinapps.syntaxmp.tokenizer.SyntaxTokenizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode

private val codeTokenizer by lazy { SyntaxTokenizer() }

internal class DocumentCodeSyntax {
    private val cache = mutableMapOf<Element, Map<TextNode, List<SyntaxTokenSpan>>>()

    @Composable
    fun rememberHighlights(pre: Element): Map<TextNode, List<SyntaxTokenSpan>> {
        val sources = remember(pre) {
            pre.children().mapNotNull { code ->
                if (code.normalName() != "code" || !code.hasAttr("class")) return@mapNotNull null
                // Existing markup may already carry colors, links, or anchors.
                val source = code.childNodes().singleOrNull() as? TextNode ?: return@mapNotNull null
                val language = code.classNames().firstOrNull { it.startsWith("language-") }
                    ?.removePrefix("language-") ?: return@mapNotNull null
                source to language
            }
        }
        if (sources.isEmpty()) return emptyMap()

        var highlights by remember(this, pre) { mutableStateOf(cache[pre]) }
        if (highlights == null) {
            LaunchedEffect(this, pre) {
                val result = withContext(Dispatchers.Default) {
                    buildMap {
                        for ((source, language) in sources) {
                            ensureActive()
                            val tokens = codeTokenizer.tokenize(source.wholeText, language)
                            if (tokens.isNotEmpty()) put(source, tokens)
                        }
                    }
                }
                cache[pre] = result
                highlights = result
            }
        }
        return highlights.orEmpty()
    }
}

internal fun String.documentSyntaxClass(): String? = when (this) {
    "markup.diff.addition" -> "pl-mi1"
    "markup.diff.deletion" -> "pl-md"
    "markup.diff.header" -> "pl-c1"
    "markup.diff.hunk" -> "pl-mdr"
    "markup.diff.no-newline" -> "pl-c"
    "string.url" -> "pl-corl"
    else -> when (substringBefore('.')) {
        "keyword" -> "pl-k"
        "string" -> "pl-s"
        "number", "constant", "escape", "property" -> "pl-c1"
        "comment" -> "pl-c"
        "function", "type", "annotation", "attribute" -> "pl-en"
        "variable" -> "pl-v"
        "tag" -> "pl-ent"
        else -> null
    }
}

internal fun SpanStyle.withDocumentSyntax(cssClass: String, colors: ColorScheme): SpanStyle = when (cssClass) {
    "pl-c", "pl-ba", "pl-sg" -> copy(color = colors.onSurfaceVariant)
    "pl-k", "pl-c1", "pl-mo" -> copy(color = colors.primary)
    "pl-s", "pl-pds", "pl-sr", "pl-sre", "pl-sra", "pl-ent" -> copy(color = colors.tertiary)
    "pl-e", "pl-en", "pl-v", "pl-smw", "pl-ml", "pl-cce" -> copy(color = colors.secondary)
    "pl-bu" -> copy(color = colors.error)
    "pl-ii", "pl-c2" -> copy(color = colors.onError, background = colors.error)
    "pl-mh", "pl-ms", "pl-mdr" -> copy(color = colors.primary, fontWeight = FontWeight.Bold)
    "pl-mi" -> copy(fontStyle = FontStyle.Italic)
    "pl-mb" -> copy(fontWeight = FontWeight.Bold)
    "pl-md" -> copy(color = colors.onErrorContainer, background = colors.errorContainer)
    "pl-mi1" -> copy(color = colors.onTertiaryContainer, background = colors.tertiaryContainer)
    "pl-mc", "pl-mi2" -> copy(color = colors.onSecondaryContainer, background = colors.secondaryContainer)
    "pl-corl" -> copy(color = colors.tertiary, textDecoration = TextDecoration.Underline)
    else -> this
}
