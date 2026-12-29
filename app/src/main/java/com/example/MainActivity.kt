package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.data.JarvisDatabase
import com.example.data.JarvisPreferences
import com.example.data.JarvisRepository
import com.example.ui.screens.CoreConsoleScreen
import com.example.ui.screens.ModulesScreen
import com.example.ui.screens.SmartwatchLabScreen
import com.example.ui.screens.VoiceControlScreen
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GraphiteDeep
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarkGold
import com.example.ui.theme.TextMuted
import com.example.viewmodel.JarvisViewModel
import com.example.viewmodel.JarvisViewModelFactory

enum class JarvisTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    CORE(R.string.nav_core, Icons.Filled.Hub, Icons.Outlined.Hub, "nav_tab_core"),
    VOICE(R.string.nav_voice, Icons.Filled.RecordVoiceOver, Icons.Outlined.RecordVoiceOver, "nav_tab_voice"),
    BLE_LAB(R.string.nav_ble, Icons.Filled.BluetoothSearching, Icons.Outlined.BluetoothSearching, "nav_tab_ble"),
    MODULES(R.string.nav_modules, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "nav_tab_modules")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI, ViewModels, or AI calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val database = JarvisDatabase.getInstance(applicationContext)
        val preferences = JarvisPreferences(applicationContext)
        val repository = JarvisRepository(database.jarvisDao(), preferences)
        val factory = JarvisViewModelFactory(applicationContext, repository)

        setContent {
            JarvisTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ObsidianVoid
                ) {
                    val viewModel: JarvisViewModel = viewModel(factory = factory)
                    JarvisAppRoot(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun JarvisAppRoot(viewModel: JarvisViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val projectNotes by viewModel.projectNotes.collectAsStateWithLifecycle()
    val customCommands by viewModel.customCommands.collectAsStateWithLifecycle()
    val blueprints by viewModel.blueprints.collectAsStateWithLifecycle()
    val bleState by viewModel.bleState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(JarvisTab.CORE) }

    // Return to Core console on system back from secondary tabs
    BackHandler(enabled = currentTab != JarvisTab.CORE) {
        currentTab = JarvisTab.CORE
    }

    val micDeniedMsg = stringResource(R.string.mic_permission_denied)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceListening()
        } else {
            viewModel.showError(micDeniedMsg)
        }
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it }) {
            viewModel.startBleScan()
        } else {
            viewModel.showError("Permissões Bluetooth são necessárias para escanear dispositivos reais.")
        }
    }

    val requestBleScan = remember(context) {
        {
            val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
                )
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            val allGranted = requiredPermissions.all { perm ->
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            }
            if (allGranted) {
                viewModel.startBleScan()
            } else {
                blePermissionLauncher.launch(requiredPermissions)
            }
        }
    }

    val requestVoiceOrToggle = remember(uiState.isListening, context) {
        {
            if (uiState.isListening) {
                viewModel.stopVoiceListening()
            } else {
                val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPermission) {
                    viewModel.startVoiceListening()
                } else {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val useNavRail = maxWidth >= 600.dp

        if (useNavRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .imePadding()
            ) {
                NavigationRail(
                    containerColor = GraphiteDeep,
                    contentColor = StarkGold,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    JarvisTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = GoldBright,
                                selectedTextColor = GoldBright,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted,
                                indicatorColor = GraphiteElevated
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    TabContent(
                        currentTab = currentTab,
                        uiState = uiState,
                        bleState = bleState,
                        messages = messages,
                        projectNotes = projectNotes,
                        customCommands = customCommands,
                        blueprints = blueprints,
                        settings = settings,
                        viewModel = viewModel,
                        onVoiceAction = requestVoiceOrToggle,
                        onBleScanAction = requestBleScan,
                        onNavigateToCore = { currentTab = JarvisTab.CORE }
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = ObsidianVoid,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = GraphiteDeep,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        JarvisTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = GoldBright,
                                    selectedTextColor = GoldBright,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                    indicatorColor = GraphiteElevated
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                ) {
                    TabContent(
                        currentTab = currentTab,
                        uiState = uiState,
                        bleState = bleState,
                        messages = messages,
                        projectNotes = projectNotes,
                        customCommands = customCommands,
                        blueprints = blueprints,
                        settings = settings,
                        viewModel = viewModel,
                        onVoiceAction = requestVoiceOrToggle,
                        onBleScanAction = requestBleScan,
                        onNavigateToCore = { currentTab = JarvisTab.CORE }
                    )
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    currentTab: JarvisTab,
    uiState: com.example.viewmodel.JarvisUiState,
    bleState: com.example.bluetooth.BleUiState,
    messages: List<com.example.data.ChatMessageEntity>,
    projectNotes: List<com.example.data.UserProjectNoteEntity>,
    customCommands: List<com.example.data.CustomCommandEntity>,
    blueprints: List<com.example.data.CompanionBlueprintEntity>,
    settings: com.example.data.JarvisSettings,
    viewModel: JarvisViewModel,
    onVoiceAction: () -> Unit,
    onBleScanAction: () -> Unit,
    onNavigateToCore: () -> Unit
) {
    when (currentTab) {
        JarvisTab.CORE -> CoreConsoleScreen(
            uiState = uiState,
            messages = messages,
            customCommands = customCommands,
            settings = settings,
            onInputTextChanged = viewModel::onInputTextChanged,
            onSendClick = viewModel::sendCurrentInput,
            onMicClick = onVoiceAction,
            onStartConversationClick = onVoiceAction,
            onStopSpeakingClick = viewModel::stopSpeaking,
            onToggleReactorShape = viewModel::toggleReactorShape,
            onVolumeChange = viewModel::setVolumeLevel,
            onSpeakMessage = viewModel::speakMessage,
            onClearHistoryConfirmed = viewModel::clearHistory,
            onExecuteCustomCommand = { prompt -> viewModel.sendMessage(prompt) },
            onDismissBanner = viewModel::clearBanners,
            onShowInfo = viewModel::showInfo
        )

        JarvisTab.VOICE -> VoiceControlScreen(
            uiState = uiState,
            settings = settings,
            onSelectVoice = viewModel::selectVoice,
            onPitchChange = viewModel::setSpeechPitch,
            onRateChange = viewModel::setSpeechRate,
            onVolumeChange = viewModel::setVolumeLevel,
            onAutoSpeakChange = viewModel::setAutoSpeak,
            onTestVoice = viewModel::testSelectedVoice,
            onStopSpeaking = viewModel::stopSpeaking
        )

        JarvisTab.BLE_LAB -> SmartwatchLabScreen(
            bleState = bleState,
            uiState = uiState,
            blueprints = blueprints,
            onScanClick = onBleScanAction,
            onStopScanClick = viewModel::stopBleScan,
            onConnectClick = viewModel::connectBleDevice,
            onDisconnectClick = viewModel::disconnectBleDevice,
            onSendAlertClick = viewModel::sendBleImmediateAlert,
            onGenerateBlueprint = viewModel::generateCompanionBlueprint,
            onDeleteBlueprint = viewModel::deleteBlueprint,
            onClearBleMessages = viewModel::clearBleMessages,
            onClearBlueprintError = viewModel::clearBlueprintError,
            onShowInfo = viewModel::showInfo
        )

        JarvisTab.MODULES -> ModulesScreen(
            projectNotes = projectNotes,
            customCommands = customCommands,
            onAddProjectNote = viewModel::addProjectNote,
            onUpdateProjectNote = viewModel::updateProjectNote,
            onDeleteProjectNote = viewModel::deleteProjectNote,
            onAddCustomCommand = viewModel::addCustomCommand,
            onDeleteCustomCommand = viewModel::deleteCustomCommand,
            onExecuteCustomCommand = { prompt ->
                onNavigateToCore()
                viewModel.sendMessage(prompt)
            },
            onSystemActionError = { msg -> viewModel.showError(msg) }
        )
    }
}
