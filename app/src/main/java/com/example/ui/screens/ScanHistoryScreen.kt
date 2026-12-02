package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.model.RpkiStatus
import com.example.data.model.SavedScanRecord
import com.example.data.model.UiState
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderBright
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonBg
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldValid
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DiagnosticViewModel
import com.google.firebase.auth.FirebaseUser

@Composable
fun ScanHistoryScreen(
    diagnosticViewModel: DiagnosticViewModel,
    currentUser: FirebaseUser?,
    onAuthSuccess: () -> Unit,
    onOpenRecord: (SavedScanRecord) -> Unit,
    onReScanTarget: (String) -> Unit,
    onBackToDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToDashboard)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val historyState by diagnosticViewModel.historyState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (currentUser == null) {
            item {
                CloudSignInCard(
                    credentialManager = credentialManager,
                    onAuthSuccess = onAuthSuccess
                )
            }
        } else {
            // Account & Sign Out Card
            item {
                Surface(
                    color = MidnightPanel,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val isAdmin = currentUser.email.equals("gtsinfx@gmail.com", ignoreCase = true)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = currentUser.displayName ?: "ผู้ใช้งาน Google",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isAdmin) {
                                    Surface(
                                        color = CyanAccent.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = "ADMIN",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanAccent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = currentUser.email ?: currentUser.uid,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            },
                            border = BorderStroke(1.dp, BorderBright),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = CrimsonDanger,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.auth_sign_out),
                                color = CrimsonDanger
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
            }

            when (val state = historyState) {
                is UiState.Loading -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = CyanAccent)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Surface(
                            color = CrimsonBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val sorted = state.data.sortedByDescending { it.pinned }
                    if (sorted.isEmpty()) {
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
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        tint = CyanAccent,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.history_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        items(sorted, key = { it.id }) { record ->
                            SavedScanCard(
                                record = record,
                                onOpen = { onOpenRecord(record) },
                                onReScan = { onReScanTarget(record.target) },
                                onTogglePin = {
                                    diagnosticViewModel.togglePinned(record.id, !record.pinned)
                                },
                                onDelete = {
                                    diagnosticViewModel.deleteScan(record.id)
                                }
                            )
                        }
                    }
                }
                is UiState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun CloudSignInCard(
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Surface(
        color = MidnightPanel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BorderBright),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudSync,
                    contentDescription = stringResource(R.string.history_title),
                    tint = CyanAccent,
                    modifier = Modifier.size(30.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "ตัวสแกน ASN/RPKI/BGP, แผนที่ และผู้ช่วยเสียง AI ใช้งานได้ทันทีโดยไม่ต้องล็อกอิน",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldValid
                    )
                }
            }

            Text(
                text = "หากต้องการบันทึกผลและซิงค์ประวัติการวิเคราะห์ข้ามอุปกรณ์บนคลาวด์ (Firestore) กรุณาเข้าสู่ระบบด้วยบัญชี Google ด้านล่าง",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            if (errorMessage != null) {
                Surface(
                    color = CrimsonBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    errorMessage = null
                    isLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMessage = msg
                        },
                        scope = scope,
                        onAuthCancelled = {
                            isLoading = false
                        }
                    )
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanAccent,
                    contentColor = OnCyan
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("login_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = OnCyan,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = stringResource(R.string.auth_sign_in_google),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedScanCard(
    record: SavedScanRecord,
    onOpen: () -> Unit,
    onReScan: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val rpki = RpkiStatus.fromRaw(record.rpkiStatus)
    val rpkiColor = when (rpki) {
        RpkiStatus.VALID -> EmeraldValid
        RpkiStatus.INVALID -> CrimsonDanger
        RpkiStatus.UNKNOWN -> AmberWarn
    }

    Surface(
        color = MidnightPanel,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (record.pinned) CyanAccent.copy(alpha = 0.5f) else BorderHairline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .testTag("history_item_${record.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.target,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                        color = CyanAccent
                    )
                    Text(
                        text = "${record.asn} · ${record.organization}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (record.pinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "ปักหมุด",
                            tint = if (record.pinned) CyanAccent else TextSecondary
                        )
                    }
                    IconButton(
                        onClick = onReScan,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "สแกนซ้ำ",
                            tint = EmeraldValid
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "ลบประวัติ",
                            tint = CrimsonDanger
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = ElevatedSurface,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = rpki.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = rpkiColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = "${record.city}, ${record.countryCode} · v4:${record.announcedV4} v6:${record.announcedV6}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}
