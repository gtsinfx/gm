package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiLogicRepository
import com.example.ai.AudioCaptureHelper
import com.example.data.model.DiagnosticReport
import com.example.data.model.UiState
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "VoiceAiVM"

enum class LiveStatus(val labelTh: String) {
    IDLE("พร้อมเชื่อมต่อ"),
    CONNECTING("กำลังเชื่อมต่อ Gemini Live..."),
    ACTIVE("กำลังสนทนาเสียงสด (กำลังฟัง)"),
    ERROR("การเชื่อมต่อขัดข้อง")
}

data class VoiceMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String
)

class VoiceAiViewModel(
    private val aiRepository: AiLogicRepository,
    private val audioHelper: AudioCaptureHelper
) : ViewModel() {

    private val _isRecordingDictation = MutableStateFlow(false)
    val isRecordingDictation: StateFlow<Boolean> = _isRecordingDictation.asStateFlow()

    private val _transcribeState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val transcribeState: StateFlow<UiState<String>> = _transcribeState.asStateFlow()

    private val _liveStatus = MutableStateFlow(LiveStatus.IDLE)
    val liveStatus: StateFlow<LiveStatus> = _liveStatus.asStateFlow()

    private val _liveError = MutableStateFlow<String?>(null)
    val liveError: StateFlow<String?> = _liveError.asStateFlow()

    private val _liveTranscripts = MutableStateFlow<List<VoiceMessage>>(emptyList())
    val liveTranscripts: StateFlow<List<VoiceMessage>> = _liveTranscripts.asStateFlow()

    @OptIn(PublicPreviewAPI::class)
    private var liveSession: LiveSession? = null
    private var liveJob: Job? = null

    fun startDictationRecording(): Boolean {
        _transcribeState.value = UiState.Idle
        val started = audioHelper.startRecording(viewModelScope, sampleRate = 16000)
        _isRecordingDictation.value = started
        if (!started) {
            _transcribeState.value = UiState.Error("ไม่สามารถเปิดไมโครโฟนได้ กรุณาตรวจสอบสิทธิ์เสียง")
        }
        return started
    }

    fun stopDictationAndTranscribe(onTranscribed: (String) -> Unit = {}) {
        val pcmBytes = audioHelper.stopRecording()
        _isRecordingDictation.value = false
        if (pcmBytes.size < 1600) {
            _transcribeState.value = UiState.Error("เสียงสั้นเกินไป กรุณาพูดใหม่อีกครั้ง")
            return
        }
        viewModelScope.launch {
            _transcribeState.value = UiState.Loading
            try {
                val text = aiRepository.transcribeAudioPcm16(pcmBytes, sampleRate = 16000)
                if (text.isNotBlank()) {
                    _transcribeState.value = UiState.Success(text)
                    onTranscribed(text)
                } else {
                    _transcribeState.value = UiState.Error("ไม่สามารถถอดความเสียงได้")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio transcription failed", e)
                _transcribeState.value = UiState.Error(
                    e.localizedMessage ?: "ถอดเสียงไม่สำเร็จ"
                )
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    fun startLiveSession(activeReport: DiagnosticReport?) {
        if (_liveStatus.value == LiveStatus.ACTIVE || _liveStatus.value == LiveStatus.CONNECTING) {
            return
        }
        if (!audioHelper.hasMicPermission()) {
            _liveStatus.value = LiveStatus.ERROR
            _liveError.value = "กรุณาอนุญาตสิทธิ์ไมโครโฟนก่อนเริ่มสนทนา"
            return
        }

        _liveError.value = null
        _liveStatus.value = LiveStatus.CONNECTING
        _liveTranscripts.value = listOf(
            VoiceMessage(
                isUser = false,
                text = "เชื่อมต่อ Gemini Live (gemini-3.8-live) แล้ว สามารถสอบถามข้อมูล ASN, RPKI, BGP หรือพิกัด GIS ได้เลยครับ"
            )
        )

        liveJob = viewModelScope.launch {
            try {
                val model = aiRepository.createLiveModel(activeReport)
                val session = model.connect()
                liveSession = session
                _liveStatus.value = LiveStatus.ACTIVE

                session.startAudioConversation(
                    transcriptHandler = { input, output ->
                        val userText = input?.text?.trim().orEmpty()
                        val modelText = output?.text?.trim().orEmpty()
                        if (userText.isNotEmpty()) {
                            _liveTranscripts.update { list ->
                                list + VoiceMessage(isUser = true, text = userText)
                            }
                        }
                        if (modelText.isNotEmpty()) {
                            _liveTranscripts.update { list ->
                                list + VoiceMessage(isUser = false, text = modelText)
                            }
                        }
                    },
                    enableInterruptions = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini Live session error", e)
                _liveStatus.value = LiveStatus.ERROR
                _liveError.value = e.localizedMessage ?: "การเชื่อมต่อ Gemini Live ขัดข้อง"
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    fun stopLiveSession() {
        liveJob?.cancel()
        liveJob = null
        viewModelScope.launch {
            try {
                liveSession?.stopAudioConversation()
                liveSession?.close()
            } catch (e: Exception) {
                Log.w(TAG, "Error closing live session", e)
            } finally {
                liveSession = null
                _liveStatus.value = LiveStatus.IDLE
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioHelper.stopRecording()
        audioHelper.releasePlayback()
        stopLiveSession()
    }
}
