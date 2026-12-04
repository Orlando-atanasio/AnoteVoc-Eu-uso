package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TableData
import com.example.data.model.TextHierarchy
import com.example.ui.theme.AnoteColors
import com.example.utils.RichTextSpans

data class ColorOption(val hex: String, val name: String)

val TEXT_COLOR_OPTIONS = listOf(
    ColorOption("#000000", "Preto"),
    ColorOption("#8E8E93", "Cinza"),
    ColorOption("#2563EB", "Azul"),
    ColorOption("#DC2626", "Vermelho"),
    ColorOption("#16A34A", "Verde"),
    ColorOption("#D97706", "Laranja"),
    ColorOption("#7C3AED", "Roxo"),
    ColorOption("#EAB308", "Amarelo")
)

val HIGHLIGHT_COLOR_OPTIONS = listOf(
    ColorOption("#FEF08A", "Amarelo"),
    ColorOption("#BBF7D0", "Verde"),
    ColorOption("#FBCFE8", "Rosa"),
    ColorOption("#BFDBFE", "Azul"),
    ColorOption("#FED7AA", "Laranja"),
    ColorOption("#E9D5FF", "Roxo")
)

val PAGE_COLOR_OPTIONS = listOf(
    ColorOption("#FACC15", "Amarelo"),
    ColorOption("#4ADE80", "Verde"),
    ColorOption("#F9A8D4", "Rosa"),
    ColorOption("#60A5FA", "Azul"),
    ColorOption("#FB923C", "Laranja"),
    ColorOption("#C084FC", "Roxo")
)

@Composable
fun TableEditorCard(
    table: TableData,
    onChange: (TableData) -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = AnoteColors.BgCard,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .border(1.dp, AnoteColors.Divider, RoundedCornerShape(8.dp))
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Column {
                    // Header row
                    Row(
                        modifier = Modifier
                            .background(AnoteColors.BgGrouped.copy(alpha = 0.65f))
                    ) {
                        table.headers.forEachIndexed { colIndex, header ->
                            Box(
                                modifier = Modifier
                                    .width(120.dp)
                                    .border(0.5.dp, AnoteColors.Divider)
                                    .padding(8.dp)
                            ) {
                                if (header.isEmpty()) {
                                    Text(
                                        text = "Coluna ${colIndex + 1}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AnoteColors.TextTertiary
                                    )
                                }
                                BasicTextField(
                                    value = header,
                                    onValueChange = { next ->
                                        val nextHeaders = table.headers.toMutableList().apply { set(colIndex, next) }
                                        onChange(table.copy(headers = nextHeaders))
                                    },
                                    textStyle = TextStyle(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AnoteColors.TextPrimary
                                    ),
                                    cursorBrush = SolidColor(AnoteColors.AmberDark),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Body rows
                    table.rows.forEachIndexed { rowIndex, row ->
                        Row {
                            row.forEachIndexed { colIndex, cell ->
                                Box(
                                    modifier = Modifier
                                        .width(120.dp)
                                        .border(0.5.dp, AnoteColors.Divider)
                                        .padding(8.dp)
                                ) {
                                    BasicTextField(
                                        value = cell,
                                        onValueChange = { next ->
                                            val nextRows = table.rows.mapIndexed { rIdx, r ->
                                                if (rIdx == rowIndex) r.mapIndexed { cIdx, c -> if (cIdx == colIndex) next else c }
                                                else r
                                            }
                                            onChange(table.copy(rows = nextRows))
                                        },
                                        textStyle = TextStyle(fontSize = 15.sp, color = AnoteColors.TextPrimary),
                                        cursorBrush = SolidColor(AnoteColors.AmberDark),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Table controls
            HorizontalDivider(color = AnoteColors.Divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AnoteColors.BgToolbar)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable {
                                val newRow = List(table.headers.size) { "" }
                                onChange(table.copy(rows = table.rows + listOf(newRow)))
                            }
                            .testTag("table_add_row")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = AnoteColors.TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Linha", fontSize = 13.sp, color = AnoteColors.TextSecondary)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable {
                                val nextHeaders = table.headers + "Coluna ${table.headers.size + 1}"
                                val nextRows = table.rows.map { it + "" }
                                onChange(TableData(nextHeaders, nextRows))
                            }
                            .testTag("table_add_col")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = AnoteColors.TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Coluna", fontSize = 13.sp, color = AnoteColors.TextSecondary)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable(onClick = onRemove)
                        .testTag("table_remove")
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = AnoteColors.RedDelete, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Excluir tabela", fontSize = 13.sp, color = AnoteColors.RedDelete)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextFormatSheet(
    currentHierarchy: TextHierarchy,
    isBold: Boolean,
    isItalic: Boolean,
    isUnderline: Boolean,
    isStrikethrough: Boolean,
    onSelectHierarchy: (TextHierarchy) -> Unit,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onToggleStrikethrough: () -> Unit,
    onInsertBulletList: () -> Unit,
    onInsertDashList: () -> Unit,
    onInsertNumberedList: () -> Unit,
    onOutdent: () -> Unit,
    onIndent: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AnoteColors.BgCard,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Formatar",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = AnoteColors.TextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            // Row 1: Hierarchy
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AnoteColors.Divider.copy(alpha = 0.7f))
                    .padding(4.dp)
            ) {
                TextHierarchy.entries.forEach { item ->
                    val active = currentHierarchy == item
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) AnoteColors.AmberDark else Color.Transparent)
                            .clickable { onSelectHierarchy(item) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.label,
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) Color.White else AnoteColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            // Row 2: B I U S
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AnoteColors.Divider.copy(alpha = 0.7f))
                    .padding(4.dp)
            ) {
                StyleToggleBox(
                    label = "B",
                    active = isBold,
                    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp),
                    onClick = onToggleBold,
                    modifier = Modifier.weight(1f)
                )
                StyleToggleBox(
                    label = "I",
                    active = isItalic,
                    style = TextStyle(fontStyle = FontStyle.Italic, fontFamily = FontFamily.Serif, fontSize = 17.sp),
                    onClick = onToggleItalic,
                    modifier = Modifier.weight(1f)
                )
                StyleToggleBox(
                    label = "U",
                    active = isUnderline,
                    style = TextStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium, fontSize = 17.sp),
                    onClick = onToggleUnderline,
                    modifier = Modifier.weight(1f)
                )
                StyleToggleBox(
                    label = "S",
                    active = isStrikethrough,
                    style = TextStyle(textDecoration = TextDecoration.LineThrough, fontWeight = FontWeight.Medium, fontSize = 17.sp),
                    onClick = onToggleStrikethrough,
                    modifier = Modifier.weight(1f)
                )
            }

            // Row 3: Lists & Indents
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AnoteColors.Divider.copy(alpha = 0.7f))
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f).height(44.dp).clickable(onClick = onInsertBulletList),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "Lista com marcadores", tint = AnoteColors.TextPrimary)
                }
                Box(
                    modifier = Modifier.weight(1f).height(44.dp).clickable(onClick = onInsertDashList),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Lista com travessão", tint = AnoteColors.TextPrimary)
                }
                Box(
                    modifier = Modifier.weight(1f).height(44.dp).clickable(onClick = onInsertNumberedList),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.FormatListNumbered, contentDescription = "Lista numerada", tint = AnoteColors.TextPrimary)
                }
                Box(
                    modifier = Modifier.weight(1f).height(44.dp).clickable(onClick = onOutdent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.FormatIndentDecrease, contentDescription = "Diminuir recuo", tint = AnoteColors.TextPrimary)
                }
                Box(
                    modifier = Modifier.weight(1f).height(44.dp).clickable(onClick = onIndent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.FormatIndentIncrease, contentDescription = "Aumentar recuo", tint = AnoteColors.TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun StyleToggleBox(
    label: String,
    active: Boolean,
    style: TextStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) AnoteColors.AmberDark else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = style.copy(color = if (active) Color.White else AnoteColors.TextPrimary)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TextColorSheet(
    scope: String, // "selection" | "all"
    hint: String,
    pageColor: String?,
    onScopeChange: (String) -> Unit,
    onPick: (kind: String, hex: String) -> Unit,
    onClear: () -> Unit,
    onPickPage: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AnoteColors.BgGrouped,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Cor do texto",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = AnoteColors.TextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("text_color_sheet_title")
            )

            // Scope toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AnoteColors.Divider.copy(alpha = 0.7f))
                    .padding(3.dp)
            ) {
                listOf("selection" to "Trecho", "all" to "Texto todo").forEach { (key, label) ->
                    val active = scope == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) AnoteColors.BgCard else Color.Transparent)
                            .clickable { onScopeChange(key) }
                            .padding(vertical = 6.dp)
                            .testTag("text_color_scope_${key}_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) AnoteColors.TextPrimary else AnoteColors.TextSecondary
                        )
                    }
                }
            }

            // Letra
            Text("Letra", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AnoteColors.TextSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TEXT_COLOR_OPTIONS.forEach { c ->
                    val parsed = RichTextSpans.parseHexColor(c.hex) ?: Color.Black
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .shadow(2.dp, CircleShape)
                            .clip(CircleShape)
                            .background(parsed)
                            .border(2.dp, Color.White, CircleShape)
                            .clickable { onPick("color", c.hex) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "A",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (c.hex == "#000000") Color.White else Color.Black
                        )
                    }
                }
            }

            // Página
            Text("Página", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AnoteColors.TextSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.White)
                        .border(
                            width = if (pageColor == null) 2.dp else 1.dp,
                            color = if (pageColor == null) AnoteColors.AmberDark else Color.Black.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(9.dp)
                        )
                        .clickable { onPickPage(null) }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Ab", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                }

                PAGE_COLOR_OPTIONS.forEach { c ->
                    val parsed = RichTextSpans.parseHexColor(c.hex) ?: Color.Yellow
                    val active = pageColor == c.hex
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .shadow(2.dp, CircleShape)
                            .clip(CircleShape)
                            .background(parsed)
                            .border(2.dp, if (active) Color.Black else Color.White, CircleShape)
                            .clickable { onPickPage(c.hex) }
                    )
                }
            }

            if (hint.isNotEmpty()) {
                Text(
                    text = hint,
                    fontSize = 12.sp,
                    color = AnoteColors.AmberDark,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AnoteColors.BgCard)
                    .border(1.dp, AnoteColors.Divider, RoundedCornerShape(10.dp))
                    .clickable(onClick = onClear),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (scope == "all") "Limpar cores do texto todo" else "Limpar cores da seleção",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = AnoteColors.RedDelete
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HighlighterColorSheet(
    scope: String, // "selection" | "all"
    hint: String,
    onScopeChange: (String) -> Unit,
    onPickHighlight: (hex: String) -> Unit,
    onClearHighlight: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AnoteColors.BgGrouped,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Marca-texto",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = AnoteColors.TextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("highlighter_sheet_title")
            )

            // Scope toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AnoteColors.Divider.copy(alpha = 0.7f))
                    .padding(3.dp)
            ) {
                listOf("selection" to "Trecho", "all" to "Texto todo").forEach { (key, label) ->
                    val active = scope == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) AnoteColors.BgCard else Color.Transparent)
                            .clickable { onScopeChange(key) }
                            .padding(vertical = 6.dp)
                            .testTag("highlighter_scope_${key}_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) AnoteColors.TextPrimary else AnoteColors.TextSecondary
                        )
                    }
                }
            }

            Text(
                text = "Escolha a cor",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = AnoteColors.TextSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HIGHLIGHT_COLOR_OPTIONS.forEachIndexed { idx, c ->
                    val parsed = RichTextSpans.parseHexColor(c.hex) ?: Color.Yellow
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(parsed)
                            .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(9.dp))
                            .clickable { onPickHighlight(c.hex) }
                            .padding(horizontal = 14.dp)
                            .testTag("highlighter_color_option_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Ab", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                }
            }

            if (hint.isNotEmpty()) {
                Text(
                    text = hint,
                    fontSize = 12.sp,
                    color = AnoteColors.AmberDark,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AnoteColors.BgCard)
                    .border(1.dp, AnoteColors.Divider, RoundedCornerShape(10.dp))
                    .clickable(onClick = onClearHighlight)
                    .testTag("highlighter_clear_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (scope == "all") "Limpar marca-texto do texto todo" else "Limpar marca-texto da seleção",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = AnoteColors.RedDelete
                )
            }
        }
    }
}
