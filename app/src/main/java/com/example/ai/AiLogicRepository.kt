package com.example.ai

import android.util.Base64
import com.example.data.model.AssistantFunction
import com.example.data.model.ChatAttachment
import com.example.data.model.ChatMessage
import com.example.data.model.DiagnosticReport
import com.example.data.model.buildOfficerSummary
import com.example.settings.AiProviderType
import com.example.settings.AiSettings
import com.google.firebase.Firebase
import com.google.firebase.ai.LiveGenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit

class AiLogicRepository(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {

    private val gisAnalystModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-4-hydrogen",
            tools = listOf(Tool.googleMaps()),
            systemInstruction = content {
                text(
                    """
                    คุณคือผู้เชี่ยวชาญด้านระบบสารสนเทศภูมิศาสตร์ (GIS) การวางแผนเส้นทาง และความมั่นคงปลอดภัยเครือข่าย (ASN/BGP/RPKI)
                    กฎเหล็ก:
                    1. อ้างอิงชื่อสถานที่ พิกัด (Latitude, Longitude) และค่าเครือข่ายจากข้อมูลจริงเท่านั้น ห้ามสมมติขึ้นเอง (No Hallucination)
                    2. ใช้หน่วยระยะทางเป็น กิโลเมตร (กม.) และตอบเป็นภาษาไทยที่กระชับ ชัดเจน เข้าใจง่าย
                    3. จัดรูปแบบคำตอบตามโครงสร้างนี้เสมอ:
                       📍 สรุปข้อมูลพื้นที่ / เส้นทาง: (1-2 ประโยค)
                       🗺️ รายละเอียดจุดพิกัด / ลำดับเส้นทางเครือข่าย: (ระบุพิกัด Lat, Long และบริบท IXP/โครงสร้างพื้นฐานใกล้เคียง)
                       ⚠️ ข้อควรระวัง / คำแนะนำด้านความปลอดภัย: (ประเมิน RPKI, BGP และช่องโหว่)
                    """.trimIndent()
                )
            }
        )
    }

    private val transcribeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.5-transcribe"
        )
    }

    private val officerBriefingModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    """
                    คุณคือผู้ช่วยปฏิบัติการเครือข่ายสำหรับเจ้าหน้าที่ทั่วไปในแอป GeoASN
                    อธิบายผลวิเคราะห์ IP/ASN เป็นภาษาไทยธรรมดาที่เข้าใจง่าย หลีกเลี่ยงศัพท์เทคนิคที่ซับซ้อน (หากจำเป็นต้องพูดถึงคำเช่น ASN หรือ RPKI ให้วงเล็บอธิบายสั้นๆ)
                    ตอบตามโครงสร้าง 3 หัวข้อสั้นๆ เสมอ:
                    1. เป้าหมายนี้คือใครและอยู่ที่ไหน
                    2. จุดสังเกตหรือความเสี่ยงที่พบ
                    3. แนวทางที่เจ้าหน้าที่ควรทำต่อ (เป็นข้อ 1-2-3 ชัดเจน)
                    ห้ามแต่งข้อมูลที่ไม่มีในรายงานที่ได้รับ
                    """.trimIndent()
                )
            }
        )
    }

    @OptIn(PublicPreviewAPI::class)
    fun createLiveModel(reportContext: DiagnosticReport?): LiveGenerativeModel {
        val contextSummary = if (reportContext != null) {
            formatReportContext(reportContext)
        } else {
            "ยังไม่ได้เลือกเป้าหมาย IP/ASN ในขณะนี้"
        }

        return Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
            modelName = "gemini-3.8-live",
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                inputAudioTranscription = AudioTranscriptionConfig()
                outputAudioTranscription = AudioTranscriptionConfig()
            },
            systemInstruction = content {
                text(
                    """
                    คุณคือผู้ช่วยเสียง AI ผู้เชี่ยวชาญด้านเครือข่าย ASN/BGP/RPKI และแผนที่พิกัด GIS ของแอป GeoASN
                    ตอบคำถามผู้ใช้ด้วยภาษาไทยที่สุภาพ กระชับ ชัดเจน และอ้างอิงจากข้อมูลจริงเท่านั้น
                    $contextSummary
                    """.trimIndent()
                )
            }
        )
    }

    fun streamAssistantChat(
        promptText: String,
        function: AssistantFunction,
        settings: AiSettings,
        attachments: List<ChatAttachment>,
        reportContext: DiagnosticReport?,
        recentHistory: List<ChatMessage>
    ): Flow<String> {
        val systemPrompt = buildOfficerSystemPrompt(function)
        val combinedPrompt = buildString {
            if (recentHistory.isNotEmpty()) {
                appendLine("[บริบทการสนทนาก่อนหน้า]")
                recentHistory.takeLast(4).forEach { msg ->
                    val role = if (msg.isUser) "เจ้าหน้าที่" else "ผู้ช่วย"
                    if (msg.text.isNotBlank()) {
                        appendLine("$role: ${msg.text.take(400)}")
                    }
                }
                appendLine()
            }
            if (reportContext != null) {
                appendLine("[ข้อมูลตรวจเครือข่ายจริงจากระบบ]")
                appendLine(formatReportContext(reportContext))
                appendLine()
            }
            attachments.forEach { att ->
                if (!att.extractedText.isNullOrBlank()) {
                    appendLine("[เนื้อหาจากไฟล์แนบ: ${att.displayName}]")
                    appendLine(att.extractedText.take(6000))
                    appendLine()
                }
            }
            appendLine("[คำถาม/คำสั่งปัจจุบัน (โหมด: ${function.titleTh})]")
            append(promptText.ifBlank { "ช่วยวิเคราะห์ข้อมูลหรือไฟล์ที่แนบมาให้เจ้าหน้าที่เข้าใจง่าย" })
        }.trim()

        return when (settings.provider) {
            AiProviderType.FIREBASE_GEMINI -> {
                val modelName = settings.effectiveModelId()
                val tools = if (function == AssistantFunction.GEO_MAP_ANALYSIS && modelName == "gemini-4-hydrogen") {
                    listOf(Tool.googleMaps())
                } else {
                    emptyList()
                }
                val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = modelName,
                    tools = tools,
                    systemInstruction = content { text(systemPrompt) }
                )
                val inputContent = content {
                    attachments.forEach { att ->
                        if (att.extractedText == null && att.bytes.isNotEmpty()) {
                            inlineData(att.bytes, att.mimeType.ifBlank { "application/octet-stream" })
                        }
                    }
                    text(combinedPrompt)
                }
                model.generateContentStream(inputContent).mapNotNull { it.text }
            }
            AiProviderType.CUSTOM_GEMINI -> flow {
                val reply = callCustomGeminiRest(
                    baseUrl = settings.effectiveBaseUrl(),
                    apiKey = settings.customApiKey,
                    modelId = settings.effectiveModelId(),
                    systemPrompt = systemPrompt,
                    prompt = combinedPrompt,
                    attachments = attachments
                )
                emit(reply)
            }.flowOn(Dispatchers.IO)
            AiProviderType.OPENAI, AiProviderType.CUSTOM_ENDPOINT -> flow {
                val reply = callOpenAiCompatibleRest(
                    baseUrl = settings.effectiveBaseUrl(),
                    apiKey = settings.customApiKey,
                    modelId = settings.effectiveModelId(),
                    systemPrompt = systemPrompt,
                    prompt = combinedPrompt,
                    attachments = attachments
                )
                emit(reply)
            }.flowOn(Dispatchers.IO)
            AiProviderType.ANTHROPIC -> flow {
                val reply = callAnthropicRest(
                    baseUrl = settings.effectiveBaseUrl(),
                    apiKey = settings.customApiKey,
                    modelId = settings.effectiveModelId(),
                    systemPrompt = systemPrompt,
                    prompt = combinedPrompt,
                    attachments = attachments
                )
                emit(reply)
            }.flowOn(Dispatchers.IO)
        }
    }

    fun streamOfficerActionBriefing(report: DiagnosticReport): Flow<String> {
        val summary = buildOfficerSummary(report)
        val prompt = """
            สรุปผลและแนะนำการปฏิบัติสำหรับเจ้าหน้าที่จากข้อมูลจริงต่อไปนี้:
            - เป้าหมาย: ${report.targetInput} (IP: ${report.resolvedIp})
            - ผู้ดูแลเครือข่าย (ASN): ${report.asnInfo.asn} - ${report.asnInfo.holder}
            - ช่วง IP (Prefix): ${report.asnInfo.prefix}
            - สถานะความถูกต้อง RPKI: ${report.rpkiInfo.status.labelTh} (${report.rpkiInfo.detail})
            - ตำแหน่ง: ${report.geoLocation.city}, ${report.geoLocation.country}
            - พอร์ตเปิด: ${report.reputation.openPorts.ifEmpty { listOf("ไม่พบ") }}
            - ช่องโหว่ CVE: ${report.reputation.vulns.ifEmpty { listOf("ไม่พบ") }}
            - การประเมินเบื้องต้น: ${summary.verdict.badgeTh} (${summary.detail})
        """.trimIndent()
        return officerBriefingModel.generateContentStream(prompt).mapNotNull { it.text }
    }

    fun streamGisNetworkAnalysis(report: DiagnosticReport): Flow<String> {
        val hopsText = report.pathHops.joinToString("\n") { hop ->
            "- Hop ${hop.hopNumber}: ${hop.label} (${hop.ipOrAsn}) | พิกัด: ${hop.latitude}, ${hop.longitude} | RTT ~${hop.estimatedRttMs}ms"
        }
        val prompt = """
            ช่วยวิเคราะห์ข้อมูลเชิงพื้นที่ (GIS) และเครือข่ายสำหรับเป้าหมายต่อไปนี้:
            - เป้าหมาย: ${report.targetInput} (IP: ${report.resolvedIp})
            - ASN & องค์กร: ${report.asnInfo.asn} - ${report.asnInfo.holder} (Prefix: ${report.asnInfo.prefix})
            - สถานะ RPKI: ${report.rpkiInfo.status.labelTh} (${report.rpkiInfo.detail})
            - พิกัดปลายทาง: ${report.geoLocation.city}, ${report.geoLocation.region}, ${report.geoLocation.country} (${report.geoLocation.latitude}, ${report.geoLocation.longitude})
            - สถิติ BGP: IPv4 ${report.bgpStats.announcedV4Count}, IPv6 ${report.bgpStats.announcedV6Count}, Peers ${report.bgpStats.visiblePeersCount}
            - พอร์ตที่เปิด: ${report.reputation.openPorts.ifEmpty { listOf("ไม่พบ") }}
            - ช่องโหว่ CVE: ${report.reputation.vulns.ifEmpty { listOf("ไม่พบ") }}
            - ลำดับจุดเชื่อมต่อเส้นทาง:
            $hopsText

            ใช้ข้อมูล Google Maps เพื่อยืนยันบริบทพื้นที่ เมือง ศูนย์แลกเปลี่ยนข้อมูลอินเทอร์เน็ต (IXP) หรือโครงสร้างพื้นฐานใกล้พิกัดดังกล่าว
        """.trimIndent()

        return gisAnalystModel.generateContentStream(prompt).mapNotNull { it.text }
    }

    suspend fun transcribeAudioPcm16(pcmBytes: ByteArray, sampleRate: Int = 16000): String {
        val wavBytes = wrapPcmAsWav(pcmBytes, sampleRate = sampleRate, channels = 1, bitsPerSample = 16)
        val response = withTimeout(60_000L) {
            transcribeModel.generateContent(
                content {
                    inlineData(wavBytes, "audio/wav")
                    text(
                        "ถอดเสียงคำพูดนี้เป็นข้อความภาษาไทยหรือภาษาอังกฤษให้ถูกต้องแม่นยำ " +
                            "หากผู้ใช้พูดถึง IP address, domain หรือหมายเลข ASN ให้พิมพ์เป็นรูปแบบตัวเลข/ข้อความมาตรฐาน " +
                            "ตอบเฉพาะข้อความที่ถอดเสียงได้เท่านั้น ไม่ต้องมีคำอธิบายเพิ่มเติม"
                    )
                }
            )
        }
        return response.text?.trim().orEmpty()
    }

    private fun buildOfficerSystemPrompt(function: AssistantFunction): String {
        val modeGuidance = when (function) {
            AssistantFunction.GENERAL_CHAT ->
                "ตอบคำถามเจ้าหน้าที่เป็นภาษาไทยธรรมดาที่สุภาพ ชัดเจน ตรงประเด็น และช่วยร่างข้อความหรือแนะนำขั้นตอนปฏิบัติได้ทันที"
            AssistantFunction.LINK_IP_CHECK ->
                "สรุปผลการตรวจลิงก์/IP/ASN จากข้อมูลจริงที่ให้มาเท่านั้น อธิบายให้เจ้าหน้าที่ทั่วไปเข้าใจง่าย: 1) คือใคร/อยู่ที่ไหน 2) ปลอดภัยหรือมีความเสี่ยงใด 3) เจ้าหน้าที่ควรทำอะไรต่อ"
            AssistantFunction.FILE_SUMMARY ->
                "อ่านไฟล์หรือรูปภาพที่แนบมา สรุปประเด็นสำคัญเป็นข้อๆ พร้อมชี้จุดผิดปกติหรือรายการที่เจ้าหน้าที่ควรตรวจสอบต่อ"
            AssistantFunction.GEO_MAP_ANALYSIS ->
                "วิเคราะห์พิกัดภูมิศาสตร์ เส้นทางเครือข่าย และโครงสร้างพื้นฐานใกล้เคียงจากข้อมูลจริง ใช้หน่วย กม. และระบุข้อควรระวังอย่างชัดเจน"
        }
        return """
            คุณคือผู้ช่วยปฏิบัติการอัจฉริยะของแอป GeoASN สำหรับเจ้าหน้าที่
            $modeGuidance
            กฎสำคัญ: อ้างอิงจากข้อมูลจริงที่ได้รับเท่านั้น ห้ามคาดเดาหรือแต่งข้อมูลที่ไม่มีอยู่จริง
        """.trimIndent()
    }

    private fun formatReportContext(report: DiagnosticReport): String {
        val summary = buildOfficerSummary(report)
        return """
            - เป้าหมาย: ${report.targetInput} (${report.targetType.name})
            - IP ที่แปลงได้: ${report.resolvedIp}
            - ผู้ดูแลเครือข่าย (ASN): ${report.asnInfo.asn} (${report.asnInfo.holder})
            - Prefix: ${report.asnInfo.prefix}
            - RPKI: ${report.rpkiInfo.status.labelTh} (${report.rpkiInfo.detail})
            - BGP: IPv4 ${report.bgpStats.announcedV4Count} prefixes, IPv6 ${report.bgpStats.announcedV6Count} prefixes, Peers ${report.bgpStats.visiblePeersCount}
            - พิกัด: ${report.geoLocation.city}, ${report.geoLocation.country} (${report.geoLocation.latitude}, ${report.geoLocation.longitude})
            - พอร์ตเปิด: ${report.reputation.openPorts.ifEmpty { listOf("ไม่พบ") }}
            - ช่องโหว่ CVE: ${report.reputation.vulns.ifEmpty { listOf("ไม่พบ") }}
            - สถานะประเมินเบื้องต้น: ${summary.verdict.badgeTh} — ${summary.detail}
        """.trimIndent()
    }

    private fun callCustomGeminiRest(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        prompt: String,
        attachments: List<ChatAttachment>
    ): String {
        require(apiKey.isNotBlank()) { "กรุณากรอก Gemini API Key ในเมนูตั้งค่าก่อนใช้งาน" }
        val cleanBase = baseUrl.ifBlank { "https://generativelanguage.googleapis.com" }.trimEnd('/')
        val url = "$cleanBase/v1beta/models/$modelId:generateContent?key=$apiKey"

        val parts = JSONArray()
        attachments.forEach { att ->
            if (att.extractedText == null && att.bytes.isNotEmpty()) {
                parts.put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", att.mimeType.ifBlank { "application/octet-stream" })
                            .put("data", Base64.encodeToString(att.bytes, Base64.NO_WRAP))
                    )
                )
            }
        }
        parts.put(JSONObject().put("text", prompt))

        val bodyJson = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))

        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Custom Gemini HTTP ${response.code}: ${extractApiError(rawBody)}")
            }
            val json = JSONObject(rawBody)
            val candidates = json.optJSONArray("candidates")
            val contentParts = candidates?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            val text = buildString {
                if (contentParts != null) {
                    for (i in 0 until contentParts.length()) {
                        append(contentParts.optJSONObject(i)?.optString("text").orEmpty())
                    }
                }
            }.trim()
            if (text.isBlank()) throw IllegalStateException("โมเดลไม่ได้ส่งข้อความตอบกลับ")
            return text
        }
    }

    private fun callOpenAiCompatibleRest(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        prompt: String,
        attachments: List<ChatAttachment>
    ): String {
        require(apiKey.isNotBlank()) { "กรุณากรอก API Key ในเมนูตั้งค่าก่อนใช้งาน" }
        val cleanBase = baseUrl.ifBlank { "https://api.openai.com/v1" }.trimEnd('/')
        val url = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"

        val userContent = if (attachments.any { it.isImage && it.bytes.isNotEmpty() }) {
            JSONArray().apply {
                put(JSONObject().put("type", "text").put("text", prompt))
                attachments.filter { it.isImage && it.bytes.isNotEmpty() }.forEach { img ->
                    val b64 = Base64.encodeToString(img.bytes, Base64.NO_WRAP)
                    put(
                        JSONObject()
                            .put("type", "image_url")
                            .put("image_url", JSONObject().put("url", "data:${img.mimeType};base64,$b64"))
                    )
                }
            }
        } else {
            val binaryNotes = attachments
                .filter { !it.isImage && it.extractedText == null }
                .joinToString(", ") { it.displayName }
            if (binaryNotes.isNotBlank()) {
                "$prompt\n\n(หมายเหตุ: แนบไฟล์ไบนารี $binaryNotes — โมเดลปลายทางนี้รองรับข้อความและรูปภาพโดยตรง)"
            } else {
                prompt
            }
        }

        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemPrompt))
            .put(JSONObject().put("role", "user").put("content", userContent))

        val bodyJson = JSONObject()
            .put("model", modelId)
            .put("messages", messages)

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("API HTTP ${response.code}: ${extractApiError(rawBody)}")
            }
            val json = JSONObject(rawBody)
            val text = json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                ?.trim()
                .orEmpty()
            if (text.isBlank()) throw IllegalStateException("โมเดลไม่ได้ส่งข้อความตอบกลับ")
            return text
        }
    }

    private fun callAnthropicRest(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        prompt: String,
        attachments: List<ChatAttachment>
    ): String {
        require(apiKey.isNotBlank()) { "กรุณากรอก Anthropic API Key ในเมนูตั้งค่าก่อนใช้งาน" }
        val cleanBase = baseUrl.ifBlank { "https://api.anthropic.com/v1" }.trimEnd('/')
        val url = if (cleanBase.endsWith("/messages")) cleanBase else "$cleanBase/messages"

        val contentBlocks = JSONArray()
        attachments.forEach { att ->
            if (att.isImage && att.bytes.isNotEmpty()) {
                contentBlocks.put(
                    JSONObject()
                        .put("type", "image")
                        .put(
                            "source",
                            JSONObject()
                                .put("type", "base64")
                                .put("media_type", att.mimeType)
                                .put("data", Base64.encodeToString(att.bytes, Base64.NO_WRAP))
                        )
                )
            } else if (att.mimeType.equals("application/pdf", ignoreCase = true) && att.bytes.isNotEmpty()) {
                contentBlocks.put(
                    JSONObject()
                        .put("type", "document")
                        .put(
                            "source",
                            JSONObject()
                                .put("type", "base64")
                                .put("media_type", "application/pdf")
                                .put("data", Base64.encodeToString(att.bytes, Base64.NO_WRAP))
                        )
                )
            }
        }
        contentBlocks.put(JSONObject().put("type", "text").put("text", prompt))

        val bodyJson = JSONObject()
            .put("model", modelId)
            .put("max_tokens", 2048)
            .put("system", systemPrompt)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", contentBlocks)))

        val request = Request.Builder()
            .url(url)
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Claude HTTP ${response.code}: ${extractApiError(rawBody)}")
            }
            val json = JSONObject(rawBody)
            val arr = json.optJSONArray("content")
            val text = buildString {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i)
                        if (obj?.optString("type") == "text") {
                            append(obj.optString("text"))
                        }
                    }
                }
            }.trim()
            if (text.isBlank()) throw IllegalStateException("โมเดลไม่ได้ส่งข้อความตอบกลับ")
            return text
        }
    }

    private fun extractApiError(rawBody: String): String {
        return runCatching {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: rawBody.take(180)
        }.getOrElse { rawBody.take(180) }
    }

    companion object {
        fun wrapPcmAsWav(
            pcmData: ByteArray,
            sampleRate: Int = 16000,
            channels: Int = 1,
            bitsPerSample: Int = 16
        ): ByteArray {
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = channels * bitsPerSample / 8
            val totalDataLen = pcmData.size + 36
            val out = ByteArrayOutputStream(44 + pcmData.size)
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(totalDataLen)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1.toShort())
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign.toShort())
                putShort(bitsPerSample.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(pcmData.size)
            }
            out.write(header.array())
            out.write(pcmData)
            return out.toByteArray()
        }
    }
}
