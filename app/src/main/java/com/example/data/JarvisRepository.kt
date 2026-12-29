package com.example.data

import kotlinx.coroutines.flow.Flow

class JarvisRepository(
    private val dao: JarvisDao,
    private val preferences: JarvisPreferences
) {
    val messages: Flow<List<ChatMessageEntity>> = dao.observeMessages()
    val projectNotes: Flow<List<UserProjectNoteEntity>> = dao.observeProjectNotes()
    val customCommands: Flow<List<CustomCommandEntity>> = dao.observeCustomCommands()
    val blueprints: Flow<List<CompanionBlueprintEntity>> = dao.observeBlueprints()
    val settings: Flow<JarvisSettings> = preferences.settingsFlow

    suspend fun saveMessage(role: MessageRole, content: String, isError: Boolean = false): Long {
        return dao.insertMessage(
            ChatMessageEntity(
                role = role.name,
                content = content,
                timestamp = System.currentTimeMillis(),
                isError = isError
            )
        )
    }

    suspend fun clearMessages() = dao.clearMessages()

    suspend fun addProjectNote(title: String, content: String) {
        dao.insertProjectNote(
            UserProjectNoteEntity(
                title = title.trim(),
                content = content.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateProjectNote(note: UserProjectNoteEntity) {
        dao.updateProjectNote(note.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteProjectNote(id: Long) = dao.deleteProjectNoteById(id)

    suspend fun addCustomCommand(label: String, prompt: String) {
        dao.insertCustomCommand(
            CustomCommandEntity(
                label = label.trim(),
                prompt = prompt.trim(),
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCustomCommand(id: Long) = dao.deleteCustomCommandById(id)

    suspend fun saveBlueprint(
        deviceName: String,
        targetPlatform: String,
        title: String,
        content: String
    ) {
        dao.insertBlueprint(
            CompanionBlueprintEntity(
                deviceName = deviceName.trim(),
                targetPlatform = targetPlatform,
                title = title.trim(),
                content = content.trim(),
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteBlueprint(id: Long) = dao.deleteBlueprintById(id)

    suspend fun setSelectedVoice(voiceName: String?) = preferences.setSelectedVoice(voiceName)
    suspend fun setSpeechPitch(pitch: Float) = preferences.setSpeechPitch(pitch)
    suspend fun setSpeechRate(rate: Float) = preferences.setSpeechRate(rate)
    suspend fun setVolumeLevel(volume: Float) = preferences.setVolumeLevel(volume)
    suspend fun setAutoSpeak(enabled: Boolean) = preferences.setAutoSpeak(enabled)
    suspend fun setReactorShape(shape: ReactorShape) = preferences.setReactorShape(shape)
}
