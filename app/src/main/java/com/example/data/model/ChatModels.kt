package com.example.data.model

enum class AssistantFunction(
    val shortLabelTh: String,
    val titleTh: String,
    val descriptionTh: String
) {
    GENERAL_CHAT(
        shortLabelTh = "ผู้ช่วยถาม-ตอบ",
        titleTh = "ถาม-ตอบผู้ช่วยเจ้าหน้าที่",
        descriptionTh = "ถามได้ทุกเรื่อง ร่างรายงาน หรือวางลิงก์พูดคุยได้ทันที"
    ),
    LINK_IP_CHECK(
        shortLabelTh = "ตรวจลิงก์ & IP",
        titleTh = "ตรวจลิงก์ / IP / ความปลอดภัย",
        descriptionTh = "สแกน URL, IP, โดเมน, RPKI, ช่องโหว่ พร้อมการ์ดไฟจราจร"
    ),
    FILE_SUMMARY(
        shortLabelTh = "สรุปไฟล์/ภาพ",
        titleTh = "วิเคราะห์และสรุปไฟล์แนบ",
        descriptionTh = "อ่านรูปภาพ เอกสาร PDF หรือไฟล์ Log แล้วสรุปให้เข้าใจง่าย"
    ),
    GEO_MAP_ANALYSIS(
        shortLabelTh = "พิกัด & แผนที่",
        titleTh = "วิเคราะห์พิกัดและแผนที่ GIS",
        descriptionTh = "ดูตำแหน่ง IP บนแผนที่ OpenStreetMap และโครงสร้างพื้นที่จริง"
    )
}

data class OfficerQuickPrompt(
    val id: String,
    val titleTh: String,
    val subtitleTh: String,
    val function: AssistantFunction,
    val promptText: String,
    val autoSend: Boolean
)

val officerQuickPrompts = listOf(
    OfficerQuickPrompt(
        id = "check_1111",
        titleTh = "เช็คความปลอดภัย IP 1.1.1.1",
        subtitleTh = "ตัวอย่างตรวจ IP มาตรฐานพร้อมการ์ดไฟจราจร",
        function = AssistantFunction.LINK_IP_CHECK,
        promptText = "ช่วยตรวจสอบความปลอดภัยของ 1.1.1.1 และสรุปให้เจ้าหน้าที่เข้าใจง่าย",
        autoSend = true
    ),
    OfficerQuickPrompt(
        id = "check_link_template",
        titleTh = "ตรวจลิงก์หรือเว็บไซต์ต้องสงสัย",
        subtitleTh = "สลับเป็นโหมดสแกนลิงก์แล้ววาง URL ได้เลย",
        function = AssistantFunction.LINK_IP_CHECK,
        promptText = "ช่วยตรวจสอบลิงก์นี้: https://",
        autoSend = false
    ),
    OfficerQuickPrompt(
        id = "summarize_file",
        titleTh = "สรุปใจความไฟล์หรือรูปภาพที่แนบ",
        subtitleTh = "สรุปสาระสำคัญและจุดที่ต้องระวังเป็นข้อๆ",
        function = AssistantFunction.FILE_SUMMARY,
        promptText = "ช่วยอ่านและสรุปใจความสำคัญจากไฟล์หรือรูปภาพที่แนบมา พร้อมจุดสังเกตสำหรับเจ้าหน้าที่",
        autoSend = false
    ),
    OfficerQuickPrompt(
        id = "draft_incident",
        titleTh = "ร่างรายงานส่งหัวหน้า / ทีม IT",
        subtitleTh = "เรียบเรียงข้อความสรุปสั้นกระชับพร้อมส่งต่อ",
        function = AssistantFunction.GENERAL_CHAT,
        promptText = "ช่วยร่างรายงานสรุปสั้นๆ ภาษาทางการแบบเข้าใจง่ายสำหรับส่งต่อให้หัวหน้าและทีม IT จากข้อมูลล่าสุด",
        autoSend = true
    )
)

data class ChatAttachment(
    val id: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val bytes: ByteArray,
    val extractedText: String? = null
) {
    val isImage: Boolean get() = mimeType.startsWith("image/", ignoreCase = true)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ChatAttachment) return false
        return id == other.id && displayName == other.displayName && mimeType == other.mimeType && sizeBytes == other.sizeBytes
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + displayName.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + sizeBytes.hashCode()
        return result
    }
}

data class ChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val functionUsed: AssistantFunction = AssistantFunction.GENERAL_CHAT,
    val modelLabel: String = "",
    val attachments: List<ChatAttachment> = emptyList(),
    val diagnosticReport: DiagnosticReport? = null,
    val isStreaming: Boolean = false,
    val errorMessage: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

private val urlPattern = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
private val ipv4Pattern = Regex("""\b((25[0-5]|2[0-4]\d|[01]?\d\d?)\.){3}(25[0-5]|2[0-4]\d|[01]?\d\d?)\b""")
private val asnPattern = Regex("""\bAS\d{1,10}\b""", RegexOption.IGNORE_CASE)
private val domainPattern = Regex("""\b([a-zA-Z0-9-]{1,63}\.)+[a-zA-Z]{2,18}\b""")

fun extractCandidateTarget(rawText: String): String? {
    val trimmed = rawText.trim()
    if (trimmed.isBlank()) return null

    urlPattern.find(trimmed)?.value?.let { url ->
        return url.trimEnd('.', ',', ')', ']', '"', '\'')
    }
    ipv4Pattern.find(trimmed)?.value?.let { return it }
    asnPattern.find(trimmed)?.value?.let { return it.uppercase() }
    domainPattern.find(trimmed)?.value?.let { domain ->
        if (!domain.endsWith(".txt", ignoreCase = true) &&
            !domain.endsWith(".pdf", ignoreCase = true) &&
            !domain.endsWith(".png", ignoreCase = true) &&
            !domain.endsWith(".jpg", ignoreCase = true) &&
            !domain.endsWith(".log", ignoreCase = true) &&
            !domain.endsWith(".csv", ignoreCase = true) &&
            !domain.endsWith(".json", ignoreCase = true)
        ) {
            return domain.lowercase()
        }
    }
    return null
}

fun savedRecordToDiagnosticReport(record: SavedScanRecord): DiagnosticReport {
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
    return DiagnosticReport(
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
}
