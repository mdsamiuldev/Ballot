package com.example.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.domain.search.BengaliTextNormalizer
import com.example.ui.theme.HighlightAmberDark
import com.example.ui.theme.HighlightAmberLight

@Composable
fun HighlightedNameText(
    fullName: String,
    searchQuery: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = 2
) {
    val isDark = isSystemInDarkTheme()
    val highlightBg = if (isDark) HighlightAmberDark else HighlightAmberLight
    val highlightTextColor = if (isDark) Color(0xFFFEF3C7) else Color(0xFF451A03)

    val annotated = remember(fullName, searchQuery, isDark) {
        if (searchQuery.isBlank()) {
            buildAnnotatedString { append(fullName) }
        } else {
            val queryNormTokens = BengaliTextNormalizer.normalizeTokens(searchQuery)
            val queryPhoneticTokens = queryNormTokens.map { BengaliTextNormalizer.phoneticFold(it) }

            buildAnnotatedString {
                // Tokenize fullName preserving exact separators/spaces
                val wordRegex = Regex("\\S+")
                var lastEnd = 0
                for (match in wordRegex.findAll(fullName)) {
                    if (match.range.first > lastEnd) {
                        append(fullName.substring(lastEnd, match.range.first))
                    }
                    val word = match.value
                    val wordNorm = BengaliTextNormalizer.normalizeForSearch(word)
                    val wordPhonetic = BengaliTextNormalizer.phoneticFold(word)

                    val isMatch = queryNormTokens.any { qTok ->
                        qTok.isNotBlank() && (
                            wordNorm == qTok ||
                                wordNorm.contains(qTok) ||
                                qTok.contains(wordNorm) && wordNorm.length >= 2
                            )
                    } || queryPhoneticTokens.any { qPhon ->
                        qPhon.isNotBlank() && (
                            wordPhonetic == qPhon ||
                                (qPhon.length >= 2 && wordPhonetic.contains(qPhon))
                            )
                    }

                    if (isMatch) {
                        pushStyle(
                            SpanStyle(
                                background = highlightBg,
                                color = highlightTextColor,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        append(word)
                        pop()
                    } else {
                        append(word)
                    }
                    lastEnd = match.range.last + 1
                }
                if (lastEnd < fullName.length) {
                    append(fullName.substring(lastEnd))
                }
            }
        }
    }

    Text(
        text = annotated,
        style = style,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}
