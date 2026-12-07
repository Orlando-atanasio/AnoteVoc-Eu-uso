package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.AnoteColors

@Composable
fun AppWatermark(
    modifier: Modifier = Modifier,
    size: Dp = 240.dp,
    markOpacity: Float = 0.20f,
    taglineOpacity: Float = 0.44f
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.brand_logo),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(size)
                .alpha(markOpacity)
        )
        Column(
            modifier = Modifier.offset(y = -(size * 0.16f)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "AnoteVocê",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.165f).sp,
                color = AnoteColors.BrandGreen,
                modifier = Modifier.alpha(markOpacity)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "SUAS NOTAS",
                fontFamily = FontFamily.Serif,
                fontSize = (size.value * 0.056f).sp,
                letterSpacing = 4.sp,
                color = AnoteColors.BrandTagline,
                modifier = Modifier.alpha(taglineOpacity)
            )
        }
    }
}

@Composable
fun AppleFolderIcon(
    modifier: Modifier = Modifier,
    color: Color = AnoteColors.Amber,
    filled: Boolean = false
) {
    Spacer(
        modifier = modifier
            .size(24.dp)
            .drawWithCache {
                val w = size.width
                val h = size.height
                if (filled) {
                    val backPath = Path().apply {
                        moveTo(w * 0.08f, h * 0.24f)
                        lineTo(w * 0.38f, h * 0.24f)
                        lineTo(w * 0.48f, h * 0.33f)
                        lineTo(w * 0.90f, h * 0.33f)
                        lineTo(w * 0.92f, h * 0.35f)
                        lineTo(w * 0.92f, h * 0.80f)
                        lineTo(w * 0.08f, h * 0.80f)
                        close()
                    }
                    val frontTopLeft = Offset(w * 0.08f, h * 0.35f)
                    val frontSize = Size(w * 0.84f, h * 0.47f)
                    val frontRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    val highlightStart = Offset(w * 0.13f, h * 0.38f)
                    val highlightEnd = Offset(w * 0.87f, h * 0.38f)
                    val stroke = Stroke(width = w * 0.045f)
                    onDrawBehind {
                        drawPath(path = backPath, color = AnoteColors.FolderSystemGoldBack)
                        drawRoundRect(
                            color = AnoteColors.FolderSystemGold,
                            topLeft = frontTopLeft,
                            size = frontSize,
                            cornerRadius = frontRadius
                        )
                        drawLine(
                            color = AnoteColors.FolderSystemGoldHighlight,
                            start = highlightStart,
                            end = highlightEnd,
                            strokeWidth = w * 0.045f
                        )
                        drawRoundRect(
                            color = AnoteColors.FolderSystemGoldBack,
                            topLeft = frontTopLeft,
                            size = frontSize,
                            cornerRadius = frontRadius,
                            style = stroke
                        )
                    }
                } else {
                    val fillPath = Path().apply {
                        moveTo(w * 0.08f, h * 0.25f)
                        lineTo(w * 0.36f, h * 0.25f)
                        lineTo(w * 0.45f, h * 0.34f)
                        lineTo(w * 0.92f, h * 0.34f)
                        lineTo(w * 0.92f, h * 0.82f)
                        lineTo(w * 0.08f, h * 0.82f)
                        close()
                    }
                    val tabStrokePath = Path().apply {
                        moveTo(w * 0.08f, h * 0.36f)
                        lineTo(w * 0.08f, h * 0.24f)
                        lineTo(w * 0.36f, h * 0.24f)
                        lineTo(w * 0.45f, h * 0.34f)
                    }
                    val fillColor = color.copy(alpha = 0.14f)
                    val bodyTopLeft = Offset(w * 0.08f, h * 0.34f)
                    val bodySize = Size(w * 0.84f, h * 0.48f)
                    val bodyRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    val stroke = Stroke(width = w * 0.08f)
                    onDrawBehind {
                        drawPath(path = fillPath, color = fillColor)
                        drawRoundRect(
                            color = color,
                            topLeft = bodyTopLeft,
                            size = bodySize,
                            cornerRadius = bodyRadius,
                            style = stroke
                        )
                        drawPath(
                            path = tabStrokePath,
                            color = color,
                            style = stroke
                        )
                    }
                }
            }
    )
}

@Composable
fun ToastBanner(
    message: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            color = Color.Black.copy(alpha = 0.82f),
            shape = CircleShape,
            shadowElevation = 8.dp
        ) {
            Text(
                text = message ?: "",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
fun AppleConfirmDialog(
    title: String,
    message: String?,
    confirmText: String,
    cancelText: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AnoteColors.BgCard.copy(alpha = 0.97f),
                shadowElevation = 16.dp,
                modifier = Modifier.widthIn(max = 290.dp).fillMaxWidth()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = AnoteColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        if (!message.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = message,
                                fontSize = 13.sp,
                                color = AnoteColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                        }
                    }
                    HorizontalDivider(color = AnoteColors.Divider, thickness = 0.8.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable(onClick = onConfirm)
                            .testTag("confirm_dialog_ok"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = confirmText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (destructive) AnoteColors.RedDelete else AnoteColors.AmberDark
                        )
                    }
                    HorizontalDivider(color = AnoteColors.Divider, thickness = 0.8.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable(onClick = onCancel)
                            .testTag("confirm_dialog_cancel"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cancelText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Normal,
                            color = AnoteColors.AmberDark
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ApplePromptDialog(
    title: String,
    placeholder: String = "",
    initialValue: String = "",
    confirmText: String,
    cancelText: String,
    onConfirm: (String) -> Unit,
    onCancel: () -> Unit
) {
    var value by remember(title, initialValue) { mutableStateOf(initialValue) }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AnoteColors.BgCard.copy(alpha = 0.97f),
                shadowElevation = 16.dp,
                modifier = Modifier.widthIn(max = 310.dp).fillMaxWidth()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = AnoteColors.TextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 10.dp)
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 16.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AnoteColors.BgGrouped)
                            .border(1.dp, AnoteColors.Divider, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = AnoteColors.TextSecondary,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BasicTextField(
                            value = value,
                            onValueChange = { value = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = 15.sp,
                                color = AnoteColors.TextPrimary,
                                textAlign = TextAlign.Center
                            ),
                            cursorBrush = SolidColor(AnoteColors.AmberDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("prompt_dialog_input")
                        )
                    }
                    HorizontalDivider(color = AnoteColors.Divider, thickness = 0.8.dp)
                    val valid = value.trim().isNotEmpty()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable(enabled = valid) { onConfirm(value) }
                            .testTag("prompt_dialog_ok"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = confirmText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (valid) AnoteColors.AmberDark else AnoteColors.AmberDark.copy(alpha = 0.4f)
                        )
                    }
                    HorizontalDivider(color = AnoteColors.Divider, thickness = 0.8.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable(onClick = onCancel)
                            .testTag("prompt_dialog_cancel"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cancelText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Normal,
                            color = AnoteColors.AmberDark
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PasscodePromptDialog(
    noteTitle: String,
    hint: String?,
    hasError: Boolean,
    onDismiss: () -> Unit,
    onUnlock: (String) -> Unit,
    errorMessage: String? = null,
    isProtectedMetadataHidden: Boolean = false
) {
    var password by remember(noteTitle, isProtectedMetadataHidden) { mutableStateOf("") }
    var localError by remember(noteTitle, isProtectedMetadataHidden) { mutableStateOf(false) }

    LaunchedEffect(hasError) {
        if (hasError) localError = true
    }

    val resolvedTitle = when {
        !isProtectedMetadataHidden && noteTitle.isNotBlank() -> noteTitle
        isProtectedMetadataHidden -> "Nota protegida"
        else -> "Nota"
    }
    val subtitleText = if (isProtectedMetadataHidden) {
        "Esta nota está protegida com senha. O título e a dica ficam ocultos até o desbloqueio."
    } else {
        "Esta nota está protegida com senha."
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = AnoteColors.BgCard.copy(alpha = 0.98f),
                shadowElevation = 20.dp,
                modifier = Modifier.widthIn(max = 300.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(AnoteColors.Amber),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Nota protegida",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = resolvedTitle,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = AnoteColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitleText,
                        fontSize = 13.sp,
                        color = AnoteColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("passcode_subtitle")
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AnoteColors.BgGrouped)
                            .border(1.dp, AnoteColors.Divider, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (password.isEmpty()) {
                            Text(
                                text = "Digite a senha",
                                color = AnoteColors.TextSecondary,
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BasicTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                localError = false
                            },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            textStyle = TextStyle(
                                fontSize = 16.sp,
                                color = AnoteColors.TextPrimary,
                                textAlign = TextAlign.Center
                            ),
                            cursorBrush = SolidColor(AnoteColors.AmberDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("passcode_input")
                        )
                    }
                    if (!isProtectedMetadataHidden && !hint.isNullOrBlank() && !localError) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Dica: $hint",
                            fontSize = 12.sp,
                            color = AnoteColors.TextSecondary
                        )
                    }
                    if (localError) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = errorMessage?.takeIf { it.isNotBlank() } ?: "Senha incorreta.",
                            fontSize = 12.sp,
                            color = AnoteColors.RedDelete,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AnoteColors.Divider)
                                .clickable(onClick = onDismiss)
                                .testTag("passcode_cancel_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Cancelar",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = AnoteColors.TextPrimary
                            )
                        }
                        val canUnlock = password.isNotEmpty()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (canUnlock) AnoteColors.AmberDark
                                    else AnoteColors.AmberDark.copy(alpha = 0.4f)
                                )
                                .clickable(enabled = canUnlock) { onUnlock(password) }
                                .testTag("passcode_unlock_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Desbloquear",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetPasswordSheet(
    onDismiss: () -> Unit,
    onSavePassword: (password: String, hint: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var password by remember { mutableStateOf("") }
    var verify by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    val minLength = 6
    val isValid = password.length >= minLength && password == verify

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AnoteColors.BgGrouped,
        dragHandle = null
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AnoteColors.BgCard)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancelar", color = AnoteColors.AmberDark, fontSize = 17.sp)
                }
                Text(
                    text = "Definir Senha",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AnoteColors.TextPrimary
                )
                TextButton(
                    enabled = isValid,
                    onClick = {
                        when {
                            password.isEmpty() -> error = "A senha é obrigatória."
                            password.length < minLength -> error = "Use pelo menos $minLength caracteres."
                            password != verify -> error = "As senhas não coincidem."
                            else -> {
                                onSavePassword(password, hint.trim())
                                onDismiss()
                            }
                        }
                    }
                ) {
                    Text(
                        "OK",
                        color = if (isValid) AnoteColors.AmberDark else AnoteColors.AmberDark.copy(alpha = 0.4f),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            HorizontalDivider(color = AnoteColors.Divider)

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Crie uma senha para esta nota. Ela será pedida sempre que a nota estiver bloqueada.",
                    fontSize = 13.sp,
                    color = AnoteColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                )
                if (error.isNotEmpty()) {
                    Text(
                        text = error,
                        fontSize = 13.sp,
                        color = AnoteColors.RedDelete,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AnoteColors.BgCard,
                    modifier = Modifier.border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
                ) {
                    Column {
                        LabeledPasswordRow(
                            label = "Senha",
                            value = password,
                            placeholder = "Mín. $minLength caracteres",
                            isPassword = true,
                            onValueChange = {
                                password = it
                                error = ""
                            }
                        )
                        HorizontalDivider(color = AnoteColors.Divider)
                        LabeledPasswordRow(
                            label = "Verificar",
                            value = verify,
                            placeholder = "Repita a senha",
                            isPassword = true,
                            onValueChange = {
                                verify = it
                                error = ""
                            }
                        )
                        HorizontalDivider(color = AnoteColors.Divider)
                        LabeledPasswordRow(
                            label = "Dica",
                            value = hint,
                            placeholder = "Recomendado",
                            isPassword = false,
                            onValueChange = { hint = it }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledPasswordRow(
    label: String,
    value: String,
    placeholder: String,
    isPassword: Boolean,
    onValueChange: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 17.sp,
            color = AnoteColors.TextPrimary,
            modifier = Modifier.width(100.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 17.sp,
                    color = AnoteColors.TextTertiary
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                keyboardOptions = if (isPassword) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
                textStyle = TextStyle(fontSize = 17.sp, color = AnoteColors.TextPrimary),
                cursorBrush = SolidColor(AnoteColors.AmberDark),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
