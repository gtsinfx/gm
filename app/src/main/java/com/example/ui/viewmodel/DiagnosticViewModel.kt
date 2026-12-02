package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiLogicRepository
import com.example.data.model.AsnInfo
import com.example.data.model.BgpStats
import com.example.data.model.DiagnosticReport
import com.example.data.model.GeoLocationInfo
import com.example.data.model.PathHop
import com.example.data.model.ReputationInfo
import com.example.data.model.RiskLevel
import com.example.data.model.RpkiInfo
import com.example.data.model.RpkiStatus
import com.example.data.model.SavedScanRecord
import com.example.data.model.TargetType
import com.example.data.model.UiState
import com.example.data.repository.FirestoreScanRepository
import com.example.data.repository.NetworkReconRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "DiagnosticVM"

class DiagnosticViewModel(
    private val reconRepository: NetworkReconRepository,
    private val firestoreRepository: FirestoreScanRepository,
    private val aiRepository: AiLogicRepository,
    initialUserId: String? = null
) : ViewModel() {

    private val _userId = MutableStateFlow(initialUserId?.takeIf { it.isNotBlank() })

    private val _queryInput = MutableStateFlow("1.1.1.1")
    val queryInput: StateFlow<String> = _queryInput.asStateFlow()

    private val _reportState = MutableStateFlow<UiState<DiagnosticReport>>(UiState.Idle)
    val reportState: StateFlow<UiState<DiagnosticReport>> = _reportState.asStateFlow()

    private val _gisAnalysisState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val gisAnalysisState: StateFlow<UiState<String>> = _gisAnalysisState.asStateFlow()

    private val _officerBriefingState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val officerBriefingState: StateFlow<UiState<String>> = _officerBriefingState.asStateFlow()

    private val _saveState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val saveState: StateFlow<UiState<String>> = _saveState.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val historyState: StateFlow<UiState<List<SavedScanRecord>>> =
        _userId.flatMapLatest { uid ->
            if (uid.isNullOrBlank()) {
                flowOf(UiState.Idle)
            } else {
                firestoreRepository.observeScans(uid)
                    .map<List<SavedScanRecord>, UiState<List<SavedScanRecord>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing scan history", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "ไม่สามารถโหลดประวัติจากคลาวด์ได้"))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Idle
        )

    fun updateAuthUser(uid: String?) {
        val normalized = uid?.takeIf { it.isNotBlank() }
        if (_userId.value != normalized) {
            _userId.value = normalized
            _saveState.value = UiState.Idle
        }
    }

    fun showReport(report: DiagnosticReport) {
        _queryInput.value = report.targetInput
        _reportState.value = UiState.Success(report)
        _gisAnalysisState.value = UiState.Idle
        _officerBriefingState.value = UiState.Idle
        _saveState.value = UiState.Idle
    }

    fun loadDiagnosticReportForBriefing(report: DiagnosticReport) {
        _queryInput.value = report.targetInput
        _reportState.value = UiState.Success(report)
        runOfficerBriefing()
    }

    fun updateQuery(newValue: String) {
        _queryInput.value = newValue
    }

    fun runDiagnostic(targetOverride: String? = null) {
        val target = (targetOverride ?: _queryInput.value).trim()
        if (targetOverride != null) {
            _queryInput.value = target
        }
        if (target.isBlank()) {
            _reportState.value = UiState.Error("กรุณากรอก IP, โดเมน หรือหมายเลข ASN")
            return
        }

        viewModelScope.launch {
            _reportState.value = UiState.Loading
            _gisAnalysisState.value = UiState.Idle
            _officerBriefingState.value = UiState.Idle
            _saveState.value = UiState.Idle
            try {
                val result = reconRepository.diagnose(target)
                result.fold(
                    onSuccess = { report ->
                        _reportState.value = UiState.Success(report)
                    },
                    onFailure = { err ->
                        Log.e(TAG, "Diagnostic failed for $target", err)
                        _reportState.value = UiState.Error(
                            err.localizedMessage ?: "ไม่สามารถดึงข้อมูลเครือข่ายได้"
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected diagnostic error", e)
                _reportState.value = UiState.Error(e.localizedMessage ?: "เกิดข้อผิดพลาดในการวิเคราะห์")
            }
        }
    }

    fun runGisAnalysis() {
        val currentReport = (_reportState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _gisAnalysisState.value = UiState.Loading
            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    aiRepository.streamGisNetworkAnalysis(currentReport).collect { chunk ->
                        accumulated.append(chunk)
                        _gisAnalysisState.value = UiState.Success(accumulated.toString())
                    }
                }
                if (accumulated.isBlank()) {
                    _gisAnalysisState.value = UiState.Error("Gemini ไม่ได้ส่งข้อความตอบกลับ")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "GIS AI analysis timed out", e)
                _gisAnalysisState.value = UiState.Error("การวิเคราะห์ GIS หมดเวลา (60 วินาที) กรุณาลองใหม่")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "GIS AI analysis failed", e)
                _gisAnalysisState.value = UiState.Error(
                    e.localizedMessage ?: "การวิเคราะห์ GIS ด้วย Gemini ไม่สำเร็จ"
                )
            }
        }
    }

    fun runOfficerBriefing() {
        val currentReport = (_reportState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _officerBriefingState.value = UiState.Loading
            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    aiRepository.streamOfficerActionBriefing(currentReport).collect { chunk ->
                        accumulated.append(chunk)
                        _officerBriefingState.value = UiState.Success(accumulated.toString())
                    }
                }
                if (accumulated.isBlank()) {
                    _officerBriefingState.value = UiState.Error("Gemini ไม่ได้ส่งข้อความตอบกลับ")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Officer AI briefing timed out", e)
                _officerBriefingState.value = UiState.Error("การสรุปผลหมดเวลา (60 วินาที) กรุณาลองใหม่")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Officer AI briefing failed", e)
                _officerBriefingState.value = UiState.Error(
                    e.localizedMessage ?: "ไม่สามารถขอคำแนะนำจาก AI ได้"
                )
            }
        }
    }

    fun saveCurrentScan(onRequireSignIn: () -> Unit = {}) {
        if (_userId.value.isNullOrBlank()) {
            onRequireSignIn()
            return
        }
        val currentReport = (_reportState.value as? UiState.Success)?.data ?: return
        val aiSummary = (_gisAnalysisState.value as? UiState.Success)?.data
        viewModelScope.launch {
            _saveState.value = UiState.Loading
            val res = firestoreRepository.saveScan(currentReport, aiSummary)
            res.fold(
                onSuccess = { id ->
                    _saveState.value = UiState.Success(id)
                },
                onFailure = { err ->
                    _saveState.value = UiState.Error(
                        err.localizedMessage ?: "บันทึกข้อมูลลง Firestore ไม่สำเร็จ"
                    )
                }
            )
        }
    }

    fun togglePinned(scanId: String, pinned: Boolean) {
        if (_userId.value.isNullOrBlank()) return
        viewModelScope.launch {
            firestoreRepository.togglePinned(scanId, pinned)
        }
    }

    fun deleteScan(scanId: String) {
        if (_userId.value.isNullOrBlank()) return
        viewModelScope.launch {
            firestoreRepository.deleteScan(scanId)
        }
    }

    fun loadSavedRecord(record: SavedScanRecord) {
        _queryInput.value = record.target
        val geo = GeoLocationInfo(
            city = record.city.ifBlank { "-" },
            country = record.countryCode,
            countryCode = record.countryCode,
            latitude = record.latitude,
            longitude = record.longitude,
            isp = record.organization,
            hasValidCoords = record.latitude != 0.0 || record.longitude != 0.0
        )
        val rpkiStatus = RpkiStatus.fromRaw(record.rpkiStatus)
        val report = DiagnosticReport(
            targetInput = record.target,
            targetType = TargetType.fromRaw(record.targetType),
            resolvedIp = record.resolvedIp,
            allResolvedIps = listOfNotNull(record.resolvedIp.takeIf { it.isNotBlank() }),
            asnInfo = AsnInfo(
                asn = record.asn,
                numericAsn = record.asn.removePrefix("AS").toLongOrNull() ?: 0L,
                holder = record.organization,
                prefix = record.prefix,
                countryCode = record.countryCode
            ),
            rpkiInfo = RpkiInfo(
                status = rpkiStatus,
                roaPrefix = record.prefix,
                originAsn = record.asn,
                detail = "ข้อมูลที่โหลดจากประวัติ (${rpkiStatus.labelTh})"
            ),
            bgpStats = BgpStats(
                announcedV4Count = record.announcedV4.toInt(),
                announcedV6Count = record.announcedV6.toInt(),
                visiblePeersCount = record.peersCount.toInt()
            ),
            geoLocation = geo,
            reputation = ReputationInfo(riskLevel = RiskLevel.fromRaw(record.riskLevel)),
            pathHops = listOf(
                PathHop(
                    hopNumber = 1,
                    label = "Client Edge",
                    ipOrAsn = "TH-BKK-IX",
                    organization = "Regional Transit",
                    role = "ต้นทาง",
                    latitude = 13.7563,
                    longitude = 100.5018,
                    estimatedRttMs = 4,
                    rpkiStatus = RpkiStatus.VALID
                ),
                PathHop(
                    hopNumber = 2,
                    label = "เป้าหมาย (${record.target})",
                    ipOrAsn = "${record.resolvedIp} • ${record.asn}",
                    organization = record.organization,
                    role = "ปลายทาง",
                    latitude = record.latitude,
                    longitude = record.longitude,
                    estimatedRttMs = 42,
                    rpkiStatus = rpkiStatus
                )
            )
        )
        _reportState.value = UiState.Success(report)
        if (!record.aiSummary.isNullOrBlank()) {
            _gisAnalysisState.value = UiState.Success(record.aiSummary)
        } else {
            _gisAnalysisState.value = UiState.Idle
        }
        _officerBriefingState.value = UiState.Idle
        _saveState.value = UiState.Success(record.id)
    }
}
