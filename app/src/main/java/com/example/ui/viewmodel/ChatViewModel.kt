package com.example.ui.viewmodel

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiLogicRepository
import com.example.data.model.AssistantFunction
import com.example.data.model.ChatAttachment
import com.example.data.model.ChatMessage
import com.example.data.model.DiagnosticReport
import com.example.data.model.OfficerQuickPrompt
import com.example.data.model.SavedScanRecord
import com.example.data.model.UiState
import com.example.data.model.extractCandidateTarget
import com.example.data.model.savedRecordToDiagnosticReport
import com.example.data.repository.FirestoreScanRepository
import com.example.data.repository.NetworkReconRepository
import com.example.settings.AiSettings
import com.example.settings.AiSettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val TAG = "ChatVM"
private const val MAX_ATTACHMENT_BYTES = 15L * 1024L * 1024L // Keep safely under 20MB inline limit

class ChatViewModel(
    private val reconRepository: NetworkReconRepository,
    private val aiRepository: AiLogicRepository,
    private val settingsRepository: AiSettingsRepository,
    private val firestoreRepository: FirestoreScanRepository
) : ViewModel() {

    val aiSettings: StateFlow<AiSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AiSettings()
    )

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _selectedFunction = MutableStateFlow(AssistantFunction.GENERAL_CHAT)
    val selectedFunction: StateFlow<AssistantFunction> = _selectedFunction.asStateFlow()

    private val _pendingAttachments = MutableStateFlow<List<ChatAttachment>>(emptyList())
    val pendingAttachments: StateFlow<List<ChatAttachment>> = _pendingAttachments.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _attachmentError = MutableStateFlow<String?>(null)
    val attachmentError: StateFlow<String?> = _attachmentError.asStateFlow()

    private val _latestReport = MutableStateFlow<DiagnosticReport?>(null)
    val latestReport: StateFlow<DiagnosticReport?> = _latestReport.asStateFlow()

    private val _saveMessageIds = MutableStateFlow<Map<Long, UiState<String>>>(emptyMap())
    val saveMessageIds: StateFlow<Map<Long, UiState<String>>> = _saveMessageIds.asStateFlow()

    fun updateInputText(text: String) {
        _inputText.value = text
    }

    fun selectFunction(function: AssistantFunction) {
        _selectedFunction.value = function
    }

    fun clearAttachmentError() {
        _attachmentError.value = null
    }

    fun removeAttachment(id: String) {
        _pendingAttachments.update { list -> list.filterNot { it.id == id } }
    }

    fun startNewChat() {
        _messages.value = emptyList()
        _inputText.value = ""
        _pendingAttachments.value = emptyList()
        _attachmentError.value = null
        _saveMessageIds.value = emptyMap()
    }

    fun saveSettings(settings: AiSettings, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            settingsRepository.saveSettings(settings)
            onDone()
        }
    }

    fun clearApiKey() {
        viewModelScope.launch {
            settingsRepository.clearCustomApiKey()
        }
    }

    fun attachUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _attachmentError.value = null
            try {
                val attachment = withContext(Dispatchers.IO) {
                    readAttachment(contentResolver, uri)
                }
                _pendingAttachments.update { existing ->
                    (existing + attachment).takeLast(5)
                }
                if (attachment.isImage || attachment.mimeType.contains("pdf", true) || attachment.extractedText != null) {
                    if (_selectedFunction.value == AssistantFunction.GENERAL_CHAT && _inputText.value.isBlank()) {
                        _selectedFunction.value = AssistantFunction.FILE_SUMMARY
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to attach URI $uri", e)
                _attachmentError.value = e.localizedMessage ?: "ไม่สามารถอ่านไฟล์ที่เลือกได้"
            }
        }
    }

    fun runQuickPrompt(quickPrompt: OfficerQuickPrompt) {
        _selectedFunction.value = quickPrompt.function
        val existing = _inputText.value.trim()
        val existingTarget = extractCandidateTarget(existing)
        val finalPrompt = when {
            quickPrompt.id == "check_link_template" && existingTarget != null ->
                "ช่วยตรวจสอบ $existingTarget และสรุปผลให้เจ้าหน้าที่"
            else -> quickPrompt.promptText
        }
        _inputText.value = finalPrompt
        if (quickPrompt.autoSend) {
            sendMessage(promptOverride = finalPrompt)
        }
    }

    fun sendMessage(promptOverride: String? = null) {
        if (_isSending.value) return
        val rawPrompt = (promptOverride ?: _inputText.value).trim()
        val attachments = _pendingAttachments.value
        if (rawPrompt.isBlank() && attachments.isEmpty()) return

        val function = _selectedFunction.value
        val settings = aiSettings.value
        val modelLabel = settings.effectiveDisplayLabel()
        val historySnapshot = _messages.value

        val userMessage = ChatMessage(
            isUser = true,
            text = rawPrompt.ifBlank { "แนบไฟล์ ${attachments.size} รายการเพื่อวิเคราะห์" },
            functionUsed = function,
            attachments = attachments
        )
        val assistantMsgId = System.nanoTime()
        val placeholderAssistant = ChatMessage(
            id = assistantMsgId,
            isUser = false,
            text = "",
            functionUsed = function,
            modelLabel = modelLabel,
            isStreaming = true
        )

        _inputText.value = ""
        _pendingAttachments.value = emptyList()
        _attachmentError.value = null
        _messages.update { it + userMessage + placeholderAssistant }
        _isSending.value = true

        viewModelScope.launch {
            var attachedReport: DiagnosticReport? = null
            try {
                val candidateTarget = extractCandidateTarget(rawPrompt)
                val shouldRunRecon = candidateTarget != null && (
                    function == AssistantFunction.LINK_IP_CHECK ||
                        function == AssistantFunction.GEO_MAP_ANALYSIS ||
                        function == AssistantFunction.GENERAL_CHAT
                    )

                if (shouldRunRecon && candidateTarget != null) {
                    val reconResult = reconRepository.diagnose(candidateTarget)
                    reconResult.onSuccess { report ->
                        attachedReport = report
                        _latestReport.value = report
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(diagnosticReport = report)
                        }
                    }.onFailure { err ->
                        Log.w(TAG, "Link/IP scan skipped or failed for $candidateTarget", err)
                    }
                }

                val contextForAi = attachedReport ?: _latestReport.value?.takeIf {
                    function == AssistantFunction.GEO_MAP_ANALYSIS ||
                        rawPrompt.contains("รายงาน", true) ||
                        rawPrompt.contains("ล่าสุด", true)
                }

                val accumulated = StringBuilder()
                withTimeout(60_000L) {
                    aiRepository.streamAssistantChat(
                        promptText = rawPrompt,
                        function = function,
                        settings = settings,
                        attachments = attachments,
                        reportContext = contextForAi,
                        recentHistory = historySnapshot
                    ).collect { chunk ->
                        accumulated.append(chunk)
                        updateAssistantMessage(assistantMsgId) {
                            it.copy(
                                text = accumulated.toString(),
                                isStreaming = true
                            )
                        }
                    }
                }

                val finalText = accumulated.toString().trim()
                if (finalText.isNotBlank()) {
                    updateAssistantMessage(assistantMsgId) {
                        it.copy(text = finalText, isStreaming = false)
                    }
                } else if (attachedReport != null) {
                    updateAssistantMessage(assistantMsgId) {
                        it.copy(
                            text = "สแกนข้อมูลเครือข่ายเรียบร้อยแล้ว ดูสรุปสถานะสำหรับเจ้าหน้าที่ในการ์ดด้านบนได้เลยครับ",
                            isStreaming = false
                        )
                    }
                } else {
                    updateAssistantMessage(assistantMsgId) {
                        it.copy(
                            isStreaming = false,
                            errorMessage = "โมเดลไม่ได้ส่งข้อความตอบกลับ กรุณาลองใหม่อีกครั้ง"
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat AI request timed out", e)
                updateAssistantMessage(assistantMsgId) {
                    it.copy(
                        isStreaming = false,
                        errorMessage = "การเชื่อมต่อ AI หมดเวลา (60 วินาที) กรุณาลองใหม่อีกครั้ง"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat AI generation failed", e)
                updateAssistantMessage(assistantMsgId) {
                    it.copy(
                        isStreaming = false,
                        errorMessage = e.localizedMessage ?: "ไม่สามารถเชื่อมต่อ AI ได้ กรุณาตรวจสอบการตั้งค่า"
                    )
                }
            } finally {
                _isSending.value = false
            }
        }
    }

    fun openSavedScanInChat(record: SavedScanRecord) {
        val report = savedRecordToDiagnosticReport(record)
        _latestReport.value = report
        val assistantMsg = ChatMessage(
            isUser = false,
            text = record.aiSummary?.takeIf { it.isNotBlank() }
                ?: "เปิดข้อมูลประวัติของ ${record.target} (${record.asn}) เรียบร้อย สามารถพิมพ์ถามต่อหรือดูแผนที่เส้นทางได้เลยครับ",
            functionUsed = AssistantFunction.LINK_IP_CHECK,
            modelLabel = "ประวัติคลาวด์",
            diagnosticReport = report,
            isStreaming = false
        )
        _messages.update { it + assistantMsg }
    }

    fun saveReportToCloud(
        messageId: Long,
        report: DiagnosticReport,
        aiSummary: String?,
        userId: String?,
        onRequireSignIn: () -> Unit
    ) {
        if (userId.isNullOrBlank()) {
            onRequireSignIn()
            return
        }
        viewModelScope.launch {
            _saveMessageIds.update { it + (messageId to UiState.Loading) }
            val result = firestoreRepository.saveScan(report, aiSummary)
            result.fold(
                onSuccess = { docId ->
                    _saveMessageIds.update { it + (messageId to UiState.Success(docId)) }
                },
                onFailure = { err ->
                    _saveMessageIds.update {
                        it + (messageId to UiState.Error(err.localizedMessage ?: "บันทึกไม่สำเร็จ"))
                    }
                }
            )
        }
    }

    private fun updateAssistantMessage(id: Long, transform: (ChatMessage) -> ChatMessage) {
        _messages.update { list ->
            list.map { msg -> if (msg.id == id) transform(msg) else msg }
        }
    }

    private fun readAttachment(contentResolver: ContentResolver, uri: Uri): ChatAttachment {
        var displayName = "ไฟล์แนบ"
        var declaredSize = -1L
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx).orEmpty().ifBlank { displayName }
                if (sizeIdx >= 0) declaredSize = cursor.getLong(sizeIdx)
            }
        }
        if (declaredSize > MAX_ATTACHMENT_BYTES) {
            throw IllegalArgumentException("ไฟล์ \"$displayName\" มีขนาดใหญ่เกิน 15 MB")
        }

        val mimeType = contentResolver.getType(uri).orEmpty().ifBlank {
            when {
                displayName.endsWith(".pdf", true) -> "application/pdf"
                displayName.endsWith(".png", true) -> "image/png"
                displayName.endsWith(".jpg", true) || displayName.endsWith(".jpeg", true) -> "image/jpeg"
                displayName.endsWith(".txt", true) || displayName.endsWith(".log", true) -> "text/plain"
                displayName.endsWith(".csv", true) -> "text/csv"
                displayName.endsWith(".json", true) -> "application/json"
                else -> "application/octet-stream"
            }
        }

        val bytes = contentResolver.openInputStream(uri)?.use { stream ->
            val data = stream.readBytes()
            if (data.size > MAX_ATTACHMENT_BYTES) {
                throw IllegalArgumentException("ไฟล์ \"$displayName\" มีขนาดใหญ่เกิน 15 MB")
            }
            data
        } ?: throw IllegalStateException("ไม่สามารถเปิดอ่านไฟล์ \"$displayName\" ได้")

        val isTextLike = mimeType.startsWith("text/", ignoreCase = true) ||
            mimeType.contains("json", ignoreCase = true) ||
            mimeType.contains("csv", ignoreCase = true) ||
            mimeType.contains("xml", ignoreCase = true) ||
            displayName.endsWith(".log", true) ||
            displayName.endsWith(".txt", true)

        val extractedText = if (isTextLike && bytes.isNotEmpty()) {
            bytes.decodeToString().take(16_000)
        } else {
            null
        }

        return ChatAttachment(
            id = UUID.randomUUID().toString(),
            displayName = displayName,
            mimeType = mimeType,
            sizeBytes = bytes.size.toLong(),
            bytes = bytes,
            extractedText = extractedText
        )
    }
}
