package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.UiState
import com.example.ui.theme.BorderBright
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonBg
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldBg
import com.example.ui.theme.EmeraldValid
import com.example.ui.theme.IndigoAi
import com.example.ui.theme.IndigoBg
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DiagnosticViewModel
import com.example.ui.viewmodel.LiveStatus
import com.example.ui.viewmodel.VoiceAiViewModel

@Composable
fun VoiceReconScreen(
    diagnosticViewModel: DiagnosticViewModel,
    voiceAiViewModel: VoiceAiViewModel,
    onRunQueryFromTranscript: (String) -> Unit,
    onBackToDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToDashboard)

    val context = LocalContext.current
    val reportState by diagnosticViewModel.reportState.collectAsStateWithLifecycle()
    val liveStatus by voiceAiViewModel.liveStatus.collectAsStateWithLifecycle()
    val liveError by voiceAiViewModel.liveError.collectAsStateWithLifecycle()
    val transcripts by voiceAiViewModel.liveTranscripts.collectAsStateWithLifecycle()
    val isRecordingDictation by voiceAiViewModel.isRecordingDictation.collectAsStateWithLifecycle()
    val transcribeState by voiceAiViewModel.transcribeState.collectAsStateWithLifecycle()

    var pendingAction by remember { mutableStateOf<String?>(null) }

    val activeReport = (reportState as? UiState.Success)?.data

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            when (pendingAction) {
                "live" -> voiceAiViewModel.startLiveSession(activeReport)
                "transcribe" -> voiceAiViewModel.startDictationRecording()
            }
        }
        pendingAction = null
    }

    val pulse = rememberInfiniteTransition(label = "livePulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Voice Session Card (gemini-3.8-live)
        item {
            Surface(
                color = MidnightPanel,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.dp,
                    if (liveStatus == LiveStatus.ACTIVE) EmeraldValid.copy(alpha = 0.6f) else BorderHairline
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.voice_live_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = if (activeReport != null) {
                            "บริบทปัจจุบัน: ${activeReport.targetInput} (${activeReport.asnInfo.asn} · ${activeReport.rpkiInfo.status.name})"
                        } else {
                            "ถาม-ตอบเกี่ยวกับ ASN, BGP, RPKI หรือพิกัดแผนที่ด้วยเสียงสด"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .scale(if (liveStatus == LiveStatus.ACTIVE) scale else 1f)
                            .clip(CircleShape)
                            .background(
                                if (liveStatus == LiveStatus.ACTIVE) EmeraldBg else IndigoBg
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = liveStatus.labelTh,
                            tint = if (liveStatus == LiveStatus.ACTIVE) EmeraldValid else IndigoAi,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    Text(
                        text = liveStatus.labelTh,
                        style = MaterialTheme.typography.titleSmall,
                        color = when (liveStatus) {
                            LiveStatus.ACTIVE -> EmeraldValid
                            LiveStatus.ERROR -> CrimsonDanger
                            else -> CyanAccent
                        }
                    )

                    if (liveError != null) {
                        Surface(
                            color = CrimsonBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = liveError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (liveStatus == LiveStatus.ACTIVE || liveStatus == LiveStatus.CONNECTING) {
                            Button(
                                onClick = { voiceAiViewModel.stopLiveSession() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonDanger,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("live_stop_button")
                            ) {
                                Icon(Icons.Default.CallEnd, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.voice_stop_live))
                            }
                        } else {
                            Button(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        voiceAiViewModel.startLiveSession(activeReport)
                                    } else {
                                        pendingAction = "live"
                                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyanAccent,
                                    contentColor = OnCyan
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("live_voice_button")
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.voice_start_live))
                            }
                        }
                    }
                }
            }
        }

        // Audio Transcription Card (gemini-3.5-transcribe)
        item {
            Surface(
                color = MidnightPanel,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.voice_transcribe_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "อัดเสียงพูดเพื่อถอดความเป็น IP, โดเมน หรือหมายเลข ASN แล้วส่งสแกนทันที (โมเดล gemini-3.5-transcribe)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Button(
                        onClick = {
                            if (isRecordingDictation) {
                                voiceAiViewModel.stopDictationAndTranscribe()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    voiceAiViewModel.startDictationRecording()
                                } else {
                                    pendingAction = "transcribe"
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecordingDictation) CrimsonDanger else IndigoAi,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("transcribe_record_button")
                    ) {
                        Icon(
                            imageVector = if (isRecordingDictation) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (isRecordingDictation) "หยุดอัดเสียงและถอดความ"
                            else "แตะเพื่อพูดถอดความ"
                        )
                    }

                    when (val t = transcribeState) {
                        is UiState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = IndigoAi
                                )
                                Text(
                                    text = "กำลังถอดเสียงเป็นข้อความ...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        is UiState.Success -> {
                            Surface(
                                color = ElevatedSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderBright),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = t.data,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextPrimary
                                    )
                                    OutlinedButton(
                                        onClick = { onRunQueryFromTranscript(t.data) },
                                        border = BorderStroke(1.dp, CyanAccent),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("run_transcribed_scan")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            tint = CyanAccent
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("นำข้อความนี้ไปสแกนเครือข่าย", color = CyanAccent)
                                    }
                                }
                            }
                        }
                        is UiState.Error -> {
                            Text(
                                text = t.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonDanger
                            )
                        }
                        else -> Unit
                    }
                }
            }
        }

        if (transcripts.isNotEmpty()) {
            item {
                Text(
                    text = "บันทึกการสนทนาเสียงสด",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            items(transcripts, key = { it.id }) { msg ->
                Surface(
                    color = if (msg.isUser) ElevatedSurface else IndigoBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (msg.isUser) "คุณ" else "GeoASN AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (msg.isUser) CyanAccent else IndigoAi
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}
