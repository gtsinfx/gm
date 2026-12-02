package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.DiagnosticReport
import com.example.data.model.UiState
import com.example.data.model.officerQuickPrompts
import com.example.ui.components.CollapsibleSectionCard
import com.example.ui.components.GeminiComposerBar
import com.example.ui.components.OfficerVerdictCard
import com.example.ui.components.functionIcon
import com.example.ui.theme.BorderBright
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonBg
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.CyanMuted
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldValid
import com.example.ui.theme.IndigoAi
import com.example.ui.theme.IndigoBg
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.DiagnosticViewModel
import com.example.ui.viewmodel.VoiceAiViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiChatScreen(
    chatViewModel: ChatViewModel,
    diagnosticViewModel: DiagnosticViewModel,
    voiceAiViewModel: VoiceAiViewModel,
    currentUserId: String?,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMapForReport: (DiagnosticReport) -> Unit,
    onOpenLiveVoice: () -> Unit,
    onRequireSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val messages by chatViewModel.messages.collectAsStateWithLifecycle()
    val inputText by chatViewModel.inputText.collectAsStateWithLifecycle()
    val selectedFunction by chatViewModel.selectedFunction.collectAsStateWithLifecycle()
    val pendingAttachments by chatViewModel.pendingAttachments.collectAsStateWithLifecycle()
    val attachmentError by chatViewModel.attachmentError.collectAsStateWithLifecycle()
    val isSending by chatViewModel.isSending.collectAsStateWithLifecycle()
    val aiSettings by chatViewModel.aiSettings.collectAsStateWithLifecycle()
    val saveStates by chatViewModel.saveMessageIds.collectAsStateWithLifecycle()
    val officerBriefingState by diagnosticViewModel.officerBriefingState.collectAsStateWithLifecycle()

    val isRecordingDictation by voiceAiViewModel.isRecordingDictation.collectAsStateWithLifecycle()
    val transcribeState by voiceAiViewModel.transcribeState.collectAsStateWithLifecycle()
    val isTranscribing = transcribeState is UiState.Loading

    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val toggleMic: () -> Unit = {
        if (isRecordingDictation) {
            voiceAiViewModel.stopDictationAndTranscribe { transcript ->
                val current = chatViewModel.inputText.value.trim()
                val merged = if (current.isBlank()) transcript else "$current $transcript"
                chatViewModel.updateInputText(merged)
            }
        } else {
            voiceAiViewModel.startDictationRecording()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightPanel)
            .statusBarsPadding()
    ) {
        // Minimal Google Gemini-style Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("open_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = stringResource(R.string.chat_open_menu),
                        tint = TextPrimary
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Surface(
                        color = ElevatedSurface,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenSettings)
                            .testTag("top_model_badge")
                    ) {
                        Text(
                            text = aiSettings.effectiveDisplayLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = { chatViewModel.startNewChat() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("top_new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddComment,
                            contentDescription = stringResource(R.string.chat_new_session),
                            tint = TextPrimary
                        )
                    }
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.chat_open_settings),
                        tint = TextPrimary
                    )
                }
            }
        }

        if (messages.isEmpty()) {
            // Centered Minimal Zero-State with Ambient Soft Google-Blue Glow (matching Gemini reference)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                CyanMuted.copy(alpha = 0.55f),
                                IndigoBg.copy(alpha = 0.20f),
                                MidnightPanel
                            ),
                            radius = 900f
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.chat_greeting_subtitle),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium),
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.chat_greeting_title) + " · วางลิงก์ แนบไฟล์ หรือเลือกคำถามด่วนได้ทันที",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    GeminiComposerBar(
                        inputText = inputText,
                        selectedFunction = selectedFunction,
                        attachments = pendingAttachments,
                        attachmentError = attachmentError,
                        isSending = isSending,
                        isRecordingDictation = isRecordingDictation,
                        isTranscribing = isTranscribing,
                        onInputChanged = { chatViewModel.updateInputText(it) },
                        onSelectFunction = { chatViewModel.selectFunction(it) },
                        onQuickPromptSelected = { chatViewModel.runQuickPrompt(it) },
                        onAttachUri = { uri -> chatViewModel.attachUri(context.contentResolver, uri) },
                        onRemoveAttachment = { id -> chatViewModel.removeAttachment(id) },
                        onDismissAttachmentError = { chatViewModel.clearAttachmentError() },
                        onToggleMicDictation = toggleMic,
                        onSend = { chatViewModel.sendMessage() }
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        officerQuickPrompts.forEach { preset ->
                            AssistChip(
                                onClick = { chatViewModel.runQuickPrompt(preset) },
                                label = {
                                    Text(
                                        text = preset.titleTh,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = CyanAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MidnightPanel.copy(alpha = 0.92f),
                                    labelColor = TextPrimary
                                ),
                                border = AssistChipDefaults.assistChipBorder(
                                    enabled = true,
                                    borderColor = BorderHairline
                                ),
                                modifier = Modifier.testTag("zero_chip_${preset.id}")
                            )
                        }

                        AssistChip(
                            onClick = onOpenLiveVoice,
                            label = {
                                Text(
                                    text = stringResource(R.string.chat_open_live_voice),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = IndigoAi,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MidnightPanel.copy(alpha = 0.92f),
                                labelColor = TextPrimary
                            ),
                            border = AssistChipDefaults.assistChipBorder(
                                enabled = true,
                                borderColor = BorderHairline
                            ),
                            modifier = Modifier.testTag("zero_chip_live_voice")
                        )
                    }
                }
            }
        } else {
            // Active Chat Conversation + Pinned Bottom Pill Composer
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MidnightPanel),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    if (msg.isUser) {
                        UserMessageBubble(message = msg)
                    } else {
                        AssistantMessageBlock(
                            message = msg,
                            saveState = saveStates[msg.id] ?: UiState.Idle,
                            officerBriefingState = officerBriefingState,
                            onRequestBriefingForReport = { report ->
                                diagnosticViewModel.loadDiagnosticReportForBriefing(report)
                            },
                            onOpenMap = onOpenMapForReport,
                            onSaveToCloud = { report ->
                                chatViewModel.saveReportToCloud(
                                    messageId = msg.id,
                                    report = report,
                                    aiSummary = msg.text.takeIf { it.isNotBlank() },
                                    userId = currentUserId,
                                    onRequireSignIn = onRequireSignIn
                                )
                            }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MidnightPanel)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .navigationBarsPadding()
                    .imePadding(),
                contentAlignment = Alignment.Center
            ) {
                GeminiComposerBar(
                    inputText = inputText,
                    selectedFunction = selectedFunction,
                    attachments = pendingAttachments,
                    attachmentError = attachmentError,
                    isSending = isSending,
                    isRecordingDictation = isRecordingDictation,
                    isTranscribing = isTranscribing,
                    onInputChanged = { chatViewModel.updateInputText(it) },
                    onSelectFunction = { chatViewModel.selectFunction(it) },
                    onQuickPromptSelected = { chatViewModel.runQuickPrompt(it) },
                    onAttachUri = { uri -> chatViewModel.attachUri(context.contentResolver, uri) },
                    onRemoveAttachment = { id -> chatViewModel.removeAttachment(id) },
                    onDismissAttachmentError = { chatViewModel.clearAttachmentError() },
                    onToggleMicDictation = toggleMic,
                    onSend = { chatViewModel.sendMessage() },
                    modifier = Modifier.widthIn(max = 680.dp)
                )
            }
        }
    }
}

@Composable
private fun UserMessageBubble(message: ChatMessage) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        Surface(
            color = CyanMuted.copy(alpha = 0.52f),
            shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (message.attachments.isNotEmpty()) {
                    message.attachments.forEach { att ->
                        Surface(
                            color = MidnightPanel,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (att.isImage) Icons.Default.Image else Icons.Default.Description,
                                    contentDescription = null,
                                    tint = CyanAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = att.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            }
        }
    }
}

@Composable
private fun AssistantMessageBlock(
    message: ChatMessage,
    saveState: UiState<String>,
    officerBriefingState: UiState<String>,
    onRequestBriefingForReport: (DiagnosticReport) -> Unit,
    onOpenMap: (DiagnosticReport) -> Unit,
    onSaveToCloud: (DiagnosticReport) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copiedReply by remember(message.id) { mutableStateOf(false) }

    LaunchedEffect(copiedReply) {
        if (copiedReply) {
            delay(2000L)
            copiedReply = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Assistant Header Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(IndigoBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = functionIcon(message.functionUsed),
                    contentDescription = null,
                    tint = IndigoAi,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = message.functionUsed.titleTh,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
            if (message.modelLabel.isNotBlank()) {
                Surface(
                    color = ElevatedSurface,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = message.modelLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            if (message.isStreaming) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = CyanAccent
                )
            }
        }

        // Inline Officer Verdict Card + Map + Save + Deep Tech when URL/IP report exists
        val report = message.diagnosticReport
        if (report != null) {
            OfficerVerdictCard(
                report = report,
                briefingState = officerBriefingState,
                onRequestAiBriefing = { onRequestBriefingForReport(report) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onOpenMap(report) },
                    border = BorderStroke(1.dp, CyanAccent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("chat_open_map_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = null,
                        tint = CyanAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.chat_open_map), color = CyanAccent, maxLines = 1)
                }

                val isSaved = saveState is UiState.Success
                OutlinedButton(
                    onClick = { onSaveToCloud(report) },
                    enabled = saveState !is UiState.Loading && !isSaved,
                    border = BorderStroke(1.dp, if (isSaved) EmeraldValid else BorderBright),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("chat_save_cloud_${message.id}")
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                        contentDescription = null,
                        tint = if (isSaved) EmeraldValid else TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSaved) stringResource(R.string.action_saved) else stringResource(R.string.action_save_scan),
                        color = if (isSaved) EmeraldValid else TextPrimary,
                        maxLines = 1
                    )
                }
            }

            CollapsibleSectionCard(
                title = "รายละเอียดเชิงเทคนิค (ASN / BGP / พอร์ต / DNS)",
                subtitle = "${report.asnInfo.asn} · ${report.asnInfo.holder} · ${report.geoLocation.city}, ${report.geoLocation.country}",
                icon = Icons.Default.Dns,
                accentColor = CyanAccent,
                initiallyExpanded = report.reputation.vulns.isNotEmpty(),
                testTag = "chat_tech_details_${message.id}"
            ) {
                Text(
                    text = "IP: ${report.resolvedIp} | Prefix: ${report.asnInfo.prefix} | RIR: ${report.asnInfo.rir}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = TextPrimary
                )
                Text(
                    text = "RPKI: ${report.rpkiInfo.status.labelTh} (${report.rpkiInfo.detail})",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    text = "BGP: v4=${report.bgpStats.announcedV4Count}, v6=${report.bgpStats.announcedV6Count}, Peers=${report.bgpStats.visiblePeersCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    text = "พอร์ตเปิด: ${if (report.reputation.openPorts.isEmpty()) "ไม่พบ" else report.reputation.openPorts.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                if (report.reputation.vulns.isNotEmpty()) {
                    Text(
                        text = "CVE: ${report.reputation.vulns.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonDanger
                    )
                }
            }
        }

        // Main AI Streamed Reply
        if (message.text.isNotBlank()) {
            Surface(
                color = ElevatedSurface.copy(alpha = 0.65f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    if (!message.isStreaming) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        clipboard.setText(AnnotatedString(message.text))
                                        copiedReply = true
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (copiedReply) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = "คัดลอกคำตอบ",
                                    tint = if (copiedReply) EmeraldValid else TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (copiedReply) "คัดลอกแล้ว" else "คัดลอกคำตอบ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (copiedReply) EmeraldValid else TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!message.errorMessage.isNullOrBlank()) {
            Surface(
                color = CrimsonBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = message.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}
