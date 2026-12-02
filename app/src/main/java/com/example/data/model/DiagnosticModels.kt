package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TargetType {
    IP, DOMAIN, ASN;

    companion object {
        fun fromRaw(raw: String?): TargetType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: IP
    }
}

enum class RpkiStatus(val labelTh: String) {
    VALID("RPKI ถูกต้อง (VALID)"),
    INVALID("RPKI ไม่ถูกต้อง (INVALID)"),
    UNKNOWN("ไม่พบข้อมูล ROA (UNKNOWN)");

    companion object {
        fun fromRaw(raw: String?): RpkiStatus = when (raw?.lowercase()) {
            "valid" -> VALID
            "invalid", "invalid_asn", "invalid_length" -> INVALID
            else -> UNKNOWN
        }
    }
}

enum class RiskLevel(val labelTh: String) {
    LOW("ความเสี่ยงต่ำ"),
    MEDIUM("เฝ้าระวังปานกลาง"),
    HIGH("ความเสี่ยงสูง"),
    UNKNOWN("ไม่ทราบระดับความเสี่ยง");

    companion object {
        fun fromRaw(raw: String?): RiskLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNKNOWN
    }
}

data class AsnInfo(
    val asn: String = "",
    val numericAsn: Long = 0L,
    val holder: String = "ไม่พบข้อมูลองค์กร",
    val prefix: String = "",
    val rir: String = "-",
    val countryCode: String = "-"
)

data class RpkiInfo(
    val status: RpkiStatus = RpkiStatus.UNKNOWN,
    val roaPrefix: String = "",
    val originAsn: String = "",
    val detail: String = ""
)

data class AsNeighbor(
    val asn: String,
    val type: String, // "left" (upstream), "right" (downstream), "uncertain" (peer)
    val power: Int = 0
)

data class BgpStats(
    val announcedV4Count: Int = 0,
    val announcedV6Count: Int = 0,
    val visiblePeersCount: Int = 0,
    val upstreamCount: Int = 0,
    val downstreamCount: Int = 0,
    val peerCount: Int = 0,
    val topPrefixes: List<String> = emptyList(),
    val neighbors: List<AsNeighbor> = emptyList()
)

data class GeoLocationInfo(
    val city: String = "-",
    val region: String = "-",
    val country: String = "-",
    val countryCode: String = "-",
    val latitude: Double = 13.7563,
    val longitude: Double = 100.5018,
    val isp: String = "-",
    val timezone: String = "-",
    val hasValidCoords: Boolean = false
)

data class ReputationInfo(
    val openPorts: List<Int> = emptyList(),
    val hostnames: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val vulns: List<String> = emptyList(),
    val cpes: List<String> = emptyList(),
    val riskLevel: RiskLevel = RiskLevel.UNKNOWN
)

data class DnsRecordItem(
    val type: String,
    val value: String,
    val ttl: Int
)

data class PathHop(
    val hopNumber: Int,
    val label: String,
    val ipOrAsn: String,
    val organization: String,
    val role: String,
    val latitude: Double,
    val longitude: Double,
    val estimatedRttMs: Int,
    val rpkiStatus: RpkiStatus = RpkiStatus.UNKNOWN
)

data class DiagnosticReport(
    val targetInput: String,
    val targetType: TargetType,
    val resolvedIp: String,
    val allResolvedIps: List<String> = emptyList(),
    val asnInfo: AsnInfo = AsnInfo(),
    val rpkiInfo: RpkiInfo = RpkiInfo(),
    val bgpStats: BgpStats = BgpStats(),
    val geoLocation: GeoLocationInfo = GeoLocationInfo(),
    val reputation: ReputationInfo = ReputationInfo(),
    val dnsRecords: List<DnsRecordItem> = emptyList(),
    val pathHops: List<PathHop> = emptyList(),
    val warnings: List<String> = emptyList(),
    val scannedAtMillis: Long = System.currentTimeMillis()
)

@Keep
@IgnoreExtraProperties
data class SavedScanRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val target: String = "",
    val targetType: String = "IP",
    val resolvedIp: String = "",
    val asn: String = "",
    val prefix: String = "",
    val organization: String = "",
    val rpkiStatus: String = "UNKNOWN",
    val countryCode: String = "",
    val city: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val announcedV4: Long = 0L,
    val announcedV6: Long = 0L,
    val peersCount: Long = 0L,
    val riskLevel: String = "UNKNOWN",
    val pinned: Boolean = false,
    val notes: String? = null,
    val aiSummary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class OfficerVerdict(val badgeTh: String) {
    SAFE("ปกติ / ปลอดภัย"),
    CAUTION("ควรตรวจสอบเพิ่ม"),
    ALERT("พบความเสี่ยง / ผิดปกติ")
}

data class OfficerSummary(
    val verdict: OfficerVerdict,
    val headline: String,
    val detail: String,
    val recommendedAction: String
)

fun buildOfficerSummary(report: DiagnosticReport): OfficerSummary {
    val rpki = report.rpkiInfo.status
    val risk = report.reputation.riskLevel
    val vulnCount = report.reputation.vulns.size
    val portCount = report.reputation.openPorts.size

    return when {
        rpki == RpkiStatus.INVALID || risk == RiskLevel.HIGH || vulnCount > 0 -> {
            val reasons = buildList {
                if (rpki == RpkiStatus.INVALID) add("เส้นทาง RPKI ไม่ถูกต้อง (อาจถูกสวมรอยประกาศเส้นทาง)")
                if (vulnCount > 0) add("พบช่องโหว่ CVE จำนวน $vulnCount รายการ")
                if (risk == RiskLevel.HIGH && vulnCount == 0) add("มีประวัติพอร์ตหรือพฤติกรรมความเสี่ยงสูง")
            }.joinToString(" และ ")
            OfficerSummary(
                verdict = OfficerVerdict.ALERT,
                headline = "พบสัญญาณผิดปกติที่ควรเฝ้าระวังทันที",
                detail = reasons.ifBlank { "พบตัวชี้วัดความเสี่ยงระดับสูงจากระบบตรวจสอบ" },
                recommendedAction = "คัดลอกรายงานส่งต่อทีมความมั่นคงปลอดภัย/ผู้ดูแลระบบ และตรวจสอบสิทธิ์ IP หรือเปิด AI แนะนำวิธีรับมือ"
            )
        }
        rpki == RpkiStatus.UNKNOWN || risk == RiskLevel.MEDIUM || portCount >= 4 -> {
            val reasons = buildList {
                if (rpki == RpkiStatus.UNKNOWN) add("ยังไม่มีข้อมูลยืนยัน ROA (RPKI UNKNOWN)")
                if (portCount > 0) add("พบพอร์ตเปิด $portCount พอร์ต")
            }.joinToString(" · ")
            OfficerSummary(
                verdict = OfficerVerdict.CAUTION,
                headline = "สถานะพอใช้ได้ แต่มีจุดที่ควรตรวจสอบเพิ่มเติม",
                detail = reasons.ifBlank { "ข้อมูลบางส่วนยังไม่สามารถยืนยันตัวตนเส้นทางได้สมบูรณ์" },
                recommendedAction = "ตรวจสอบเจ้าของเครือข่าย (${report.asnInfo.asn}) และดูว่าพอร์ตที่เปิดเป็นบริการที่องค์กรอนุญาตหรือไม่"
            )
        }
        else -> {
            OfficerSummary(
                verdict = OfficerVerdict.SAFE,
                headline = "เครือข่ายปกติและเส้นทางเชื่อถือได้",
                detail = "เส้นทาง RPKI ถูกต้อง (${report.asnInfo.asn}) และไม่พบช่องโหว่ CVE ในฐานข้อมูลสาธารณะ",
                recommendedAction = "สามารถใช้งานหรือบันทึกผลเป็นหลักฐานอ้างอิงได้ตามปกติ"
            )
        }
    }
}

fun formatShareableOfficerReport(
    report: DiagnosticReport,
    summary: OfficerSummary,
    aiBriefing: String? = null
): String = buildString {
    appendLine("📋 รายงานตรวจสอบเครือข่าย (GeoASN)")
    appendLine("• เป้าหมาย: ${report.targetInput} (IP: ${report.resolvedIp})")
    appendLine("• สถานะสรุป: ${summary.verdict.badgeTh} — ${summary.headline}")
    appendLine("• ผู้ดูแลเครือข่าย: ${report.asnInfo.asn} (${report.asnInfo.holder})")
    appendLine("• กลุ่ม IP (Prefix): ${report.asnInfo.prefix}")
    appendLine("• ความถูกต้องเส้นทาง (RPKI): ${report.rpkiInfo.status.labelTh}")
    appendLine("• ตำแหน่งที่ตั้ง: ${report.geoLocation.city}, ${report.geoLocation.country} (${"%.4f".format(report.geoLocation.latitude)}, ${"%.4f".format(report.geoLocation.longitude)})")
    appendLine("• พอร์ตเปิด: ${if (report.reputation.openPorts.isEmpty()) "ไม่พบ" else report.reputation.openPorts.joinToString(", ")}")
    appendLine("• ช่องโหว่ CVE: ${if (report.reputation.vulns.isEmpty()) "ไม่พบ" else report.reputation.vulns.take(5).joinToString(", ")}")
    appendLine("• คำแนะนำเบื้องต้น: ${summary.recommendedAction}")
    if (!aiBriefing.isNullOrBlank()) {
        appendLine()
        appendLine("🤖 คำแนะนำจาก Gemini:")
        appendLine(aiBriefing.trim())
    }
}.trim()
