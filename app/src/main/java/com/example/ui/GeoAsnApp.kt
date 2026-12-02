package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ai.AiLogicRepository
import com.example.ai.AudioCaptureHelper
import com.example.data.model.AssistantFunction
import com.example.data.model.DiagnosticReport
import com.example.data.repository.FirestoreScanRepository
import com.example.data.repository.NetworkReconRepository
import com.example.settings.AiSettingsRepository
import com.example.ui.components.ChatDrawerContent
import com.example.ui.components.OfficerHelpBottomSheet
import com.example.ui.screens.AiSettingsBottomSheet
import com.example.ui.screens.GeminiChatScreen
import com.example.ui.screens.GeoMapPathScreen
import com.example.ui.screens.VoiceReconScreen
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.DiagnosticViewModel
import com.example.ui.viewmodel.VoiceAiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@Composable
fun GeoAsnApp(auth: FirebaseAuth = Firebase.auth) {
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    GeoAsnShell(
        currentUser = currentUser,
        onAuthSuccess = { currentUser = auth.currentUser }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GeoAsnShell(
    currentUser: FirebaseUser?,
    onAuthSuccess: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val diagnosticViewModel: DiagnosticViewModel = viewModel(
        key = "geoasn_diagnostic",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                DiagnosticViewModel(
                    reconRepository = NetworkReconRepository(),
                    firestoreRepository = FirestoreScanRepository(db),
                    aiRepository = AiLogicRepository(),
                    initialUserId = currentUser?.uid
                )
            }
        }
    )

    val chatViewModel: ChatViewModel = viewModel(
        key = "geoasn_chat",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ChatViewModel(
                    reconRepository = NetworkReconRepository(),
                    aiRepository = AiLogicRepository(),
                    settingsRepository = AiSettingsRepository(app.applicationContext),
                    firestoreRepository = FirestoreScanRepository(db)
                )
            }
        }
    )

    val voiceAiViewModel: VoiceAiViewModel = viewModel(
        key = "geoasn_voice",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                VoiceAiViewModel(
                    aiRepository = AiLogicRepository(),
                    audioHelper = AudioCaptureHelper(app.applicationContext)
                )
            }
        }
    )

    LaunchedEffect(currentUser?.uid) {
        diagnosticViewModel.updateAuthUser(currentUser?.uid)
    }

    val historyState by diagnosticViewModel.historyState.collectAsStateWithLifecycle()
    val aiSettings by chatViewModel.aiSettings.collectAsStateWithLifecycle()

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showHelpSheet by remember { mutableStateOf(false) }
    var showLiveVoiceSheet by remember { mutableStateOf(false) }
    var activeMapReport by remember { mutableStateOf<DiagnosticReport?>(null) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ChatDrawerContent(
                currentUser = currentUser,
                activeModelLabel = aiSettings.effectiveDisplayLabel(),
                historyState = historyState,
                onNewChat = {
                    chatViewModel.startNewChat()
                    scope.launch { drawerState.close() }
                },
                onOpenSettings = {
                    scope.launch { drawerState.close() }
                    showSettingsSheet = true
                },
                onOpenLiveVoice = {
                    scope.launch { drawerState.close() }
                    showLiveVoiceSheet = true
                },
                onOpenHelp = {
                    scope.launch { drawerState.close() }
                    showHelpSheet = true
                },
                onAuthSuccess = onAuthSuccess,
                onOpenSavedRecord = { record ->
                    chatViewModel.openSavedScanInChat(record)
                    scope.launch { drawerState.close() }
                },
                onDeleteSavedRecord = { scanId ->
                    diagnosticViewModel.deleteScan(scanId)
                }
            )
        }
    ) {
        GeminiChatScreen(
            chatViewModel = chatViewModel,
            diagnosticViewModel = diagnosticViewModel,
            voiceAiViewModel = voiceAiViewModel,
            currentUserId = currentUser?.uid,
            onOpenDrawer = { scope.launch { drawerState.open() } },
            onOpenSettings = { showSettingsSheet = true },
            onOpenMapForReport = { report ->
                diagnosticViewModel.showReport(report)
                activeMapReport = report
            },
            onOpenLiveVoice = { showLiveVoiceSheet = true },
            onRequireSignIn = { scope.launch { drawerState.open() } },
            modifier = Modifier.fillMaxSize()
        )
    }

    if (showSettingsSheet) {
        AiSettingsBottomSheet(
            currentSettings = aiSettings,
            onSave = { updated ->
                chatViewModel.saveSettings(updated) {
                    showSettingsSheet = false
                }
            },
            onClearKey = { chatViewModel.clearApiKey() },
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showHelpSheet) {
        OfficerHelpBottomSheet(onDismiss = { showHelpSheet = false })
    }

    if (activeMapReport != null) {
        val mapSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeMapReport = null },
            sheetState = mapSheetState,
            containerColor = MidnightPanel,
            contentColor = TextPrimary
        ) {
            Box(modifier = Modifier.fillMaxHeight(0.88f)) {
                GeoMapPathScreen(
                    diagnosticViewModel = diagnosticViewModel,
                    onBackToDashboard = { activeMapReport = null }
                )
            }
        }
    }

    if (showLiveVoiceSheet) {
        val voiceSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLiveVoiceSheet = false },
            sheetState = voiceSheetState,
            containerColor = MidnightPanel,
            contentColor = TextPrimary
        ) {
            Box(modifier = Modifier.fillMaxHeight(0.86f)) {
                VoiceReconScreen(
                    diagnosticViewModel = diagnosticViewModel,
                    voiceAiViewModel = voiceAiViewModel,
                    onRunQueryFromTranscript = { query ->
                        showLiveVoiceSheet = false
                        chatViewModel.selectFunction(AssistantFunction.LINK_IP_CHECK)
                        chatViewModel.sendMessage(promptOverride = query)
                    },
                    onBackToDashboard = { showLiveVoiceSheet = false }
                )
            }
        }
    }
}
