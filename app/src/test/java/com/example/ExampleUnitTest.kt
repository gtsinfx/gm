package com.example

import com.example.data.model.AsnInfo
import com.example.data.model.DiagnosticReport
import com.example.data.model.GeoLocationInfo
import com.example.data.model.OfficerVerdict
import com.example.data.model.ReputationInfo
import com.example.data.model.RiskLevel
import com.example.data.model.RpkiInfo
import com.example.data.model.RpkiStatus
import com.example.data.model.TargetType
import com.example.data.model.buildOfficerSummary
import com.example.data.model.extractCandidateTarget
import com.example.data.model.formatShareableOfficerReport
import com.example.data.repository.NetworkReconRepository
import com.example.settings.AiProviderType
import com.example.settings.AiSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    private val repo = NetworkReconRepository()

    @Test
    fun normalizeAndClassify_handlesIpDomainUrlAndAsn() {
        assertEquals("1.1.1.1", repo.normalizeTarget(" https://1.1.1.1/dns-query "))
        assertEquals(TargetType.IP, repo.classifyTarget("1.1.1.1"))
        assertEquals(TargetType.IP, repo.classifyTarget("2606:4700:4700::1111"))

        assertEquals("cloudflare.com", repo.normalizeTarget("https://cloudflare.com:443/path"))
        assertEquals(TargetType.DOMAIN, repo.classifyTarget("cloudflare.com"))

        assertEquals("AS13335", repo.normalizeTarget("AS13335"))
        assertEquals(TargetType.ASN, repo.classifyTarget("AS13335"))
    }

    @Test
    fun rpkiStatusParsing_mapsExpectedStates() {
        assertEquals(RpkiStatus.VALID, RpkiStatus.fromRaw("valid"))
        assertEquals(RpkiStatus.INVALID, RpkiStatus.fromRaw("invalid_asn"))
        assertEquals(RpkiStatus.UNKNOWN, RpkiStatus.fromRaw("unknown"))
    }

    @Test
    fun officerSummary_classifiesSafeCautionAndAlertAccurately() {
        val baseReport = DiagnosticReport(
            targetInput = "1.1.1.1",
            targetType = TargetType.IP,
            resolvedIp = "1.1.1.1",
            asnInfo = AsnInfo(asn = "AS13335", holder = "CLOUDFLARENET", prefix = "1.1.1.0/24"),
            rpkiInfo = RpkiInfo(status = RpkiStatus.VALID),
            geoLocation = GeoLocationInfo(city = "Bangkok", country = "Thailand"),
            reputation = ReputationInfo(riskLevel = RiskLevel.LOW)
        )

        val safeSummary = buildOfficerSummary(baseReport)
        assertEquals(OfficerVerdict.SAFE, safeSummary.verdict)

        val cautionSummary = buildOfficerSummary(
            baseReport.copy(rpkiInfo = RpkiInfo(status = RpkiStatus.UNKNOWN))
        )
        assertEquals(OfficerVerdict.CAUTION, cautionSummary.verdict)

        val alertInvalidRpki = buildOfficerSummary(
            baseReport.copy(rpkiInfo = RpkiInfo(status = RpkiStatus.INVALID))
        )
        assertEquals(OfficerVerdict.ALERT, alertInvalidRpki.verdict)

        val alertWithVulns = buildOfficerSummary(
            baseReport.copy(reputation = ReputationInfo(vulns = listOf("CVE-2024-1234"), riskLevel = RiskLevel.LOW))
        )
        assertEquals(OfficerVerdict.ALERT, alertWithVulns.verdict)
    }

    @Test
    fun formatShareableOfficerReport_includesCoreFieldsAndOptionalAiBriefing() {
        val report = DiagnosticReport(
            targetInput = "8.8.8.8",
            targetType = TargetType.IP,
            resolvedIp = "8.8.8.8",
            asnInfo = AsnInfo(asn = "AS15169", holder = "GOOGLE", prefix = "8.8.8.0/24"),
            rpkiInfo = RpkiInfo(status = RpkiStatus.VALID),
            geoLocation = GeoLocationInfo(city = "Mountain View", country = "United States", latitude = 37.386, longitude = -122.0838),
            reputation = ReputationInfo(openPorts = listOf(53, 443), riskLevel = RiskLevel.LOW)
        )
        val summary = buildOfficerSummary(report)
        val plainReport = formatShareableOfficerReport(report, summary)
        assertTrue(plainReport.contains("8.8.8.8"))
        assertTrue(plainReport.contains("AS15169"))
        assertTrue(plainReport.contains("53, 443"))
        assertTrue(!plainReport.contains("คำแนะนำจาก Gemini"))

        val withAiReport = formatShareableOfficerReport(report, summary, "ระบบปกติ สามารถใช้งานได้")
        assertTrue(withAiReport.contains("คำแนะนำจาก Gemini"))
        assertTrue(withAiReport.contains("ระบบปกติ สามารถใช้งานได้"))
    }

    @Test
    fun extractCandidateTarget_extractsUrlsIpsAsnsAndIgnoresFilenames() {
        assertEquals(
            "https://cloudflare.com/test?a=1",
            extractCandidateTarget("ช่วยตรวจลิงก์นี้ https://cloudflare.com/test?a=1 ให้หน่อย")
        )
        assertEquals("8.8.8.8", extractCandidateTarget("เช็ค IP 8.8.8.8"))
        assertEquals("AS13335", extractCandidateTarget("ตรวจสอบ as13335"))
        assertNull(extractCandidateTarget("สรุปไฟล์ report.pdf ที่แนบมาให้หน่อย"))
    }

    @Test
    fun aiSettings_resolvesModelsAndKeyRequirements() {
        val builtIn = AiSettings()
        assertEquals("gemini-3.8-flash", builtIn.effectiveModelId())
        assertTrue(builtIn.hasValidKeyIfNeeded())

        val openAiNoKey = AiSettings(provider = AiProviderType.OPENAI, customApiKey = "")
        assertEquals("gpt-4o-mini", openAiNoKey.effectiveModelId())
        assertFalse(openAiNoKey.hasValidKeyIfNeeded())

        val openAiWithKey = openAiNoKey.copy(customModel = "gpt-4o", customApiKey = "sk-demo-key")
        assertEquals("gpt-4o", openAiWithKey.effectiveModelId())
        assertTrue(openAiWithKey.hasValidKeyIfNeeded())
    }
}
