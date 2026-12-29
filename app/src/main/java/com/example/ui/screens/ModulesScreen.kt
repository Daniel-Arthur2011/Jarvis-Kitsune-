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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CustomCommandEntity
import com.example.data.UserProjectNoteEntity
import com.example.modules.JarvisModule
import com.example.modules.JarvisModuleRegistry
import com.example.modules.ModuleId
import com.example.modules.SystemAction
import com.example.modules.SystemAppControlHelper
import com.example.ui.theme.ArcOrange
import com.example.ui.theme.CrimsonCore
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GraphiteBorder
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.GraphiteDeep
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarkGold
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusPendingGray
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ModulesScreen(
    projectNotes: List<UserProjectNoteEntity>,
    customCommands: List<CustomCommandEntity>,
    onAddProjectNote: (String, String) -> Unit,
    onUpdateProjectNote: (UserProjectNoteEntity, String, String) -> Unit,
    onDeleteProjectNote: (Long) -> Unit,
    onAddCustomCommand: (String, String) -> Unit,
    onDeleteCustomCommand: (Long) -> Unit,
    onExecuteCustomCommand: (String) -> Unit,
    onSystemActionError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<UserProjectNoteEntity?>(null) }
    var showAddCommandDialog by remember { mutableStateOf(false) }
    var inspectedModule by remember { mutableStateOf<JarvisModule?>(null) }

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
                    text = "MÓDULOS",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Arquitetura modular • Somente integrações reais ativas",
                    style = MaterialTheme.typography.bodySmall,
                    color = StarkGold
                )
            }
        }

        // Section: Active Modules
        item {
            Text(
                text = stringResource(R.string.modules_active_section).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = StatusActiveGreen,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // 1. Project Memory Module (ACTIVE — Room CRUD + injected into Gemini prompt)
        item {
            Surface(
                color = GraphiteCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GraphiteBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Memory, contentDescription = null, tint = StarkGold)
                            Column {
                                Text("Memória de Projetos", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "Usada como contexto real nas respostas do Gemini",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = { showAddNoteDialog = true },
                            modifier = Modifier.testTag("add_project_note_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Adicionar nota de projeto", tint = GoldBright)
                        }
                    }

                    if (projectNotes.isEmpty()) {
                        Text(
                            text = "Nenhuma nota salva ainda. Toque em + para registrar seus projetos (ex: Hardware do Reator, metas do app).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    } else {
                        projectNotes.forEach { note ->
                            Surface(
                                color = GraphiteElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GraphiteBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(note.title, style = MaterialTheme.typography.titleSmall, color = GoldBright)
                                        Text(note.content, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                    IconButton(onClick = { editingNote = note }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Editar nota", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteProjectNote(note.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete), tint = CrimsonCore, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Custom Commands Module (ACTIVE — Room CRUD + run in main console)
        item {
            Surface(
                color = GraphiteCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GraphiteBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = ArcOrange)
                            Column {
                                Text("Comandos Personalizados", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "Atalhos rápidos enviados diretamente ao JARVIS",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = { showAddCommandDialog = true },
                            modifier = Modifier.testTag("add_custom_command_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Adicionar comando", tint = ArcOrange)
                        }
                    }

                    if (customCommands.isEmpty()) {
                        Text(
                            text = "Nenhum comando salvo. Crie atalhos como 'Briefing do Dia' ou 'Revisar Projeto'.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    } else {
                        customCommands.forEach { cmd ->
                            Surface(
                                color = GraphiteElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GraphiteBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cmd.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text(cmd.prompt, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2)
                                    }
                                    IconButton(
                                        onClick = { onExecuteCustomCommand(cmd.prompt) },
                                        modifier = Modifier.testTag("run_command_${cmd.id}")
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.run_command), tint = StarkGold)
                                    }
                                    IconButton(onClick = { onDeleteCustomCommand(cmd.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete), tint = CrimsonCore, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Android App Control (ACTIVE — real Intents)
        item {
            Surface(
                color = GraphiteCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GraphiteBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.SettingsApplications, contentDescription = null, tint = StarkGold)
                        Column {
                            Text("Controle de Aplicativos Android", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "Abre aplicativos e ajustes reais via Intents nativas",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SystemAction.entries) { action ->
                            OutlinedButton(
                                onClick = {
                                    val error = SystemAppControlHelper.launch(context, action)
                                    if (error != null) onSystemActionError(error)
                                },
                                border = BorderStroke(1.dp, StarkGold.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("system_action_${action.name}")
                            ) {
                                Text(action.label, style = MaterialTheme.typography.labelMedium, color = GoldBright)
                            }
                        }
                    }
                }
            }
        }

        // Section: Future Modular Slots (Honest Architecture — NO fake connections)
        item {
            Text(
                text = stringResource(R.string.modules_future_section).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = StatusPendingGray,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        items(JarvisModuleRegistry.futureModules, key = { it.id.name }) { module ->
            FutureModuleCard(
                module = module,
                icon = when (module.id) {
                    ModuleId.BLUETOOTH_BRIDGE -> Icons.Default.Bluetooth
                    ModuleId.SMARTWATCH_HRYFINE -> Icons.Default.Watch
                    ModuleId.PHYSICAL_REACTOR -> Icons.Default.DeveloperBoard
                    else -> Icons.Default.Memory
                },
                onClick = { inspectedModule = module }
            )
        }

        // Section: Safe AI Configuration Guide
        item {
            Text(
                text = stringResource(R.string.modules_security_section).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = StarkGold,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        item {
            Surface(
                color = GraphiteCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, StarkGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = StarkGold)
                        Text(
                            text = "Gemini Seguro via Firebase AI Logic",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "• Nenhuma chave Gemini (API key) é armazenada diretamente no código-fonte.\n" +
                            "• As chamadas usam Firebase AI Logic com proteção Firebase App Check (debug token em desenvolvimento e reCAPTCHA Enterprise em release).\n" +
                            "• Caso você exporte o projeto para outro ambiente, mantenha app/google-services.json fora de repositórios públicos ou vincule ao seu próprio projeto Firebase.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }

    if (showAddNoteDialog || editingNote != null) {
        NoteEditorDialog(
            initialTitle = editingNote?.title.orEmpty(),
            initialContent = editingNote?.content.orEmpty(),
            onDismiss = {
                showAddNoteDialog = false
                editingNote = null
            },
            onSave = { title, content ->
                val current = editingNote
                if (current == null) {
                    onAddProjectNote(title, content)
                } else {
                    onUpdateProjectNote(current, title, content)
                }
                showAddNoteDialog = false
                editingNote = null
            }
        )
    }

    if (showAddCommandDialog) {
        CommandEditorDialog(
            onDismiss = { showAddCommandDialog = false },
            onSave = { label, prompt ->
                onAddCustomCommand(label, prompt)
                showAddCommandDialog = false
            }
        )
    }

    inspectedModule?.let { module ->
        AlertDialog(
            onDismissRequest = { inspectedModule = null },
            containerColor = GraphiteCard,
            title = {
                Text(module.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Estado real: Não conectado (arquitetura preparada)",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArcOrange
                    )
                    Text(
                        text = module.technicalSpec,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = "Permissões futuras: ${module.requiredPermissions}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { inspectedModule = null },
                    colors = ButtonDefaults.buttonColors(containerColor = StarkGold, contentColor = ObsidianVoid)
                ) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }
}

@Composable
private fun FutureModuleCard(
    module: JarvisModule,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        color = GraphiteCard.copy(alpha = 0.78f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GraphiteBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("future_module_${module.id.name}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = StatusPendingGray, modifier = Modifier.size(24.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(module.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(module.subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
            Text(
                text = "SPEC",
                style = MaterialTheme.typography.labelSmall,
                color = StarkGold,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun NoteEditorDialog(
    initialTitle: String,
    initialContent: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var content by remember { mutableStateOf(initialContent) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GraphiteCard,
        title = {
            Text(
                text = if (initialTitle.isEmpty()) "Nova Nota de Projeto" else "Editar Nota",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StarkGold,
                        unfocusedBorderColor = GraphiteBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Detalhes para o JARVIS lembrar") },
                    minLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StarkGold,
                        unfocusedBorderColor = GraphiteBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, content) },
                enabled = title.isNotBlank() && content.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = StarkGold, contentColor = ObsidianVoid)
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = TextSecondary)
            }
        }
    )
}

@Composable
private fun CommandEditorDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GraphiteCard,
        title = {
            Text("Novo Comando Personalizado", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Nome curto (ex: Briefing)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ArcOrange,
                        unfocusedBorderColor = GraphiteBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Comando enviado ao Gemini") },
                    minLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ArcOrange,
                        unfocusedBorderColor = GraphiteBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(label, prompt) },
                enabled = label.isNotBlank() && prompt.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ArcOrange, contentColor = ObsidianVoid)
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = TextSecondary)
            }
        }
    )
}
