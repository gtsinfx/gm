package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AssistantFunction
import com.example.data.model.ChatAttachment
import com.example.data.model.OfficerQuickPrompt
import com.example.data.model.officerQuickPrompts
import com.example.ui.theme.BorderBright
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonBg
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.CyanMuted
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.IndigoAi
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.OnCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun GeminiComposerBar(
    inputText: String,
    selectedFunction: AssistantFunction,
    attachments: List<ChatAttachment>,
    attachmentError: String?,
    isSending: Boolean,
    isRecordingDictation: Boolean,
    isTranscribing: Boolean,
    onInputChanged: (String) -> Unit,
    onSelectFunction: (AssistantFunction) -> Unit,
    onQuickPromptSelected: (OfficerQuickPrompt) -> Unit,
    onAttachUri: (android.net.Uri) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onDismissAttachmentError: () -> Unit,
    onToggleMicDictation: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAttachMenu by remember { mutableStateOf(false) }
    var showFunctionMenu by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachUri(uri)
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAttachUri(uri)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleMicDictation()
        }
    }

    val canSend = (inputText.isNotBlank() || attachments.isNotEmpty()) && !isSending

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(visible = attachmentError != null) {
            Surface(
                color = CrimsonBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = attachmentError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissAttachmentError,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "ปิดแจ้งเตือน",
                            tint = CrimsonDanger,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Surface(
            color = MidnightPanel,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, BorderHairline),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Attachment chips strip
                AnimatedVisibility(visible = attachments.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        attachments.forEach { att ->
                            Surface(
                                color = ElevatedSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderBright)
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (att.isImage) Icons.Default.Image else Icons.Default.Description,
                                        contentDescription = null,
                                        tint = CyanAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = att.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 140.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "ลบไฟล์ ${att.displayName}",
                                        tint = TextSecondary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .clickable { onRemoveAttachment(att.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Main pill row: [+] [TextField] [Function v] [Mic] [Send]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // "+" Attach menu
                    Box {
                        IconButton(
                            onClick = { showAttachMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_attach_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.chat_attach_label),
                                tint = TextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showAttachMenu,
                            onDismissRequest = { showAttachMenu = false },
                            containerColor = MidnightPanel
                        ) {
                            DropdownMenuItem(
                                text = { Text("แนบรูปภาพ (Photo Picker)", color = TextPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Default.Image, contentDescription = null, tint = CyanAccent)
                                },
                                onClick = {
                                    showAttachMenu = false
                                    imagePickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("แนบไฟล์ / เอกสาร (PDF, TXT, LOG, CSV)", color = TextPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Default.AttachFile, contentDescription = null, tint = IndigoAi)
                                },
                                onClick = {
                                    showAttachMenu = false
                                    documentPickerLauncher.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "text/*",
                                            "application/json",
                                            "application/octet-stream"
                                        )
                                    )
                                }
                            )
                        }
                    }

                    // Input text field
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp, max = 120.dp)
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.chat_input_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = onInputChanged,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                            cursorBrush = SolidColor(CyanAccent),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = { if (canSend) onSend() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_input_field")
                        )
                    }

                    // Function dropdown pill (replaces model picker on composer!)
                    Box {
                        Surface(
                            color = ElevatedSurface,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { showFunctionMenu = true }
                                .testTag("chat_function_dropdown")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = functionIcon(selectedFunction),
                                    contentDescription = null,
                                    tint = CyanAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = selectedFunction.shortLabelTh,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.chat_function_dropdown_label),
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showFunctionMenu,
                            onDismissRequest = { showFunctionMenu = false },
                            containerColor = MidnightPanel,
                            modifier = Modifier.widthIn(min = 270.dp, max = 330.dp)
                        ) {
                            Text(
                                text = "เลือกฟังก์ชันใช้งาน",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )

                            AssistantFunction.entries.forEach { fn ->
                                val selected = fn == selectedFunction
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = fn.titleTh,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (selected) CyanAccent else TextPrimary
                                            )
                                            Text(
                                                text = fn.descriptionTh,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (selected) Icons.Default.Check else functionIcon(fn),
                                            contentDescription = null,
                                            tint = if (selected) CyanAccent else TextSecondary
                                        )
                                    },
                                    onClick = {
                                        showFunctionMenu = false
                                        onSelectFunction(fn)
                                    },
                                    modifier = Modifier.testTag("function_option_${fn.name}")
                                )
                            }

                            HorizontalDivider(
                                color = BorderHairline,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )

                            Text(
                                text = "เจ้าหน้าที่กดถามได้เลย",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = IndigoAi,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )

                            officerQuickPrompts.forEach { preset ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = preset.titleTh,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = TextPrimary
                                            )
                                            Text(
                                                text = preset.subtitleTh,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Bolt,
                                            contentDescription = null,
                                            tint = IndigoAi
                                        )
                                    },
                                    onClick = {
                                        showFunctionMenu = false
                                        onQuickPromptSelected(preset)
                                    },
                                    modifier = Modifier.testTag("dropdown_preset_${preset.id}")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    // Mic dictation button
                    IconButton(
                        onClick = {
                            if (isRecordingDictation) {
                                onToggleMicDictation()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    onToggleMicDictation()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        enabled = !isTranscribing,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_mic_button")
                    ) {
                        when {
                            isTranscribing -> CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = IndigoAi
                            )
                            isRecordingDictation -> Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = stringResource(R.string.chat_mic_stop_label),
                                tint = CrimsonDanger,
                                modifier = Modifier.size(22.dp)
                            )
                            else -> Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = stringResource(R.string.chat_mic_label),
                                tint = TextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Send button (compact circular blue button when ready)
                    AnimatedVisibility(visible = canSend || isSending) {
                        Box(
                            modifier = Modifier
                                .padding(end = 2.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (canSend) CyanAccent else ElevatedSurface)
                                .clickable(enabled = canSend, onClick = onSend)
                                .testTag("chat_send_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = CyanAccent
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.chat_send_label),
                                    tint = OnCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

fun functionIcon(function: AssistantFunction): ImageVector = when (function) {
    AssistantFunction.GENERAL_CHAT -> Icons.Default.AutoAwesome
    AssistantFunction.LINK_IP_CHECK -> Icons.Default.Security
    AssistantFunction.FILE_SUMMARY -> Icons.Default.Description
    AssistantFunction.GEO_MAP_ANALYSIS -> Icons.Default.Map
}
