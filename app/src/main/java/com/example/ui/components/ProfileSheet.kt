package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.PhotoTransform
import com.example.data.model.UserProfile
import com.example.ui.theme.AnoteColors
import com.example.utils.ImageUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (UserProfile) -> Unit,
    onOpenBackup: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(profile) { mutableStateOf(profile.name) }
    var phone by remember(profile) { mutableStateOf(profile.phone) }
    var email by remember(profile) { mutableStateOf(profile.email) }
    var photoPath by remember(profile) { mutableStateOf(profile.photo) }
    var transform by remember(profile) {
        mutableStateOf(profile.photoTransform ?: PhotoTransform())
    }
    var photoError by remember { mutableStateOf("") }
    var showSelfieCamera by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val saved = ImageUtils.saveResizedUriToInternalFile(context, uri, "profile", 1024, 85)
            if (saved != null) {
                photoPath = saved
                transform = PhotoTransform()
                photoError = ""
            } else {
                photoError = "Não foi possível carregar a foto."
            }
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showSelfieCamera = true
            photoError = ""
        } else {
            photoError = "Permissão da câmera negada."
        }
    }

    val photoBitmap = remember(photoPath) {
        ImageUtils.decodeSampledBitmap(photoPath, 600)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AnoteColors.BgGrouped,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("profile_cancel_button")
                ) {
                    Text("Cancelar", color = AnoteColors.AmberDark, fontSize = 17.sp)
                }
                Text(
                    text = "Perfil",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AnoteColors.TextPrimary
                )
                TextButton(
                    onClick = {
                        onSave(
                            UserProfile(
                                name = name.trim(),
                                phone = phone.trim(),
                                email = email.trim(),
                                photo = photoPath,
                                photoTransform = if (photoPath != null) transform else null
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier.testTag("profile_save_button")
                ) {
                    Text("OK", color = AnoteColors.AmberDark, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            HorizontalDivider(color = AnoteColors.Divider)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Photo Studio Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AnoteColors.Divider, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .clip(CircleShape)
                                .background(AnoteColors.Divider)
                                .pointerInput(photoPath) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        transform = transform.copy(
                                            x = transform.x + dragAmount.x,
                                            y = transform.y + dragAmount.y
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (photoBitmap != null) {
                                Image(
                                    bitmap = photoBitmap.asImageBitmap(),
                                    contentDescription = "Foto do usuário",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            translationX = transform.x
                                            translationY = transform.y
                                            rotationZ = transform.rotate
                                            scaleX = transform.scale
                                            scaleY = transform.scale
                                        }
                                )
                            } else if (name.trim().isNotEmpty()) {
                                Text(
                                    text = name.trim().first().uppercase(),
                                    fontSize = 42.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AnoteColors.TextSecondary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = "Avatar padrão",
                                    tint = AnoteColors.TextSecondary,
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                        }

                        if (photoError.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(photoError, color = AnoteColors.RedDelete, fontSize = 13.sp)
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Arraste para centralizar", fontSize = 12.sp, color = AnoteColors.TextSecondary)

                        if (photoBitmap != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(AnoteColors.Divider)
                                        .clickable {
                                            transform = transform.copy(
                                                scale = (transform.scale - 0.1f).coerceAtLeast(0.5f)
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("−", fontSize = 18.sp, color = AnoteColors.TextPrimary)
                                }
                                Slider(
                                    value = transform.scale,
                                    onValueChange = { transform = transform.copy(scale = it) },
                                    valueRange = 0.5f..3f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = AnoteColors.AmberDark,
                                        activeTrackColor = AnoteColors.AmberDark
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(AnoteColors.Divider)
                                        .clickable {
                                            transform = transform.copy(
                                                scale = (transform.scale + 0.1f).coerceAtMost(3f)
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+", fontSize = 18.sp, color = AnoteColors.TextPrimary)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AnoteColors.AmberDark)
                                    .clickable {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("profile_pick_photo_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (photoBitmap != null) "Trocar foto" else "Escolher foto",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White)
                                    .border(1.dp, AnoteColors.Divider, RoundedCornerShape(10.dp))
                                    .clickable {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            showSelfieCamera = true
                                        } else {
                                            cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    }
                                    .testTag("profile_take_photo_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Tirar foto",
                                    color = AnoteColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        if (photoBitmap != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White)
                                        .border(1.dp, AnoteColors.Divider, RoundedCornerShape(10.dp))
                                        .clickable {
                                            transform = transform.copy(rotate = (transform.rotate + 90f) % 360f)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Girar", color = AnoteColors.TextPrimary, fontSize = 14.sp)
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White)
                                        .border(1.dp, AnoteColors.Divider, RoundedCornerShape(10.dp))
                                        .clickable { transform = PhotoTransform() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Centralizar", color = AnoteColors.TextPrimary, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }

                // Identity fields
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
                ) {
                    Column {
                        ProfileFieldRow(
                            label = "Nome",
                            value = name,
                            placeholder = "Seu nome",
                            keyboardType = KeyboardType.Text,
                            onValueChange = { name = it }
                        )
                        HorizontalDivider(color = AnoteColors.Divider)
                        ProfileFieldRow(
                            label = "Telefone",
                            value = phone,
                            placeholder = "(00) 00000-0000",
                            keyboardType = KeyboardType.Phone,
                            onValueChange = { phone = it }
                        )
                        HorizontalDivider(color = AnoteColors.Divider)
                        ProfileFieldRow(
                            label = "E-mail",
                            value = email,
                            placeholder = "voce@email.com",
                            keyboardType = KeyboardType.Email,
                            onValueChange = { email = it }
                        )
                    }
                }

                // Backup Entry
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AnoteColors.Divider, RoundedCornerShape(12.dp))
                        .clickable { onOpenBackup() }
                        .testTag("profile_open_backup_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Backup das notas", fontSize = 17.sp, color = AnoteColors.TextPrimary)
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = AnoteColors.TextTertiary
                        )
                    }
                }
            }
        }
    }

    if (showSelfieCamera) {
        CameraCaptureModal(
            title = "Tirar Foto",
            useFrontCamera = true,
            maxEdgePx = 1024,
            subdir = "profile",
            onDismiss = { showSelfieCamera = false },
            onCaptured = { path ->
                photoPath = path
                transform = PhotoTransform()
                photoError = ""
                showSelfieCamera = false
            }
        )
    }
}

@Composable
private fun ProfileFieldRow(
    label: String,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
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
            modifier = Modifier.width(92.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(placeholder, fontSize = 17.sp, color = AnoteColors.TextTertiary)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = TextStyle(fontSize = 17.sp, color = AnoteColors.TextPrimary),
                cursorBrush = SolidColor(AnoteColors.AmberDark),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
