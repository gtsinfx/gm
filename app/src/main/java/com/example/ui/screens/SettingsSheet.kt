package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.settings.AiProviderType
import com.example.settings.AiSettings
import com.example.settings.builtInGeminiModels
import com.example.ui.theme.BorderBright
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.CyanMuted
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EmeraldBg
import com.example.ui.theme.EmeraldValid
import com.example.ui.theme.MidnightPanel
import com.example.ui.theme.OnCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSettingsBottomSheet(
    currentSettings: AiSettings,
    onSave: (AiSettings) -> Unit,
    onClearKey: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedProvider by remember(currentSettings) { mutableStateOf(currentSettings.provider) }
    var builtInModel by remember(currentSettings) { mutableStateOf(currentSettings.builtInModel) }
    var customModel by remember(currentSettings) { mutableStateOf(currentSettings.customModel) }
    var customBaseUrl by remember(currentSettings) { mutableStateOf(currentSettings.customBaseUrl) }
    var customApiKey by remember(currentSettings) { mutableStateOf(currentSettings.customApiKey) }
    var showKey by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MidnightPanel,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = CyanAccent,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            HorizontalDivider(color = BorderHairline)

            Text(
                text = "1. เลือกผู้ให้บริการ AI",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )

            AiProviderType.entries.forEach { provider ->
                val isSelected = provider == selectedProvider
                Surface(
                    color = if (isSelected) CyanMuted.copy(alpha = 0.35f) else ElevatedSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) CyanAccent else BorderHairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            selectedProvider = provider
                            if (provider != AiProviderType.FIREBASE_GEMINI) {
                                if (customBaseUrl.isBlank() || AiProviderType.entries.any { it.defaultBaseUrl == customBaseUrl }) {
                                    customBaseUrl = provider.defaultBaseUrl
                                }
                                if (customModel.isBlank() || AiProviderType.entries.any { it.defaultModel == customModel }) {
                                    customModel = provider.defaultModel
                                }
                            }
                        }
                        .testTag("provider_option_${provider.name}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isSelected) CyanAccent else TextSecondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = provider.titleTh,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = provider.subtitleTh,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            if (selectedProvider == AiProviderType.FIREBASE_GEMINI) {
                Text(
                    text = "2. เลือกโมเดล Gemini (ไม่ต้องใส่ API Key)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )

                builtInGeminiModels.forEach { option ->
                    val isSelected = option.modelId == builtInModel
                    Surface(
                        color = if (isSelected) ElevatedSurface else MidnightPanel,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) CyanAccent else BorderHairline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { builtInModel = option.modelId }
                            .testTag("gemini_model_${option.modelId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = option.titleTh,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) CyanAccent else TextPrimary
                                    )
                                    if (option.badgeTh != null) {
                                        Surface(
                                            color = EmeraldBg,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = option.badgeTh,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldValid,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = option.descriptionTh,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "เลือกอยู่",
                                    tint = CyanAccent
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "2. ตั้งค่าโมเดลและ API Key (${selectedProvider.name})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )

                val modelPresets = when (selectedProvider) {
                    AiProviderType.OPENAI -> listOf("gpt-4o-mini", "gpt-4o", "o4-mini")
                    AiProviderType.ANTHROPIC -> listOf("claude-3-7-sonnet-latest", "claude-3-5-haiku-latest")
                    AiProviderType.CUSTOM_GEMINI -> listOf("gemini-2.5-flash", "gemini-2.5-pro")
                    else -> listOf("gpt-4o-mini", "llama-3.3-70b-versatile", "deepseek-chat")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    modelPresets.forEach { preset ->
                        FilterChip(
                            selected = customModel == preset,
                            onClick = { customModel = preset },
                            label = { Text(preset) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanMuted,
                                selectedLabelColor = CyanAccent
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = customModel,
                    onValueChange = { customModel = it },
                    label = { Text("ชื่อโมเดล (Model ID)") },
                    placeholder = { Text(selectedProvider.defaultModel) },
                    singleLine = true,
                    colors = settingsTextFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_model_input")
                )

                OutlinedTextField(
                    value = customBaseUrl,
                    onValueChange = { customBaseUrl = it },
                    label = { Text("Base URL") },
                    placeholder = { Text(selectedProvider.defaultBaseUrl) },
                    singleLine = true,
                    colors = settingsTextFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_url_input")
                )

                OutlinedTextField(
                    value = customApiKey,
                    onValueChange = { customApiKey = it },
                    label = { Text("API Key") },
                    placeholder = { Text("วาง API Key ของคุณที่นี่...") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Default.Key, contentDescription = null, tint = CyanAccent)
                    },
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showKey) "ซ่อนคีย์" else "แสดงคีย์"
                            )
                        }
                    },
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    colors = settingsTextFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_api_key_input")
                )

                Surface(
                    color = EmeraldBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "ความปลอดภัย: API Key ที่กรอกจะถูกจัดเก็บเฉพาะในอุปกรณ์เครื่องนี้ผ่าน DataStore เท่านั้น ไม่ถูกส่งหรือฝังไว้ในโค้ดแอป",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (customApiKey.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            customApiKey = ""
                            onClearKey()
                        },
                        border = BorderStroke(1.dp, BorderBright),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_clear_key_button")
                    ) {
                        Text(stringResource(R.string.settings_clear_key), color = TextSecondary)
                    }
                }

                Button(
                    onClick = {
                        onSave(
                            AiSettings(
                                provider = selectedProvider,
                                builtInModel = builtInModel,
                                customModel = customModel.ifBlank { selectedProvider.defaultModel },
                                customBaseUrl = customBaseUrl.ifBlank { selectedProvider.defaultBaseUrl },
                                customApiKey = customApiKey
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanAccent,
                        contentColor = OnCyan
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("settings_save_button")
                ) {
                    Text(stringResource(R.string.settings_save))
                }
            }
        }
    }
}

@Composable
private fun settingsTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CyanAccent,
    unfocusedBorderColor = BorderHairline,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = CyanAccent
)
