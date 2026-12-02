package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.model.RpkiStatus
import com.example.data.model.SavedScanRecord
import com.example.data.model.UiState
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonBg
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.CyanMuted
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldValid
import com.example.ui.theme.IndigoAi
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OnCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.auth.FirebaseUser

@Composable
fun ChatDrawerContent(
    currentUser: FirebaseUser?,
    activeModelLabel: String,
    historyState: UiState<List<SavedScanRecord>>,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLiveVoice: () -> Unit,
    onOpenHelp: () -> Unit,
    onAuthSuccess: () -> Unit,
    onOpenSavedRecord: (SavedScanRecord) -> Unit,
    onDeleteSavedRecord: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    ModalDrawerSheet(
        drawerContainerColor = MidnightPanel,
        drawerContentColor = TextPrimary,
        modifier = Modifier.width(310.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Brand + New Chat button
            Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Text(
                    text = "โมเดล: $activeModelLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = CyanAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onNewChat,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanMuted,
                    contentColor = CyanAccent
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("drawer_new_chat")
            ) {
                Icon(Icons.Default.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.chat_new_session),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }

            HorizontalDivider(color = BorderHairline)

            NavigationDrawerItem(
                label = { Text(stringResource(R.string.chat_open_settings)) },
                icon = { Icon(Icons.Default.Settings, contentDescription = null, tint = CyanAccent) },
                selected = false,
                onClick = onOpenSettings,
                colors = NavigationDrawerItemDefaults.colors(
                    unselectedContainerColor = MidnightPanel,
                    unselectedTextColor = TextPrimary
                ),
                modifier = Modifier.testTag("drawer_settings")
            )

            NavigationDrawerItem(
                label = { Text(stringResource(R.string.chat_open_live_voice)) },
                icon = { Icon(Icons.Default.GraphicEq, contentDescription = null, tint = IndigoAi) },
                selected = false,
                onClick = onOpenLiveVoice,
                colors = NavigationDrawerItemDefaults.colors(
                    unselectedContainerColor = MidnightPanel,
                    unselectedTextColor = TextPrimary
                ),
                modifier = Modifier.testTag("drawer_live_voice")
            )

            NavigationDrawerItem(
                label = { Text("คู่มือเจ้าหน้าที่และคำศัพท์") },
                icon = { Icon(Icons.Default.HelpOutline, contentDescription = null, tint = EmeraldValid) },
                selected = false,
                onClick = onOpenHelp,
                colors = NavigationDrawerItemDefaults.colors(
                    unselectedContainerColor = MidnightPanel,
                    unselectedTextColor = TextPrimary
                ),
                modifier = Modifier.testTag("drawer_help")
            )

            HorizontalDivider(color = BorderHairline)

            // Account & Cloud History Section
            if (currentUser == null) {
                Surface(
                    color = ElevatedSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CloudSync, contentDescription = null, tint = CyanAccent)
                            Text(
                                text = "ซิงค์ประวัติบนคลาวด์",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "เข้าสู่ระบบ Google เพื่อบันทึกและเรียกดูประวัติการสแกนย้อนหลัง",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        if (authError != null) {
                            Surface(
                                color = CrimsonBg,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = authError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonDanger,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                        Button(
                            onClick = {
                                authError = null
                                isSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isSigningIn = false
                                        authError = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = { isSigningIn = false }
                                )
                            },
                            enabled = !isSigningIn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanAccent,
                                contentColor = OnCyan
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("drawer_login_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = OnCyan,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(stringResource(R.string.auth_sign_in_google))
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = ElevatedSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val isAdmin = currentUser.email.equals("gtsinfx@gmail.com", ignoreCase = true)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = currentUser.displayName ?: "ผู้ใช้งาน",
                                    style = MaterialTheme.typography.titleSmall,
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
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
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
                        IconButton(
                            onClick = { signOut(credentialManager = credentialManager, scope = scope) },
                            modifier = Modifier.testTag("drawer_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.auth_sign_out),
                                tint = CrimsonDanger
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (historyState) {
                        is UiState.Loading -> {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = CyanAccent,
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                        }
                        is UiState.Error -> {
                            item {
                                Text(
                                    text = historyState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonDanger,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                        is UiState.Success -> {
                            val sorted = historyState.data.sortedByDescending { it.pinned }
                            if (sorted.isEmpty()) {
                                item {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = null,
                                            tint = TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.history_empty),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            } else {
                                items(sorted, key = { it.id }) { record ->
                                    val rpkiColor = when (RpkiStatus.fromRaw(record.rpkiStatus)) {
                                        RpkiStatus.VALID -> EmeraldValid
                                        RpkiStatus.INVALID -> CrimsonDanger
                                        RpkiStatus.UNKNOWN -> AmberWarn
                                    }
                                    Surface(
                                        color = ElevatedSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, BorderHairline),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenSavedRecord(record) }
                                            .testTag("drawer_history_${record.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (record.pinned) {
                                                        Icon(
                                                            imageVector = Icons.Default.Bookmark,
                                                            contentDescription = null,
                                                            tint = CyanAccent,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = record.target,
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontFamily = MonoFontFamily
                                                        ),
                                                        color = CyanAccent,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = "${record.asn} · ${record.rpkiStatus}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = rpkiColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDeleteSavedRecord(record.id) },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "ลบประวัติ",
                                                    tint = CrimsonDanger,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        is UiState.Idle -> Unit
                    }
                }
            }
        }
    }
}
