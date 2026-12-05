package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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

data class ColorOption(val hex: String, val name: String, val inkHex: String = hex)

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
    ColorOption("#FEF08A", "Amarelo", "#CA8A04"),
    ColorOption("#BBF7D0", "Verde", "#16A34A"),
    ColorOption("#FBCFE8", "Rosa", "#DB2777"),
    ColorOption("#BFDBFE", "Azul", "#2563EB"),
    ColorOption("#FED7AA", "Laranja", "#EA580C"),
    ColorOption("#E9D5FF", "Roxo", "#9333EA")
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
    tableIndex: Int = 0,
    onChange: (TableData, String) -> Unit,
    onRemove: () -> Unit
) {
    val suffix = if (tableIndex == 0) "" else "_$tableIndex"
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = AnoteColors.BgCard,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .border(1.dp, AnoteColors.Divider, RoundedCornerShape(8.dp))
            .testTag("table_editor_card$suffix")
    ) {
        Column {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val colCount = table.headers.size.coerceAtLeast(1)
                val minColWidth = 120.dp
                val availableWidth = maxWidth
                val fitsAvailableWidth = minColWidth * colCount <= availableWidth
                val hScrollState = rememberScrollState()
                val tableContainerModifier = if (fitsAvailableWidth) {
                    Modifier.width(maxWidth)
                } else {
                    Modifier
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (fitsAvailableWidth) Modifier
                                else Modifier.horizontalScroll(hScrollState)
                            )
                    ) {
                        Column(modifier = tableContainerModifier) {
                            // Header row
                            Row(
                                modifier = Modifier
                                    .then(if (fitsAvailableWidth) Modifier.fillMaxWidth() else Modifier)
                                    .background(if (AnoteColors.isDark) AnoteColors.BgAccessory else AnoteColors.BgGrouped)
                            ) {
                                table.headers.forEachIndexed { colIndex, header ->
                                    val cellWidthModifier = if (fitsAvailableWidth) {
                                        Modifier.weight(1f)
                                    } else {
                                        Modifier.width(minColWidth)
                                    }
                                    Box(
                                        modifier = cellWidthModifier
                                            .testTag("table_header_cell${suffix}_$colIndex")
                                            .border(0.8.dp, AnoteColors.Divider)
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
                                                onChange(table.copy(headers = nextHeaders), "table_typing")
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
                                Row(
                                    modifier = if (fitsAvailableWidth) Modifier.fillMaxWidth() else Modifier
                                ) {
                                    for (colIndex in 0 until colCount) {
                                        val cell = row.getOrElse(colIndex) { "" }
                                        val cellWidthModifier = if (fitsAvailableWidth) {
                                            Modifier.weight(1f)
                                        } else {
                                            Modifier.width(minColWidth)
                                        }
                                        Box(
                                            modifier = cellWidthModifier
                                                .testTag("table_cell${suffix}_${rowIndex}_${colIndex}")
                                                .background(AnoteColors.BgCard)
                                                .border(0.8.dp, AnoteColors.Divider)
                                                .padding(8.dp)
                                        ) {
                                            BasicTextField(
                                                value = cell,
                                                onValueChange = { next ->
                                                    val normalizedRow = List(colCount) { idx -> row.getOrElse(idx) { "" } }
                                                    val nextRows = table.rows.mapIndexed { rIdx, r ->
                                                        if (rIdx == rowIndex) normalizedRow.mapIndexed { cIdx, c -> if (cIdx == colIndex) next else c }
                                                        else r
                                                    }
                                                    onChange(table.copy(rows = nextRows), "table_typing")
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

                    if (!fitsAvailableWidth) {
                        val isScrolling = hScrollState.isScrollInProgress
                        val thumbColor by animateColorAsState(
                            targetValue = if (isScrolling) {
                                AnoteColors.AmberDark.copy(alpha = 0.85f)
                            } else {
                                AnoteColors.TextSecondary.copy(alpha = 0.55f)
                            },
                            animationSpec = tween(durationMillis = 150),
                            label = "tableHorizontalThumbColor"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(AnoteColors.BgCard)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("table_horizontal_scrollbar$suffix")
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                            ) {
                                val trackW = size.width
                                val trackH = size.height
                                if (trackW <= 0f || trackH <= 0f) return@Canvas
                                val radius = CornerRadius(trackH / 2f, trackH / 2f)
                                drawRoundRect(
                                    color = AnoteColors.Divider.copy(alpha = 0.5f),
                                    topLeft = Offset.Zero,
                                    size = Size(trackW, trackH),
                                    cornerRadius = radius
                                )
                                val maxScroll = hScrollState.maxValue
                                val minThumbPx = 32.dp.toPx()
                                val thumbW = if (maxScroll in 1 until Int.MAX_VALUE) {
                                    val totalW = trackW + maxScroll
                                    ((trackW / totalW) * trackW).coerceIn(minThumbPx, trackW * 0.85f)
                                } else {
                                    val ratio = (availableWidth.value / (minColWidth.value * colCount)).coerceIn(0.2f, 0.85f)
                                    (trackW * ratio).coerceIn(minThumbPx, trackW * 0.85f)
                                }
                                val fraction = if (maxScroll in 1 until Int.MAX_VALUE) {
                                    (hScrollState.value.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                val thumbX = fraction * (trackW - thumbW)
                                drawRoundRect(
                                    color = thumbColor,
                                    topLeft = Offset(thumbX, 0f),
                                    size = Size(thumbW, trackH),
                                    cornerRadius = radius
                                )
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
                                onChange(table.copy(rows = table.rows + listOf(newRow)), "discrete")
                            }
                            .testTag("table_add_row$suffix")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = AnoteColors.TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Linha", fontSize = 13.sp, color = AnoteColors.TextSecondary)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable {
                                val nextHeaders = table.headers + ""
                                val nextRows = table.rows.map { it + "" }
                                onChange(table.copy(headers = nextHeaders, rows = nextRows), "discrete")
                            }
                            .testTag("table_add_col$suffix")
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
                        .testTag("table_remove$suffix")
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
    pageColor: String?,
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
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Papéis da nota",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = AnoteColors.TextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("page_paper_sheet_title")
            )

            Text(
                text = "Página",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = AnoteColors.TextSecondary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.White)
                        .border(
                            width = if (pageColor == null) 2.dp else 1.dp,
                            color = if (pageColor == null) AnoteColors.AmberDark else Color.Black.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(9.dp)
                        )
                        .clickable { onPickPage(null) }
                        .padding(horizontal = 14.dp)
                        .testTag("page_color_default_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Padrão", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.Black)
                }

                PAGE_COLOR_OPTIONS.forEachIndexed { idx, c ->
                    val parsed = RichTextSpans.parseHexColor(c.hex) ?: Color.Yellow
                    val active = pageColor == c.hex
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .shadow(2.dp, CircleShape)
                            .clip(CircleShape)
                            .background(parsed)
                            .border(2.dp, if (active) Color.Black else Color.White, CircleShape)
                            .clickable { onPickPage(c.hex) }
                            .testTag("page_color_option_$idx")
                    )
                }
            }
        }
    }
}
