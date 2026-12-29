package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.bluetooth.BleUiState
import com.example.bluetooth.ConnectedDeviceProfile
import com.example.bluetooth.GattConnectionState
import com.example.bluetooth.ScannedBleDevice
import com.example.data.CompanionBlueprintEntity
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
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.JarvisUiState

private val BLUEPRINT_TARGETS = listOf(
    "Diagnóstico BLE",
    "App Wear OS",
    "ESP32 / DIY",
    "Perfil JARVIS"
)

@Composable
fun SmartwatchLabScreen(
    bleState: BleUiState,
    uiState: JarvisUiState,
    blueprints: List<CompanionBlueprintEntity>,
    onScanClick: () -> Unit,
    onStopScanClick: () -> Unit,
    onConnectClick: (String) -> Unit,
    onDisconnectClick: () -> Unit,
    onSendAlertClick: () -> Unit,
    onGenerateBlueprint: (targetPlatform: String, manualDeviceName: String, goal: String) -> Unit,
    onDeleteBlueprint: (Long) -> Unit,
    onClearBleMessages: () -> Unit,
    onClearBlueprintError: () -> Unit,
    onShowInfo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTarget by remember { mutableStateOf(BLUEPRINT_TARGETS.first()) }
    var manualDeviceName by remember { mutableStateOf("") }
    var goalText by remember { mutableStateOf("") }
    var expandServices by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, GraphiteDeep, ObsidianVoid)))
            .widthIn(max = 680.dp)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    text = "BLE & SMARTWATCH LAB",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Leitura BLE GATT real + gerador técnico Wear OS / ESP32",
                    style = MaterialTheme.typography.bodySmall,
                    color = StarkGold
                )
            }
        }

        // Honest technical transparency notice
        item {
            Surface(
                color = GraphiteCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, StarkGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = StarkGold, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Transparência Android: este app escaneia serviços BLE reais e gera código para Wear OS, ESP32 ou integração companion. Por segurança e firmware fechado, nenhum app Android pode regravar o sistema interno de relógios genéricos nem modificar/remover apps de terceiros.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Real BLE Scanner Card
        item {
            Surface(
                color = GraphiteCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GraphiteBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (bleState.isScanning) Icons.Default.BluetoothSearching else Icons.Default.Bluetooth,
                            contentDescription = null,
                            tint = if (bleState.isScanning) ArcOrange else StarkGold
                        )
                        Text(
                            text = "Scanner Bluetooth Low Energy",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = if (bleState.isScanning) onStopScanClick else onScanClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (bleState.isScanning) ArcOrange else CrimsonCore,
                                contentColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ble_scan_button")
                        ) {
                            Icon(
                                imageVector = if (bleState.isScanning) Icons.Default.Stop else Icons.Default.BluetoothSearching,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (bleState.isScanning) "Parar Busca" else "Escanear BLE",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            border = BorderStroke(1.dp, GraphiteBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_bt_settings_button")
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Abrir ajustes Bluetooth",
                                tint = StarkGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    val feedback = bleState.errorMessage ?: bleState.statusMessage
                    if (feedback != null) {
                        Surface(
                            color = if (bleState.errorMessage != null) CrimsonCore.copy(alpha = 0.14f) else GraphiteElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (bleState.errorMessage != null) CrimsonBright.copy(alpha = 0.5f) else GraphiteBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = feedback,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (bleState.errorMessage != null) CrimsonBright else GoldBright,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onClearBleMessages) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close), tint = TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    if (bleState.discoveredDevices.isEmpty() && !bleState.isScanning) {
                        Text(
                            text = "Nenhum dispositivo listado. Toque em Escanear BLE para buscar smartwatches ou placas próximas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    } else if (bleState.discoveredDevices.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            bleState.discoveredDevices.take(12).forEach { device ->
                                DiscoveredDeviceRow(
                                    device = device,
                                    onConnectClick = { onConnectClick(device.address) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Connected GATT Inspector
        bleState.connectedProfile?.let { profile ->
            item {
                ConnectedProfileCard(
                    profile = profile,
                    connectionState = bleState.connectionState,
                    expanded = expandServices,
                    onToggleExpand = { expandServices = !expandServices },
                    onDisconnectClick = onDisconnectClick,
                    onSendAlertClick = onSendAlertClick
                )
            }
        }

        // Gemini Companion Blueprint / Compatibility Generator
        item {
            Surface(
                color = GraphiteCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, StarkGold.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = GoldBright)
                        Text(
                            text = "Gerador Técnico Gemini",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    Text(
                        text = if (bleState.connectedProfile != null) {
                            "Fonte ativa: leitura GATT real de ${bleState.connectedProfile.name}"
                        } else {
                            "Modo manual (conecte um dispositivo BLE acima para usar dados reais)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bleState.connectedProfile != null) StatusActiveGreen else TextMuted
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BLUEPRINT_TARGETS) { target ->
                            FilterChip(
                                selected = selectedTarget == target,
                                onClick = { selectedTarget = target },
                                label = { Text(target, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StarkGold.copy(alpha = 0.2f),
                                    selectedLabelColor = GoldBright
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    if (bleState.connectedProfile == null) {
                        OutlinedTextField(
                            value = manualDeviceName,
                            onValueChange = { manualDeviceName = it },
                            label = { Text("Modelo / família do dispositivo (ex: HryFine, Wear OS, ESP32)") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = StarkGold,
                                unfocusedBorderColor = GraphiteBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = goalText,
                        onValueChange = { goalText = it },
                        label = { Text("Função desejada (ex: alerta de bateria, controle do reator)") },
                        minLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ArcOrange,
                            unfocusedBorderColor = GraphiteBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("blueprint_goal_input")
                    )

                    uiState.blueprintError?.let { err ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(err, style = MaterialTheme.typography.bodySmall, color = CrimsonBright, modifier = Modifier.weight(1f))
                            IconButton(onClick = onClearBlueprintError) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close), tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Button(
                        onClick = { onGenerateBlueprint(selectedTarget, manualDeviceName, goalText) },
                        enabled = !uiState.isGeneratingBlueprint,
                        colors = ButtonDefaults.buttonColors(containerColor = StarkGold, contentColor = ObsidianVoid),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_blueprint_button")
                    ) {
                        if (uiState.isGeneratingBlueprint) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ObsidianVoid)
                            Spacer(Modifier.width(8.dp))
                            Text("Analisando com Gemini…", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Gerar Diagnóstico / Código", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    AnimatedVisibility(visible = uiState.streamingBlueprint.isNotEmpty()) {
                        Surface(
                            color = GraphiteDeep,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ArcOrange.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = uiState.streamingBlueprint,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Saved Blueprints History
        if (blueprints.isNotEmpty()) {
            item {
                Text(
                    text = "BLUEPRINTS SALVOS (${blueprints.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = StarkGold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(blueprints, key = { it.id }) { blueprint ->
                SavedBlueprintCard(
                    blueprint = blueprint,
                    onCopyClick = {
                        copyText(context, blueprint.content)
                        onShowInfo("Blueprint copiado para a área de transferência.")
                    },
                    onDeleteClick = { onDeleteBlueprint(blueprint.id) }
                )
            }
        }
    }
}

@Composable
private fun DiscoveredDeviceRow(
    device: ScannedBleDevice,
    onConnectClick: () -> Unit
) {
    Surface(
        color = GraphiteElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, GraphiteBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${device.address} • ${device.rssi} dBm",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            OutlinedButton(
                onClick = onConnectClick,
                border = BorderStroke(1.dp, StarkGold.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Ler GATT", style = MaterialTheme.typography.labelSmall, color = GoldBright)
            }
        }
    }
}

@Composable
private fun ConnectedProfileCard(
    profile: ConnectedDeviceProfile,
    connectionState: GattConnectionState,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onDisconnectClick: () -> Unit,
    onSendAlertClick: () -> Unit
) {
    Surface(
        color = GraphiteCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StatusActiveGreen.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.BluetoothConnected, contentDescription = null, tint = StatusActiveGreen)
                    Column {
                        Text(profile.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = "${profile.address} • ${connectionState.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusActiveGreen
                        )
                    }
                }
                IconButton(onClick = onDisconnectClick) {
                    Icon(Icons.Default.LinkOff, contentDescription = "Desconectar", tint = CrimsonBright)
                }
            }

            // Real Exposed Standard Fields
            Text(
                text = "Fabricante: ${profile.manufacturer ?: "Não exposto"}  •  Modelo: ${profile.modelNumber ?: "Não exposto"}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Text(
                text = "Firmware: ${profile.firmwareRevision ?: "Não exposto"}  •  Hardware: ${profile.hardwareRevision ?: "Não exposto"}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                profile.batteryPercent?.let { pct ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = GoldBright, modifier = Modifier.size(16.dp))
                        Text("$pct%", style = MaterialTheme.typography.labelMedium, color = GoldBright)
                    }
                }
                if (profile.supportsImmediateAlert) {
                    OutlinedButton(
                        onClick = onSendAlertClick,
                        border = BorderStroke(1.dp, ArcOrange),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = ArcOrange, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Alertar (0x1802)", style = MaterialTheme.typography.labelSmall, color = ArcOrange)
                    }
                }
            }

            // Expandable raw GATT services
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Serviços GATT reais (${profile.services.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = StarkGold
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = StarkGold
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    profile.services.forEach { svc ->
                        Surface(
                            color = GraphiteElevated,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${svc.label} (${svc.uuid})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GoldBright,
                                    fontWeight = FontWeight.Bold
                                )
                                svc.characteristics.forEach { ch ->
                                    Text(
                                        text = "• ${ch.label} [${ch.properties.joinToString("/")}]",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedBlueprintCard(
    blueprint: CompanionBlueprintEntity,
    onCopyClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        color = GraphiteCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, GraphiteBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(blueprint.title, style = MaterialTheme.typography.titleSmall, color = GoldBright)
                    Text(blueprint.deviceName, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
                IconButton(onClick = onCopyClick) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copiar blueprint", tint = StarkGold, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete), tint = CrimsonCore, modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = blueprint.content,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (expanded) "Toque para recolher" else "Toque para ver completo",
                style = MaterialTheme.typography.labelSmall,
                color = ArcOrange
            )
        }
    }
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("JARVIS Blueprint", text))
}
