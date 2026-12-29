package com.example.modules

enum class ModuleAvailability {
    ACTIVE,
    ARCHITECTURE_READY
}

enum class ModuleId {
    PROJECT_MEMORY,
    CUSTOM_COMMANDS,
    APP_CONTROL,
    BLUETOOTH_BRIDGE,
    SMARTWATCH_HRYFINE,
    PHYSICAL_REACTOR
}

/**
 * Contrato base para todos os módulos do JARVIS — IRON KITSUNE MARK I.
 * Novos módulos de hardware ou automação devem implementar esta interface.
 */
interface JarvisModule {
    val id: ModuleId
    val name: String
    val subtitle: String
    val availability: ModuleAvailability
    val technicalSpec: String
    val requiredPermissions: String
}

interface BluetoothTransportContract : JarvisModule {
    val isConnected: Boolean
}

interface SmartwatchBridgeContract : JarvisModule {
    val targetDeviceFamily: String
}

interface PhysicalReactorContract : JarvisModule {
    val supportedProtocol: String
}

data class ModularSlot(
    override val id: ModuleId,
    override val name: String,
    override val subtitle: String,
    override val availability: ModuleAvailability,
    override val technicalSpec: String,
    override val requiredPermissions: String
) : JarvisModule

class UnconnectedHryFineModule : SmartwatchBridgeContract {
    override val id = ModuleId.SMARTWATCH_HRYFINE
    override val name = "Protocolo Proprietário HryFine"
    override val subtitle = "Firmware fechado • Inspecione UUIDs reais na aba BLE Lab"
    override val availability = ModuleAvailability.ARCHITECTURE_READY
    override val targetDeviceFamily = "HryFine BLE"
    override val technicalSpec =
        "Relógios genéricos HryFine usam firmware fechado sem permissão para instalar apps externos ou remover apps de sistema. Use a aba BLE Lab para escanear os serviços GATT realmente expostos pelo seu relógio e gerar um perfil companion honesto."
    override val requiredPermissions =
        "BLUETOOTH_SCAN e BLUETOOTH_CONNECT (já integrados no BLE Lab)."
}

class UnconnectedPhysicalReactorModule : PhysicalReactorContract {
    override val id = ModuleId.PHYSICAL_REACTOR
    override val name = "Reator Físico IRON KITSUNE"
    override val subtitle = "Gere firmware ESP32 na aba BLE Lab • Hardware ausente"
    override val availability = ModuleAvailability.ARCHITECTURE_READY
    override val supportedProtocol = "JSON compacto via BLE UART / Wi-Fi local (ESP32)"
    override val technicalSpec =
        "Interface PhysicalReactorContract pronta para enviar os estados reais do assistente (AGUARDANDO, OUVINDO, PENSANDO, RESPONDENDO). Você pode gerar código inicial ESP32 na aba BLE Lab."
    override val requiredPermissions =
        "BLUETOOTH_CONNECT (BLE) ou rede local (HTTP/WebSocket) conforme o controlador escolhido."
}

object JarvisModuleRegistry {
    val activeModules: List<JarvisModule> = listOf(
        ModularSlot(
            id = ModuleId.PROJECT_MEMORY,
            name = "Memória de Projetos",
            subtitle = "Salva localmente e usada como contexto pelo Gemini",
            availability = ModuleAvailability.ACTIVE,
            technicalSpec = "Banco de dados Room (tabela user_project_notes). Notas cadastradas são anexadas automaticamente às instruções de sistema enviadas ao modelo.",
            requiredPermissions = "Nenhuma permissão adicional necessária (armazenamento interno privado)."
        ),
        ModularSlot(
            id = ModuleId.CUSTOM_COMMANDS,
            name = "Comandos Personalizados",
            subtitle = "Atalhos rápidos que disparam prompts reais",
            availability = ModuleAvailability.ACTIVE,
            technicalSpec = "Banco de dados Room (tabela custom_commands). Aparecem na tela principal e enviam comandos diretamente ao motor Gemini.",
            requiredPermissions = "Nenhuma permissão adicional necessária."
        ),
        ModularSlot(
            id = ModuleId.APP_CONTROL,
            name = "Controle de Aplicativos Android",
            subtitle = "Atalhos reais via Intents oficiais do Android",
            availability = ModuleAvailability.ACTIVE,
            technicalSpec = "Usa Intents nativas do Android (Configurações, Bluetooth, Alarme, Calculadora e Navegador) respeitando a privacidade de pacotes do Android 14.",
            requiredPermissions = "Nenhuma permissão perigosa (compatível com políticas do Google Play)."
        ),
        ModularSlot(
            id = ModuleId.BLUETOOTH_BRIDGE,
            name = "Scanner BLE & Inspetor GATT (BLE Lab)",
            subtitle = "Escaneia dispositivos reais e lê UUIDs, bateria e firmware expostos",
            availability = ModuleAvailability.ACTIVE,
            technicalSpec = "Implementado via BluetoothLeScanner e BluetoothGatt nativos do Android. Suporta envio real de Immediate Alert (0x1802) quando o dispositivo expõe essa característica.",
            requiredPermissions = "BLUETOOTH_SCAN (neverForLocation) e BLUETOOTH_CONNECT no Android 12–14+."
        )
    )

    val futureModules: List<JarvisModule> = listOf(
        UnconnectedHryFineModule(),
        UnconnectedPhysicalReactorModule()
    )
}
