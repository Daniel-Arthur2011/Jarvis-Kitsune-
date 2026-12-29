package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.VolumeMute
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatMessageEntity
import com.example.data.CustomCommandEntity
import com.example.data.JarvisSettings
import com.example.data.MessageRole
import com.example.data.ReactorShape
import com.example.ui.components.ArcReactorCanvas
import com.example.ui.theme.ArcOrange
import com.example.ui.theme.CrimsonBright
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
import com.example.viewmodel.AssistantStatus
import com.example.viewmodel.JarvisUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CoreConsoleScreen(
    uiState: JarvisUiState,
    messages: List<ChatMessageEntity>,
    customCommands: List<CustomCommandEntity>,
    settings: JarvisSettings,
    onInputTextChanged: (String) -> Unit,
    onSendClick: () -> Unit,
    onMicClick: () -> Unit,
    onStartConversationClick: () -> Unit,
    onStopSpeakingClick: () -> Unit,
    onToggleReactorShape: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSpeakMessage: (String) -> Unit,
    onClearHistoryConfirmed: () -> Unit,
    onExecuteCustomCommand: (String) -> Unit,
    onDismissBanner: () -> Unit,
    onShowInfo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showClearDialog by remember { mutableStateOf(false) }

    val totalItems = messages.size + (if (uiState.streamingReply.isNotEmpty()) 1 else 0)
    LaunchedEffect(totalItems, uiState.streamingReply.length) {
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    val statusLabel = when (uiState.status) {
        AssistantStatus.IDLE -> stringResource(R.string.state_idle)
        AssistantStatus.LISTENING -> stringResource(R.string.state_listening)
        AssistantStatus.THINKING -> stringResource(R.string.state_thinking)
        AssistantStatus.SPEAKING -> stringResource(R.string.state_speaking)
    }

    val statusColor = when (uiState.status) {
        AssistantStatus.IDLE -> StarkGold
        AssistantStatus.LISTENING -> ArcOrange
        AssistantStatus.THINKING -> CrimsonBright
        AssistantStatus.SPEAKING -> GoldBright
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianVoid,
                        GraphiteDeep,
                        ObsidianVoid
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.Center)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact Top HUD Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = StarkGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Live State Pill
                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = { showClearDialog = true },
                    enabled = messages.isNotEmpty(),
                    modifier = Modifier.testTag("clear_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = stringResource(R.string.action_clear_history),
                        tint = if (messages.isNotEmpty()) TextSecondary else TextMuted.copy(alpha = 0.4f)
                    )
                }
            }

            // Central Animated Arc Reactor
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                ArcReactorCanvas(
                    status = uiState.status,
                    shape = settings.reactorShape,
                    rmsLevel = uiState.voiceRmsLevel,
                    onToggleShape = onToggleReactorShape,
                    diameter = 158.dp
                )
            }

            // Partial live transcript when listening
            AnimatedVisibility(
                visible = uiState.isListening || uiState.partialTranscript.isNotBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Text(
                    text = uiState.partialTranscript.ifBlank { "Escutando sua voz em português…" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ArcOrange,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            // Primary Action Controls: Start Conversation, Mic, Stop Speech
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onStartConversationClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.isListening) ArcOrange else CrimsonCore,
                        contentColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("start_conversation_button")
                ) {
                    Icon(
                        imageVector = if (uiState.isListening) Icons.Default.GraphicEq else Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (uiState.isListening) {
                            stringResource(R.string.action_cancel_listening)
                        } else {
                            stringResource(R.string.action_start_conversation)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Dedicated Microphone Button
                FilledTonalIconButton(
                    onClick = onMicClick,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (uiState.isListening) ArcOrange.copy(alpha = 0.28f) else GraphiteElevated,
                        contentColor = if (uiState.isListening) ArcOrange else StarkGold
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mic_button")
                ) {
                    Icon(
                        imageVector = if (uiState.isListening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = stringResource(R.string.action_microphone)
                    )
                }

                // Stop Speech Button (active during speech playback)
                OutlinedButton(
                    onClick = onStopSpeakingClick,
                    enabled = uiState.isSpeaking,
                    border = BorderStroke(
                        1.dp,
                        if (uiState.isSpeaking) GoldBright else GraphiteBorder
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("stop_speech_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = stringResource(R.string.action_stop_speaking),
                        tint = if (uiState.isSpeaking) GoldBright else TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Compact Volume Bar directly accessible from Main Screen
            Surface(
                color = GraphiteCard.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, GraphiteBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            onVolumeChange(if (settings.volumeLevel > 0.05f) 0f else 0.85f)
                        },
                        modifier = Modifier.testTag("mute_volume_button")
                    ) {
                        Icon(
                            imageVector = if (settings.volumeLevel <= 0.05f) {
                                Icons.Outlined.VolumeMute
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = stringResource(R.string.volume_label),
                            tint = if (settings.volumeLevel <= 0.05f) TextMuted else StarkGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Slider(
                        value = settings.volumeLevel,
                        onValueChange = onVolumeChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = GoldBright,
                            activeTrackColor = ArcOrange,
                            inactiveTrackColor = GraphiteBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("volume_slider")
                    )
                    Text(
                        text = "${(settings.volumeLevel * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }

            // Quick Custom Commands Strip (only shown when user has created real commands)
            if (customCommands.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(customCommands, key = { it.id }) { cmd ->
                        Surface(
                            color = GraphiteElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, StarkGold.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { onExecuteCustomCommand(cmd.prompt) }
                                .testTag("quick_cmd_${cmd.id}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = cmd.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GoldBright,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Error / Info Banner
            val bannerText = uiState.errorBanner ?: uiState.infoBanner
            val isErrorBanner = uiState.errorBanner != null
            AnimatedVisibility(visible = bannerText != null) {
                if (bannerText != null) {
                    Surface(
                        color = if (isErrorBanner) CrimsonCore.copy(alpha = 0.16f) else StarkGold.copy(alpha = 0.12f),
                        border = BorderStroke(
                            1.dp,
                            if (isErrorBanner) CrimsonBright.copy(alpha = 0.6f) else StarkGold.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isErrorBanner) CrimsonBright else GoldBright,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissBanner,
                                modifier = Modifier.testTag("dismiss_banner_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Conversation History
            Surface(
                color = GraphiteDeep.copy(alpha = 0.7f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GraphiteBorder),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (messages.isEmpty() && uiState.streamingReply.isEmpty()) {
                    EmptyConsoleState(
                        reactorShape = settings.reactorShape,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("message_history_list")
                    ) {
                        items(messages, key = { it.id }) { message ->
                            MessageBubble(
                                message = message,
                                onSpeakClick = { onSpeakMessage(message.content) },
                                onCopyClick = {
                                    copyToClipboard(context, message.content)
                                    onShowInfo("Resposta copiada.")
                                }
                            )
                        }
                        if (uiState.streamingReply.isNotEmpty()) {
                            item(key = "streaming_reply") {
                                StreamingMessageBubble(text = uiState.streamingReply)
                            }
                        }
                    }
                }
            }

            // Text Input Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = uiState.inputText,
                    onValueChange = onInputTextChanged,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.input_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StarkGold,
                        unfocusedBorderColor = GraphiteBorder,
                        focusedContainerColor = GraphiteCard,
                        unfocusedContainerColor = GraphiteCard,
                        cursorColor = GoldBright
                    ),
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSendClick() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_text_input")
                )

                val canSend = uiState.inputText.isNotBlank() && uiState.status != AssistantStatus.THINKING
                FilledTonalIconButton(
                    onClick = onSendClick,
                    enabled = canSend,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (canSend) StarkGold else GraphiteElevated,
                        contentColor = if (canSend) ObsidianVoid else TextMuted,
                        disabledContainerColor = GraphiteElevated,
                        disabledContentColor = TextMuted
                    ),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("send_message_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.action_send)
                    )
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = GraphiteCard,
            title = {
                Text(
                    text = stringResource(R.string.confirm_clear_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.confirm_clear_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearHistoryConfirmed()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonCore)
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel), color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun EmptyConsoleState(
    reactorShape: ReactorShape,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = StarkGold.copy(alpha = 0.7f),
            modifier = Modifier.size(32.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.empty_chat_title),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.empty_chat_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        val modeText = if (reactorShape == ReactorShape.TRIANGULAR) "Núcleo Triangular" else "Núcleo Circular"
        Text(
            text = "$modeText • Toque no reator para alternar",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessageEntity,
    onSpeakClick: () -> Unit,
    onCopyClick: () -> Unit
) {
    val isUser = message.role == MessageRole.USER.name
    val timeText = remember(message.timestamp) {
        SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR")).format(Date(message.timestamp))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = when {
                isUser -> GraphiteElevated
                message.isError -> CrimsonCore.copy(alpha = 0.14f)
                else -> GraphiteCard
            },
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (isUser) 14.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 14.dp
            ),
            border = BorderStroke(
                1.dp,
                when {
                    isUser -> StarkGold.copy(alpha = 0.45f)
                    message.isError -> CrimsonBright.copy(alpha = 0.6f)
                    else -> CrimsonCore.copy(alpha = 0.45f)
                }
            ),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isUser) "VOCÊ" else "JARVIS",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) GoldBright else if (message.isError) CrimsonBright else ArcOrange,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
                if (!isUser && !message.isError) {
                    Row(
                        modifier = Modifier.padding(top = 2.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(
                            onClick = onSpeakClick,
                            modifier = Modifier.testTag("speak_message_${message.id}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = stringResource(R.string.action_replay_speech),
                                tint = StarkGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onCopyClick,
                            modifier = Modifier.testTag("copy_message_${message.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = stringResource(R.string.action_copy_text),
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingMessageBubble(text: String) {
    Surface(
        color = GraphiteCard,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 4.dp),
        border = BorderStroke(1.dp, ArcOrange.copy(alpha = 0.65f)),
        modifier = Modifier.widthIn(max = 460.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = "JARVIS • TRANSMITINDO",
                style = MaterialTheme.typography.labelSmall,
                color = ArcOrange,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("JARVIS", text))
}
