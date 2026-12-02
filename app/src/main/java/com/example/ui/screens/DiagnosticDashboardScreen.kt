package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.DiagnosticReport
import com.example.data.model.RiskLevel
import com.example.data.model.RpkiStatus
import com.example.data.model.UiState
import com.example.ui.components.CollapsibleSectionCard
import com.example.ui.components.OfficerHelpBottomSheet
import com.example.ui.components.OfficerVerdictCard
import com.example.ui.theme.AmberBg
import com.example.ui.theme.AmberWarn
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
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.viewmodel.DiagnosticViewModel
import com.example.ui.viewmodel.VoiceAiViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosticDashboardScreen(
    diagnosticViewModel: DiagnosticViewModel,
    voiceAiViewModel: VoiceAiViewModel,
    isSignedIn: Boolean,
    onOpenMapTab: () -> Unit,
    onRequireSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val queryInput by diagnosticViewModel.queryInput.collectAsStateWithLifecycle()
    val reportState by diagnosticViewModel.reportState.collectAsStateWithLifecycle()
    val officerBriefingState by diagnosticViewModel.officerBriefingState.collectAsStateWithLifecycle()
    val saveState by diagnosticViewModel.saveState.collectAsStateWithLifecycle()
    val isRecording by voiceAiViewModel.isRecordingDictation.collectAsStateWithLifecycle()
    val transcribeState by voiceAiViewModel.transcribeState.collectAsStateWithLifecycle()
    var showHelpSheet by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceAiViewModel.startDictationRecording()
        }
    }

    if (showHelpSheet) {
        OfficerHelpBottomSheet(onDismiss = { showHelpSheet = false })
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Search Input Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ศูนย์ตรวจสอบเครือข่าย GeoASN",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "ตรวจสอบ IP, เว็บไซต์ และความปลอดภัยสำหรับเจ้าหน้าที่",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showHelpSheet = true },
                                border = BorderStroke(1.dp, BorderBright),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("officer_help_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.HelpOutline,
                                    contentDescription = stringResource(R.string.officer_help_button),
                                    tint = CyanAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.officer_help_button),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanAccent
                                )
                            }
                            Surface(
                                color = EmeraldBg,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, EmeraldValid.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldValid,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = queryInput,
                        onValueChange = { diagnosticViewModel.updateQuery(it) },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.input_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = MonoFontFamily),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "ค้นหาเป้าหมาย",
                                tint = CyanAccent
                            )
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (queryInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = { diagnosticViewModel.updateQuery("") },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "ล้างข้อความ",
                                            tint = TextSecondary
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        if (isRecording) {
                                            voiceAiViewModel.stopDictationAndTranscribe { text ->
                                                diagnosticViewModel.updateQuery(text)
                                                diagnosticViewModel.runDiagnostic(text)
                                            }
                                        } else {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                voiceAiViewModel.startDictationRecording()
                                            } else {
                                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("dictate_button")
                                ) {
                                    Icon(
                                        imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                        contentDescription = stringResource(R.string.action_dictate),
                                        tint = if (isRecording) CrimsonDanger else IndigoAi
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                diagnosticViewModel.runDiagnostic()
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanAccent,
                            unfocusedBorderColor = BorderBright,
                            focusedContainerColor = ElevatedSurface,
                            unfocusedContainerColor = ElevatedSurface,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("target_input")
                    )

                    if (isRecording) {
                        Text(
                            text = "กำลังบันทึกเสียง... แตะปุ่มหยุดเพื่อถอดเสียงด้วย Gemini Transcribe",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonDanger
                        )
                    } else if (transcribeState is UiState.Loading) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = IndigoAi
                        )
                    } else if (transcribeState is UiState.Error) {
                        Text(
                            text = (transcribeState as UiState.Error).message,
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberWarn
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                diagnosticViewModel.runDiagnostic()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanAccent,
                                contentColor = OnCyan
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_scan),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (reportState is UiState.Success) {
                            val saved = saveState is UiState.Success
                            OutlinedButton(
                                onClick = {
                                    diagnosticViewModel.saveCurrentScan(
                                        onRequireSignIn = onRequireSignIn
                                    )
                                },
                                enabled = saveState !is UiState.Loading,
                                border = BorderStroke(
                                    1.dp,
                                    if (saved) EmeraldValid else BorderBright
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("save_scan_button")
                            ) {
                                if (saveState is UiState.Loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = CyanAccent
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (saved) Icons.Default.CheckCircle else Icons.Default.BookmarkAdd,
                                        contentDescription = null,
                                        tint = if (saved) EmeraldValid else CyanAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            saved -> stringResource(R.string.action_saved)
                                            isSignedIn -> stringResource(R.string.action_save_scan)
                                            else -> "บันทึกคลาวด์"
                                        },
                                        color = if (saved) EmeraldValid else TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Officer quick-scan target chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val samples = listOf(
                            "DNS หลัก (1.1.1.1)" to "1.1.1.1",
                            "Google DNS (8.8.8.8)" to "8.8.8.8",
                            "Cloudflare" to "cloudflare.com",
                            "Google ไทย" to "google.co.th",
                            "AS13335" to "AS13335",
                            "AS45629" to "AS45629"
                        )
                        samples.forEach { (label, target) ->
                            AssistChip(
                                onClick = {
                                    focusManager.clearFocus()
                                    diagnosticViewModel.runDiagnostic(target)
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = ElevatedSurface,
                                    labelColor = CyanAccent
                                ),
                                border = BorderStroke(1.dp, BorderHairline)
                            )
                        }
                    }
                }
            }
        }

        // Body States
        when (val state = reportState) {
            is UiState.Idle -> {
                item {
                    EmptyDiagnosticCard()
                }
            }
            is UiState.Loading -> {
                item {
                    Surface(
                        color = MidnightPanel,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = CyanAccent)
                            Text(
                                text = "กำลังสืบค้น DNS, RIPEstat ASN, RPKI, BGP และพิกัด IP...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = CrimsonBg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = "ข้อผิดพลาด",
                                tint = CrimsonDanger
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ไม่สามารถวิเคราะห์เป้าหมายได้",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            IconButton(
                                onClick = { diagnosticViewModel.runDiagnostic() },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "ลองใหม่",
                                    tint = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
            is UiState.Success -> {
                val report = state.data
                item {
                    AnimatedVisibility(visible = true, enter = fadeIn()) {
                        DiagnosticResultsContent(
                            report = report,
                            officerBriefingState = officerBriefingState,
                            onRequestAiBriefing = { diagnosticViewModel.runOfficerBriefing() },
                            onPivotLookup = { newTarget ->
                                diagnosticViewModel.runDiagnostic(newTarget)
                            },
                            onOpenMapTab = onOpenMapTab
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiagnosticResultsContent(
    report: DiagnosticReport,
    officerBriefingState: UiState<String>,
    onRequestAiBriefing: () -> Unit,
    onPivotLookup: (String) -> Unit,
    onOpenMapTab: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 680.dp

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OfficerVerdictCard(
                report = report,
                briefingState = officerBriefingState,
                onRequestAiBriefing = onRequestAiBriefing
            )

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        IdentitySummaryCard(report, onOpenMapTab)
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        RpkiValidationCard(report)
                    }
                }
            } else {
                IdentitySummaryCard(report, onOpenMapTab)
                RpkiValidationCard(report)
            }

            Text(
                text = stringResource(R.string.officer_deep_tech_title),
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )

            ReputationCard(report)
            BgpStatsCard(report, onPivotLookup)
            AsPathCard(report, onPivotLookup)

            if (report.dnsRecords.isNotEmpty()) {
                DnsRecordsCard(report)
            }
        }
    }
}

@Composable
private fun IdentitySummaryCard(report: DiagnosticReport, onOpenMapTab: () -> Unit) {
    SectionCard(
        title = stringResource(R.string.section_identity),
        subtitle = "องค์กรผู้ดูแลระบบ IP และตำแหน่งที่ตั้งเซิร์ฟเวอร์",
        icon = Icons.Default.Public,
        accentColor = CyanAccent
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = report.asnInfo.asn,
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
                    color = CyanAccent
                )
                Text(
                    text = report.asnInfo.holder,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
            }
            Surface(
                color = ElevatedSurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BorderBright)
            ) {
                Text(
                    text = report.targetType.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanAccent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        HorizontalDivider(color = BorderHairline)

        TelemetryRow("IP เป้าหมาย", report.resolvedIp, isMono = true)
        TelemetryRow("IP Prefix (CIDR)", report.asnInfo.prefix, isMono = true)
        TelemetryRow("ผู้ดูแลทะเบียน (RIR)", report.asnInfo.rir)
        TelemetryRow(
            "พิกัดภูมิศาสตร์",
            "${report.geoLocation.city}, ${report.geoLocation.country} (${report.geoLocation.countryCode})"
        )
        TelemetryRow(
            "Lat / Long",
            "%.5f, %.5f".format(report.geoLocation.latitude, report.geoLocation.longitude),
            isMono = true
        )

        OutlinedButton(
            onClick = onOpenMapTab,
            border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("open_map_from_card")
        ) {
            Icon(
                imageVector = Icons.Default.Map,
                contentDescription = null,
                tint = CyanAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("เปิดดูบนแผนที่พิกัด & เส้นทาง GIS", color = CyanAccent)
        }
    }
}

@Composable
private fun RpkiValidationCard(report: DiagnosticReport) {
    val (bgColor, fgColor, icon) = when (report.rpkiInfo.status) {
        RpkiStatus.VALID -> Triple(EmeraldBg, EmeraldValid, Icons.Default.VerifiedUser)
        RpkiStatus.INVALID -> Triple(CrimsonBg, CrimsonDanger, Icons.Default.WarningAmber)
        RpkiStatus.UNKNOWN -> Triple(AmberBg, AmberWarn, Icons.Default.Shield)
    }

    SectionCard(
        title = stringResource(R.string.section_rpki),
        subtitle = "ตรวจใบรับรองว่าผู้ประกาศเส้นทางนี้เป็นเจ้าของตัวจริงหรือไม่",
        icon = Icons.Default.VerifiedUser,
        accentColor = fgColor
    ) {
        Surface(
            color = bgColor,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, fgColor.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = report.rpkiInfo.status.labelTh,
                    tint = fgColor,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = report.rpkiInfo.status.labelTh,
                        style = MaterialTheme.typography.titleMedium,
                        color = fgColor
                    )
                    Text(
                        text = report.rpkiInfo.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            }
        }
        TelemetryRow("Origin ASN", report.rpkiInfo.originAsn, isMono = true)
        TelemetryRow("Prefix ที่ตรวจสอบ", report.rpkiInfo.roaPrefix.ifBlank { "-" }, isMono = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BgpStatsCard(
    report: DiagnosticReport,
    onPivotLookup: (String) -> Unit
) {
    CollapsibleSectionCard(
        title = stringResource(R.string.section_bgp),
        subtitle = "จำนวนชุด IP ที่ประกาศและเครือข่ายเพื่อนบ้าน (IPv4: ${report.bgpStats.announcedV4Count}, Peers: ${report.bgpStats.visiblePeersCount})",
        icon = Icons.Default.Hub,
        accentColor = CyanAccent,
        initiallyExpanded = false,
        testTag = "toggle_bgp_card"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatTile("IPv4 Prefixes", report.bgpStats.announcedV4Count.toString(), Modifier.weight(1f))
            StatTile("IPv6 Prefixes", report.bgpStats.announcedV6Count.toString(), Modifier.weight(1f))
            StatTile("RIS Peers", report.bgpStats.visiblePeersCount.toString(), Modifier.weight(1f))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatTile("Upstream", report.bgpStats.upstreamCount.toString(), Modifier.weight(1f))
            StatTile("Peers", report.bgpStats.peerCount.toString(), Modifier.weight(1f))
            StatTile("Downstream", report.bgpStats.downstreamCount.toString(), Modifier.weight(1f))
        }

        if (report.bgpStats.topPrefixes.isNotEmpty()) {
            Text(
                text = "Prefix ที่ประกาศ (ตัวอย่าง)",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                report.bgpStats.topPrefixes.take(6).forEach { prefix ->
                    Surface(
                        color = ElevatedSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Text(
                            text = prefix,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        if (report.bgpStats.neighbors.isNotEmpty()) {
            Text(
                text = "เครือข่ายเพื่อนบ้าน (แตะเพื่อสแกนต่อ)",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                report.bgpStats.neighbors.take(8).forEach { neighbor ->
                    val roleLabel = when (neighbor.type) {
                        "left" -> "UP"
                        "right" -> "DN"
                        else -> "PEER"
                    }
                    Surface(
                        color = ElevatedSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onPivotLookup(neighbor.asn) }
                    ) {
                        Text(
                            text = "${neighbor.asn} · $roleLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReputationCard(report: DiagnosticReport) {
    val riskColor = when (report.reputation.riskLevel) {
        RiskLevel.LOW -> EmeraldValid
        RiskLevel.MEDIUM -> AmberWarn
        RiskLevel.HIGH -> CrimsonDanger
        RiskLevel.UNKNOWN -> TextSecondary
    }

    val hasRiskFinding = report.reputation.riskLevel == RiskLevel.HIGH ||
        report.reputation.riskLevel == RiskLevel.MEDIUM ||
        report.reputation.vulns.isNotEmpty()

    CollapsibleSectionCard(
        title = stringResource(R.string.section_reputation),
        subtitle = "${report.reputation.riskLevel.labelTh} · พอร์ตเปิด ${report.reputation.openPorts.size} · ช่องโหว่ ${report.reputation.vulns.size}",
        icon = Icons.Default.Security,
        accentColor = riskColor,
        initiallyExpanded = hasRiskFinding,
        testTag = "toggle_reputation_card"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ระดับความเสี่ยง", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Surface(
                color = riskColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, riskColor.copy(alpha = 0.5f))
            ) {
                Text(
                    text = report.reputation.riskLevel.labelTh,
                    style = MaterialTheme.typography.labelLarge,
                    color = riskColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        if (report.reputation.openPorts.isNotEmpty()) {
            Text("พอร์ตที่เปิด (Open Ports)", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                report.reputation.openPorts.forEach { port ->
                    Surface(
                        color = ElevatedSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderBright)
                    ) {
                        Text(
                            text = "TCP/$port",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        } else {
            Text(
                text = "ไม่พบพอร์ตเปิดหรือประวัติภัยคุกคามใน Shodan InternetDB",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        if (report.reputation.vulns.isNotEmpty()) {
            Text("ช่องโหว่ที่พบ (CVEs)", style = MaterialTheme.typography.labelLarge, color = CrimsonDanger)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                report.reputation.vulns.take(8).forEach { cve ->
                    Surface(
                        color = CrimsonBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = cve,
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonDanger,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        if (report.reputation.hostnames.isNotEmpty()) {
            TelemetryRow("Reverse DNS / Hostnames", report.reputation.hostnames.take(3).joinToString(", "), isMono = true)
        }
    }
}

@Composable
private fun AsPathCard(report: DiagnosticReport, onPivotLookup: (String) -> Unit) {
    CollapsibleSectionCard(
        title = stringResource(R.string.section_as_path),
        subtitle = "เส้นทางเชื่อมต่อ ${report.pathHops.size} จุด (แตะเพื่อดูลำดับ Hop)",
        icon = Icons.Default.Route,
        accentColor = CyanAccent,
        initiallyExpanded = false,
        testTag = "toggle_as_path_card"
    ) {
        report.pathHops.forEachIndexed { idx, hop ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = hop.ipOrAsn.startsWith("AS")) {
                        onPivotLookup(hop.ipOrAsn)
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            if (idx == report.pathHops.lastIndex) EmeraldBg else ElevatedSurface
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${hop.hopNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (idx == report.pathHops.lastIndex) EmeraldValid else CyanAccent
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${hop.label} (${hop.ipOrAsn})",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "${hop.organization} · พิกัด %.2f, %.2f".format(hop.latitude, hop.longitude),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Text(
                    text = "~${hop.estimatedRttMs} ms",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanAccent
                )
            }
        }
    }
}

@Composable
private fun DnsRecordsCard(report: DiagnosticReport) {
    CollapsibleSectionCard(
        title = stringResource(R.string.section_dns),
        subtitle = "พบข้อมูลระเบียน DNS จำนวน ${report.dnsRecords.size} รายการ",
        icon = Icons.Default.Dns,
        accentColor = IndigoAi,
        initiallyExpanded = false,
        testTag = "toggle_dns_card"
    ) {
        report.dnsRecords.take(8).forEach { rec ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = IndigoBg,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = rec.type,
                        style = MaterialTheme.typography.labelSmall,
                        color = IndigoAi,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = rec.value,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "TTL ${rec.ttl}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    accentColor: Color,
    content: @Composable () -> Unit
) {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun TelemetryRow(label: String, value: String, isMono: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = if (isMono) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = ElevatedSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                color = CyanAccent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyDiagnosticCard() {
    Surface(
        color = MidnightPanel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = CyanAccent,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "พร้อมสำหรับการวิเคราะห์เครือข่าย",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = "กรอก IP, โดเมน หรือ ASN ด้านบนเพื่อดูข้อมูล RPKI, BGP และพิกัดแผนที่",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    }
}
