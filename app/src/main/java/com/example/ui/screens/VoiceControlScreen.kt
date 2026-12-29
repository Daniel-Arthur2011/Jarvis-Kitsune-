package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.JarvisSettings
import com.example.ui.theme.ArcOrange
import com.example.ui.theme.CrimsonCore
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GraphiteBorder
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.GraphiteDeep
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarkGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.JarvisUiState
import com.example.voice.VoiceOption
import java.util.Locale

@Composable
fun VoiceControlScreen(
    uiState: JarvisUiState,
    settings: JarvisSettings,
    onSelectVoice: (String?) -> Unit,
    onPitchChange: (Float) -> Unit,
    onRateChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onTestVoice: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    modifier: Modifier = Modifier
) {
    var ptBrOnly by remember { mutableStateOf(true) }
    val testPhrase = stringResource(R.string.voice_test_phrase)

    val displayedVoices = remember(uiState.availableVoices, ptBrOnly) {
        if (ptBrOnly) {
            uiState.availableVoices.filter { it.isBrazilianPortuguese }
        } else {
            uiState.availableVoices
        }
    }

    val activeVoiceId = settings.selectedVoiceName ?: uiState.preferredVoiceId

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, GraphiteDeep, ObsidianVoid)))
            .widthIn(max = 680.dp)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    text = "VOZ & ÁUDIO",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Síntese nativa Android (TextToSpeech) • Prioridade grave PT-BR",
                    style = MaterialTheme.typography.bodySmall,
                    color = StarkGold
                )
            }
        }

        // Control Card: Test, Interrupt, Auto-speak, Sliders
        item {
            Surface(
                color = GraphiteCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GraphiteBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onTestVoice(testPhrase) },
                            enabled = uiState.isTtsReady,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrimsonCore,
                                contentColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_voice_button")
                        ) {
                            Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.voice_test_button),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        OutlinedButton(
                            onClick = onStopSpeaking,
                            enabled = uiState.isSpeaking,
                            border = BorderStroke(1.dp, if (uiState.isSpeaking) GoldBright else GraphiteBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("voice_stop_speech_button")
                        ) {
                            Icon(
                                Icons.Default.Stop,
                                contentDescription = stringResource(R.string.action_stop_speaking),
                                tint = if (uiState.isSpeaking) GoldBright else TextMuted
                            )
                        }
                    }

                    if (!uiState.isTtsReady) {
                        Text(
                            text = stringResource(R.string.voice_initializing),
                            style = MaterialTheme.typography.bodySmall,
                            color = ArcOrange
                        )
                    }

                    // Auto-speak toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.auto_speak_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Reproduz respostas do Gemini em áudio",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = settings.autoSpeakEnabled,
                            onCheckedChange = onAutoSpeakChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = StarkGold,
                                uncheckedBorderColor = GraphiteBorder
                            ),
                            modifier = Modifier.testTag("auto_speak_switch")
                        )
                    }

                    // Volume Slider
                    LabeledSlider(
                        label = stringResource(R.string.volume_label),
                        valueText = "${(settings.volumeLevel * 100).toInt()}%",
                        value = settings.volumeLevel,
                        range = 0f..1f,
                        onValueChange = onVolumeChange,
                        testTag = "voice_volume_slider"
                    )

                    // Pitch Slider (lower = deeper male voice character)
                    LabeledSlider(
                        label = "${stringResource(R.string.pitch_label)} (Grave ↔ Agudo)",
                        valueText = String.format(Locale.ROOT, "%.2fx", settings.speechPitch),
                        value = settings.speechPitch,
                        range = 0.6f..1.4f,
                        onValueChange = onPitchChange,
                        testTag = "voice_pitch_slider"
                    )

                    // Speech Rate Slider
                    LabeledSlider(
                        label = stringResource(R.string.rate_label),
                        valueText = String.format(Locale.ROOT, "%.2fx", settings.speechRate),
                        value = settings.speechRate,
                        range = 0.6f..1.6f,
                        onValueChange = onRateChange,
                        testTag = "voice_rate_slider"
                    )
                }
            }
        }

        // Voice Filter Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = ptBrOnly,
                    onClick = { ptBrOnly = true },
                    label = { Text(stringResource(R.string.voice_ptbr_only), style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = StarkGold.copy(alpha = 0.2f),
                        selectedLabelColor = GoldBright
                    ),
                    modifier = Modifier.height(48.dp)
                )
                FilterChip(
                    selected = !ptBrOnly,
                    onClick = { ptBrOnly = false },
                    label = { Text("Todas (${uiState.availableVoices.size})", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ArcOrange.copy(alpha = 0.2f),
                        selectedLabelColor = ArcOrange
                    ),
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        if (displayedVoices.isEmpty()) {
            item {
                Surface(
                    color = GraphiteCard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GraphiteBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = TextMuted)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.voice_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        if (ptBrOnly && uiState.availableVoices.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { ptBrOnly = false }) {
                                Text(stringResource(R.string.voice_show_all))
                            }
                        }
                    }
                }
            }
        } else {
            items(displayedVoices, key = { it.id }) { voice ->
                VoiceOptionRow(
                    voice = voice,
                    selected = voice.id == activeVoiceId,
                    onClick = { onSelectVoice(voice.id) }
                )
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = GoldBright
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = GoldBright,
                activeTrackColor = ArcOrange,
                inactiveTrackColor = GraphiteBorder
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun VoiceOptionRow(
    voice: VoiceOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) GraphiteElevated else GraphiteCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) StarkGold else GraphiteBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("voice_option_${voice.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (selected) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = null,
                tint = if (selected) GoldBright else TextMuted,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = voice.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) GoldBright else TextPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = voice.localeTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    if (voice.isLikelyMale) {
                        Text(
                            text = stringResource(R.string.voice_male_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcOrange,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
