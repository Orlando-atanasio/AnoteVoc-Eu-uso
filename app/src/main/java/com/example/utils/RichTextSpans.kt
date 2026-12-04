package com.example.utils

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.example.data.model.BodySpan

object RichTextSpans {
    fun mergeSpans(list: List<BodySpan>): List<BodySpan> {
        val out = mutableListOf<BodySpan>()
        for (s in list) {
            if (s.text.isEmpty()) continue
            val last = out.lastOrNull()
            if (last != null && last.color == s.color && last.bg == s.bg) {
                out[out.lastIndex] = last.copy(text = last.text + s.text)
            } else {
                out.add(s)
            }
        }
        return out
    }

    /**
     * Reconcile user text edits with existing BodySpans by keeping common prefix and suffix
     * styling intact when typing or deleting inside the editor.
     */
    fun reconcileEditedText(
        oldText: String,
        oldSpans: List<BodySpan>?,
        newText: String
    ): List<BodySpan>? {
        if (newText.isEmpty()) return null
        val src = if (!oldSpans.isNullOrEmpty()) oldSpans else if (oldText.isNotEmpty()) listOf(BodySpan(oldText)) else emptyList()
        if (src.isEmpty()) return null

        // Check if any span actually has styling
        val hasStyles = src.any { it.color != null || it.bg != null }
        if (!hasStyles) return null

        val joinedOld = src.joinToString("") { it.text }
        if (joinedOld != oldText) {
            return null
        }

        var prefixLen = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefixLen < minLen && oldText[prefixLen] == newText[prefixLen]) {
            prefixLen++
        }

        var suffixLen = 0
        while (
            suffixLen < (minLen - prefixLen) &&
            oldText[oldText.length - 1 - suffixLen] == newText[newText.length - 1 - suffixLen]
        ) {
            suffixLen++
        }

        val out = mutableListOf<BodySpan>()
        // 1. Copy prefix spans [0, prefixLen)
        if (prefixLen > 0) {
            out.addAll(sliceSpans(src, 0, prefixLen))
        }
        // 2. Inserted middle text inherits style from caret neighbor (if prefixLen > 0)
        val insertedEnd = newText.length - suffixLen
        if (insertedEnd > prefixLen) {
            val inserted = newText.substring(prefixLen, insertedEnd)
            val inherited = if (prefixLen > 0) spanAt(src, prefixLen - 1) else null
            out.add(BodySpan(text = inserted, color = inherited?.color, bg = inherited?.bg))
        }
        // 3. Copy suffix spans [oldText.length - suffixLen, oldText.length)
        if (suffixLen > 0) {
            out.addAll(sliceSpans(src, oldText.length - suffixLen, oldText.length))
        }

        val merged = mergeSpans(out)
        val stillStyled = merged.any { it.color != null || it.bg != null }
        return if (stillStyled) merged else null
    }

    private fun spanAt(spans: List<BodySpan>, index: Int): BodySpan? {
        var pos = 0
        for (sp in spans) {
            val end = pos + sp.text.length
            if (index in pos until end) return sp
            pos = end
        }
        return null
    }

    private fun sliceSpans(spans: List<BodySpan>, start: Int, end: Int): List<BodySpan> {
        if (end <= start) return emptyList()
        val out = mutableListOf<BodySpan>()
        var pos = 0
        for (sp in spans) {
            val a = pos
            val b = pos + sp.text.length
            pos = b
            val overlapStart = maxOf(a, start)
            val overlapEnd = minOf(b, end)
            if (overlapEnd > overlapStart) {
                out.add(
                    BodySpan(
                        text = sp.text.substring(overlapStart - a, overlapEnd - a),
                        color = sp.color,
                        bg = sp.bg
                    )
                )
            }
        }
        return out
    }

    fun styleRange(
        spans: List<BodySpan>?,
        plain: String,
        start: Int,
        end: Int,
        kind: String, // "color" | "bg"
        value: String?
    ): List<BodySpan>? {
        val safeStart = start.coerceIn(0, plain.length)
        val safeEnd = end.coerceIn(safeStart, plain.length)
        if (safeEnd <= safeStart) return spans
        val src = if (!spans.isNullOrEmpty()) spans else if (plain.isNotEmpty()) listOf(BodySpan(plain)) else emptyList()
        if (src.isEmpty()) return null

        val out = mutableListOf<BodySpan>()
        var pos = 0
        for (sp in src) {
            val a = pos
            val b = pos + sp.text.length
            pos = b
            val cuts = sortedSetOf(a, b)
            if (safeStart in (a + 1) until b) cuts.add(safeStart)
            if (safeEnd in (a + 1) until b) cuts.add(safeEnd)
            val cutList = cuts.toList()
            for (i in 0 until cutList.size - 1) {
                val cs = cutList[i]
                val ce = cutList[i + 1]
                if (ce <= cs) continue
                var color = sp.color
                var bg = sp.bg
                if (cs >= safeStart && ce <= safeEnd) {
                    if (kind == "color") color = value else bg = value
                }
                out.add(
                    BodySpan(
                        text = sp.text.substring(cs - a, ce - a),
                        color = color,
                        bg = bg
                    )
                )
            }
        }
        val merged = mergeSpans(out)
        return merged.takeIf { it.isNotEmpty() }
    }

    fun toAnnotatedString(
        body: String,
        spans: List<BodySpan>?,
        isBold: Boolean,
        isItalic: Boolean,
        isUnderline: Boolean,
        isStrikethrough: Boolean,
        defaultTextColor: Color = Color.Black
    ): AnnotatedString {
        val decorations = buildList {
            if (isUnderline) add(TextDecoration.Underline)
            if (isStrikethrough) add(TextDecoration.LineThrough)
        }
        val baseDecoration = when {
            decorations.isEmpty() -> null
            decorations.size == 1 -> decorations.first()
            else -> TextDecoration.combine(decorations)
        }
        val baseStyle = SpanStyle(
            color = defaultTextColor,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = baseDecoration
        )

        val joinedSpans = spans?.joinToString("") { it.text }
        val effectiveSpans = if (!spans.isNullOrEmpty() && joinedSpans == body) {
            spans
        } else {
            listOf(BodySpan(body))
        }

        return buildAnnotatedString {
            for (sp in effectiveSpans) {
                val fgColor = parseHexColor(sp.color) ?: defaultTextColor
                val bgColor = parseHexColor(sp.bg) ?: Color.Unspecified
                pushStyle(
                    baseStyle.copy(
                        color = fgColor,
                        background = bgColor
                    )
                )
                append(sp.text)
                pop()
            }
        }
    }

    fun parseHexColor(hex: String?): Color? {
        if (hex.isNullOrBlank()) return null
        return runCatching {
            val clean = hex.removePrefix("#")
            val argb = when (clean.length) {
                6 -> (0xFF000000L or clean.toLong(16)).toInt()
                8 -> clean.toLong(16).toInt()
                else -> return null
            }
            Color(argb)
        }.getOrNull()
    }

    fun mixWithWhite(hex: String, amount: Float): Color? =
        mixWithColor(hex, Color.White, amount)

    fun mixWithColor(hex: String, target: Color, amount: Float): Color? {
        val base = parseHexColor(hex) ?: return null
        val r = base.red + (target.red - base.red) * amount
        val g = base.green + (target.green - base.green) * amount
        val b = base.blue + (target.blue - base.blue) * amount
        return Color(r, g, b, 1f)
    }

    fun mixForTheme(
        hex: String,
        isDark: Boolean,
        lightWhiteAmount: Float = 0.72f,
        darkBaseAmount: Float = 0.76f
    ): Color? {
        return if (isDark) {
            mixWithColor(hex, Color(0xFF1C1C1E), darkBaseAmount)
        } else {
            mixWithWhite(hex, lightWhiteAmount)
        }
    }
}
