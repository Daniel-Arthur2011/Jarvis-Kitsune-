package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JarvisDao {
    // Chat History
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC, id ASC")
    fun observeMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearMessages()

    // Project Memory Notes
    @Query("SELECT * FROM user_project_notes ORDER BY updatedAt DESC")
    fun observeProjectNotes(): Flow<List<UserProjectNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProjectNote(note: UserProjectNoteEntity): Long

    @Update
    suspend fun updateProjectNote(note: UserProjectNoteEntity)

    @Query("DELETE FROM user_project_notes WHERE id = :id")
    suspend fun deleteProjectNoteById(id: Long)

    // Custom Commands
    @Query("SELECT * FROM custom_commands ORDER BY createdAt ASC")
    fun observeCustomCommands(): Flow<List<CustomCommandEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomCommand(command: CustomCommandEntity): Long

    @Query("DELETE FROM custom_commands WHERE id = :id")
    suspend fun deleteCustomCommandById(id: Long)

    // Companion Blueprints (BLE Diagnostics, Wear OS / ESP32 / GATT Code)
    @Query("SELECT * FROM companion_blueprints ORDER BY createdAt DESC")
    fun observeBlueprints(): Flow<List<CompanionBlueprintEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlueprint(blueprint: CompanionBlueprintEntity): Long

    @Query("DELETE FROM companion_blueprints WHERE id = :id")
    suspend fun deleteBlueprintById(id: Long)
}
