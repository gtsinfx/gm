package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DiagnosticReport
import com.example.data.model.OfficerVerdict
import com.example.data.model.UiState
import com.example.data.model.buildOfficerSummary
import com.example.data.model.formatShareableOfficerReport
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
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun OfficerVerdictCard(
    report: DiagnosticReport,
    briefingState: UiState<String>,
    onRequestAiBriefing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = remember(report) { buildOfficerSummary(report) }
    val clipboard = LocalClipboardManager.current
    var copied by remember(report.targetInput, report.scannedAtMillis) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2500L)
            copied = false
        }
    }

    val (bgColor, accentColor, statusIcon) = when (summary.verdict) {
        OfficerVerdict.SAFE -> Triple(EmeraldBg, EmeraldValid, Icons.Default.CheckCircle)
        OfficerVerdict.CAUTION -> Triple(AmberBg, AmberWarn, Icons.Default.Info)
        OfficerVerdict.ALERT -> Triple(CrimsonBg, CrimsonDanger, Icons.Default.WarningAmber)
    }

    Surface(
        color = MidnightPanel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("officer_verdict_card")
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
                Text(
                    text = stringResource(R.string.officer_verdict_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Surface(
                    color = bgColor,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = summary.verdict.badgeTh,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = summary.verdict.badgeTh,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accentColor
                        )
                    }
                }
            }

            Surface(
                color = bgColor,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = summary.headline,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                    Text(
                        text = summary.detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    HorizontalDivider(
                        color = accentColor.copy(alpha = 0.25f),
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                    Text(
                        text = "แนวทางปฏิบัติ: ${summary.recommendedAction}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val aiText = (briefingState as? UiState.Success)?.data
                        clipboard.setText(
                            AnnotatedString(formatShareableOfficerReport(report, summary, aiText))
                        )
                        copied = true
                    },
                    border = BorderStroke(1.dp, if (copied) EmeraldValid else BorderBright),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_report_button")
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = if (copied) EmeraldValid else CyanAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (copied) {
                            stringResource(R.string.officer_copied_report)
                        } else {
                            stringResource(R.string.officer_copy_report)
                        },
                        color = if (copied) EmeraldValid else TextPrimary,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = onRequestAiBriefing,
                    enabled = briefingState !is UiState.Loading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IndigoAi,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("officer_ai_briefing_button")
                ) {
                    if (briefingState is UiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("กำลังสรุป...", maxLines = 1)
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.officer_ai_advice),
                            maxLines = 1
                        )
                    }
                }
            }

            when (briefingState) {
                is UiState.Success -> {
                    Surface(
                        color = IndigoBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, IndigoAi.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "คำแนะนำสำหรับเจ้าหน้าที่ (Gemini AI)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = IndigoAi
                            )
                            Text(
                                text = briefingState.data,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
                is UiState.Error -> {
                    Surface(
                        color = CrimsonBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = briefingState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
fun CollapsibleSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    initiallyExpanded: Boolean = false,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember(testTag, initiallyExpanded) { mutableStateOf(initiallyExpanded) }

    Surface(
        color = MidnightPanel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { expanded = !expanded }
                    .padding(16.dp)
                    .testTag(testTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "ซ่อนรายละเอียด" else "ดูรายละเอียด",
                    tint = TextSecondary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = BorderHairline)
                    content()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficerHelpBottomSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MidnightPanel,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.HelpOutline,
                    contentDescription = null,
                    tint = CyanAccent,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = "คู่มือใช้งานสำหรับเจ้าหน้าที่ (GeoASN)",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "สรุปวิธีใช้งานหน้าจอแชทเดียวและคำศัพท์สำคัญ",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            HorizontalDivider(color = BorderHairline)

            HelpGuideSection(
                title = "ขั้นตอนใช้งานด่วน 3 ขั้น",
                items = listOf(
                    "1. พิมพ์คำถาม วางลิงก์ (URL/IP/โดเมน) กด '+' แนบไฟล์ หรือกดไมค์พูดในช่องแคปซูล",
                    "2. แตะปุ่มดรอปดาวน์เพื่อเลือกฟังก์ชัน (เช่น ตรวจลิงก์ & IP, สรุปไฟล์) หรือกดคำถามด่วนที่มีให้",
                    "3. กด 'คัดลอกรายงาน' จากการ์ดผลตรวจ หรือกด 'ดูแผนที่เส้นทาง' เพื่อตรวจสอบบน OpenStreetMap"
                )
            )

            HelpGuideSection(
                title = "เมนูสำคัญในหน้าจอแชท",
                items = listOf(
                    "• ปุ่มมุมซ้ายบน (☰): เปิดแถบประวัติคลาวด์ บัญชี Google สนทนาเสียงสด และคู่มือนี้",
                    "• ปุ่ม + มุมขวาบน: เริ่มห้องแชทใหม่ที่สะอาดตาได้ทันที",
                    "• ปุ่มฟันเฟือง (⚙): เลือกโมเดล AI (Gemini ในตัวฟรี หรือใส่ API Key ผู้ให้บริการอื่นเอง)",
                    "• ปุ่ม + ในช่องพิมพ์: แนบรูปภาพ เอกสาร PDF หรือไฟล์ Log/TXT/CSV ได้ทันที"
                )
            )

            HelpGuideSection(
                title = "คำอธิบายศัพท์เทคนิคแบบเข้าใจง่าย",
                items = listOf(
                    "• ASN (Autonomous System Number): รหัสประจำตัวของผู้ให้บริการอินเทอร์เน็ตหรือองค์กรเจ้าของ IP",
                    "• RPKI (VALID / INVALID / UNKNOWN): ใบรับรองว่า IP นี้ถูกประกาศจากเจ้าของจริงหรือไม่ (หากขึ้น INVALID แปลว่าอาจมีการสวมรอยเส้นทาง)",
                    "• พอร์ตเปิด (Open Ports): ช่องทางที่เซิร์ฟเวอร์เปิดรับการเชื่อมต่อจากภายนอก (เช่น พอร์ต 80/443 คือเว็บปกติ)",
                    "• ช่องโหว่ CVE: รหัสจุดอ่อนด้านความปลอดภัยที่พบในระบบสาธารณะ หากมีรายการควรแจ้งทีม IT ตรวจสอบ",
                    "• BGP & AS-Path: เส้นทางเครือข่ายที่ข้อมูลวิ่งผ่านจากต้นทางไปยังปลายทาง"
                )
            )

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanAccent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("close_help_sheet_button")
            ) {
                Text("เข้าใจแล้ว ปิดคู่มือ")
            }
        }
    }
}

@Composable
private fun HelpGuideSection(title: String, items: List<String>) {
    Surface(
        color = ElevatedSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = CyanAccent
            )
            items.forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
        }
    }
}
