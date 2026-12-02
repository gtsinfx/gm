package com.example.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aiSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "geoasn_ai_settings"
)

enum class AiProviderType(
    val titleTh: String,
    val subtitleTh: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val requiresKey: Boolean
) {
    FIREBASE_GEMINI(
        titleTh = "Gemini ในตัว (แนะนำ — ไม่ต้องใช้คีย์)",
        subtitleTh = "เชื่อมต่อผ่าน Firebase App Check ปลอดภัยและใช้งานได้ทันที",
        defaultBaseUrl = "",
        defaultModel = "gemini-3.8-flash",
        requiresKey = false
    ),
    CUSTOM_GEMINI(
        titleTh = "Gemini API Key ส่วนตัว",
        subtitleTh = "ใช้คีย์ Google AI Studio ของคุณเองผ่าน REST Endpoint",
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        defaultModel = "gemini-2.5-flash",
        requiresKey = true
    ),
    OPENAI(
        titleTh = "OpenAI (ChatGPT)",
        subtitleTh = "เรียกใช้โมเดล GPT ผ่าน OpenAI API Key",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        requiresKey = true
    ),
    ANTHROPIC(
        titleTh = "Anthropic (Claude)",
        subtitleTh = "เรียกใช้โมเดล Claude ผ่าน Anthropic API Key",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-3-7-sonnet-latest",
        requiresKey = true
    ),
    CUSTOM_ENDPOINT(
        titleTh = "Custom Endpoint (OpenAI-Compatible)",
        subtitleTh = "เชื่อมต่อโมเดลท้องถิ่นหรือผู้ให้บริการอื่น (ระบุ URL และ Key เอง)",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        requiresKey = true
    );

    companion object {
        fun fromRaw(raw: String?): AiProviderType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FIREBASE_GEMINI
    }
}

data class BuiltInGeminiOption(
    val modelId: String,
    val titleTh: String,
    val descriptionTh: String,
    val badgeTh: String? = null
)

val builtInGeminiModels = listOf(
    BuiltInGeminiOption(
        modelId = "gemini-3.8-flash",
        titleTh = "Gemini 3.8 Flash",
        descriptionTh = "รวดเร็ว ฉลาดครบเครื่อง (ค่าเริ่มต้น)",
        badgeTh = "แนะนำ"
    ),
    BuiltInGeminiOption(
        modelId = "gemini-3.5-flash-lite",
        titleTh = "Gemini 3.5 Flash-Lite",
        descriptionTh = "ตอบไวที่สุด ประหยัดและคล่องตัว"
    ),
    BuiltInGeminiOption(
        modelId = "gemini-4-argon",
        titleTh = "Gemini 4 Argon",
        descriptionTh = "วิเคราะห์เชิงลึกและโจทย์ซับซ้อน (ต้องเปิด Billing)"
    ),
    BuiltInGeminiOption(
        modelId = "gemini-4-hydrogen",
        titleTh = "Gemini 4 Hydrogen",
        descriptionTh = "รองรับวิเคราะห์พื้นที่และ Google Maps Grounding"
    )
)

data class AiSettings(
    val provider: AiProviderType = AiProviderType.FIREBASE_GEMINI,
    val builtInModel: String = "gemini-3.8-flash",
    val customModel: String = "",
    val customBaseUrl: String = "",
    val customApiKey: String = ""
) {
    fun effectiveModelId(): String = when (provider) {
        AiProviderType.FIREBASE_GEMINI -> builtInModel.ifBlank { provider.defaultModel }
        else -> customModel.ifBlank { provider.defaultModel }
    }

    fun effectiveBaseUrl(): String = customBaseUrl.ifBlank { provider.defaultBaseUrl }.trimEnd('/')

    fun effectiveDisplayLabel(): String = when (provider) {
        AiProviderType.FIREBASE_GEMINI -> {
            builtInGeminiModels.firstOrNull { it.modelId == builtInModel }?.titleTh ?: builtInModel
        }
        else -> "${provider.name}: ${effectiveModelId()}"
    }

    fun hasValidKeyIfNeeded(): Boolean = !provider.requiresKey || customApiKey.isNotBlank()
}

class AiSettingsRepository(private val context: Context) {

    private object Keys {
        val PROVIDER = stringPreferencesKey("ai_provider")
        val BUILT_IN_MODEL = stringPreferencesKey("built_in_gemini_model")
        val CUSTOM_MODEL = stringPreferencesKey("custom_model")
        val CUSTOM_BASE_URL = stringPreferencesKey("custom_base_url")
        val CUSTOM_API_KEY = stringPreferencesKey("custom_api_key")
    }

    val settingsFlow: Flow<AiSettings> = context.aiSettingsDataStore.data.map { prefs ->
        AiSettings(
            provider = AiProviderType.fromRaw(prefs[Keys.PROVIDER]),
            builtInModel = prefs[Keys.BUILT_IN_MODEL].orEmpty().ifBlank { "gemini-3.8-flash" },
            customModel = prefs[Keys.CUSTOM_MODEL].orEmpty(),
            customBaseUrl = prefs[Keys.CUSTOM_BASE_URL].orEmpty(),
            customApiKey = prefs[Keys.CUSTOM_API_KEY].orEmpty()
        )
    }

    suspend fun saveSettings(settings: AiSettings) {
        context.aiSettingsDataStore.edit { prefs ->
            prefs[Keys.PROVIDER] = settings.provider.name
            prefs[Keys.BUILT_IN_MODEL] = settings.builtInModel.ifBlank { "gemini-3.8-flash" }
            prefs[Keys.CUSTOM_MODEL] = settings.customModel.trim()
            prefs[Keys.CUSTOM_BASE_URL] = settings.customBaseUrl.trim()
            prefs[Keys.CUSTOM_API_KEY] = settings.customApiKey.trim()
        }
    }

    suspend fun clearCustomApiKey() {
        context.aiSettingsDataStore.edit { prefs ->
            prefs.remove(Keys.CUSTOM_API_KEY)
        }
    }
}
