package com.androgent.nova.memory

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.androgent.nova.agent.LocalMemoryPort
import com.androgent.nova.tools.LocalTool
import com.androgent.nova.tools.ParameterType
import com.androgent.nova.tools.ToolCategory
import com.androgent.nova.tools.ToolDefinition
import com.androgent.nova.tools.ToolParameter
import com.androgent.nova.tools.ToolResult
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "conversations")
data class ConversationEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user" | "assistant"
    val content: String,
    val toolUsed: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class NoteEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders")
data class ReminderEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val done: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "preferences")
data class PreferenceEntry(
    @PrimaryKey val key: String,
    val value: String
)

@Dao
interface NovaMemoryDao {
    @Query("SELECT * FROM conversations ORDER BY timestampMs ASC")
    fun observeConversations(): Flow<List<ConversationEntry>>

    @Query("SELECT * FROM conversations ORDER BY timestampMs DESC LIMIT :limit")
    suspend fun getRecentConversations(limit: Int = 8): List<ConversationEntry>

    @Insert
    suspend fun insertConversation(entry: ConversationEntry)

    @Query("DELETE FROM conversations")
    suspend fun clearConversations()

    @Query("SELECT * FROM notes ORDER BY createdAtMs DESC")
    fun observeNotes(): Flow<List<NoteEntry>>

    @Query("SELECT * FROM notes ORDER BY createdAtMs DESC")
    suspend fun getAllNotes(): List<NoteEntry>

    @Insert
    suspend fun insertNote(note: NoteEntry): Long

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNote(id: Long)

    @Query("DELETE FROM notes")
    suspend fun clearNotes()

    @Query("SELECT * FROM reminders ORDER BY createdAtMs DESC")
    fun observeReminders(): Flow<List<ReminderEntry>>

    @Query("SELECT * FROM reminders ORDER BY createdAtMs DESC")
    suspend fun getAllReminders(): List<ReminderEntry>

    @Insert
    suspend fun insertReminder(reminder: ReminderEntry): Long

    @Query("UPDATE reminders SET done = :done WHERE id = :id")
    suspend fun markReminderDone(id: Long, done: Boolean)

    @Query("DELETE FROM reminders")
    suspend fun clearReminders()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putPreference(entry: PreferenceEntry)

    @Query("SELECT value FROM preferences WHERE `key` = :key LIMIT 1")
    suspend fun getPreference(key: String): String?

    @Query("DELETE FROM preferences")
    suspend fun clearPreferences()
}

@Database(
    entities = [ConversationEntry::class, NoteEntry::class, ReminderEntry::class, PreferenceEntry::class],
    version = 1,
    exportSchema = false
)
abstract class NovaMemoryDatabase : RoomDatabase() {
    abstract fun dao(): NovaMemoryDao

    companion object {
        @Volatile
        private var INSTANCE: NovaMemoryDatabase? = null

        fun getInstance(context: Context): NovaMemoryDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NovaMemoryDatabase::class.java,
                    "androgent_nova_memory.db"
                ).build().also { INSTANCE = it }
            }
    }
}

@Serializable
data class ExportedMemorySnapshot(
    val exportedAtMs: Long,
    val notes: List<String>,
    val reminders: List<String>,
    val conversationCount: Int
)

class LocalMemoryRepository(private val dao: NovaMemoryDao) : LocalMemoryPort {
    val conversations: Flow<List<ConversationEntry>> = dao.observeConversations()
    val notes: Flow<List<NoteEntry>> = dao.observeNotes()
    val reminders: Flow<List<ReminderEntry>> = dao.observeReminders()

    override suspend fun recordInteraction(userPrompt: String, assistantReply: String, toolUsed: String?) {
        if (userPrompt.isNotBlank()) {
            dao.insertConversation(ConversationEntry(role = "user", content = userPrompt))
        }
        dao.insertConversation(ConversationEntry(role = "assistant", content = assistantReply, toolUsed = toolUsed))
    }

    override suspend fun recallContextSummary(): String {
        val recent = dao.getRecentConversations(4).reversed()
        return recent.joinToString(" | ") { "${it.role}: ${it.content.take(80)}" }
    }

    suspend fun saveNote(content: String): Long = dao.insertNote(NoteEntry(content = content))
    suspend fun deleteNote(id: Long) = dao.deleteNote(id)
    suspend fun saveReminder(title: String): Long = dao.insertReminder(ReminderEntry(title = title))
    suspend fun toggleReminder(id: Long, done: Boolean) = dao.markReminderDone(id, done)

    suspend fun clearConversationHistory() = dao.clearConversations()

    suspend fun wipeAllMemory() {
        dao.clearConversations()
        dao.clearNotes()
        dao.clearReminders()
        dao.clearPreferences()
    }

    suspend fun exportSummaryJson(): String {
        val snapshot = ExportedMemorySnapshot(
            exportedAtMs = System.currentTimeMillis(),
            notes = dao.getAllNotes().map { it.content },
            reminders = dao.getAllReminders().map { it.title },
            conversationCount = dao.getRecentConversations(500).size
        )
        return Json { prettyPrint = true }.encodeToString(snapshot)
    }
}

class SaveNoteTool(private val repository: LocalMemoryRepository) : LocalTool {
    override val definition = ToolDefinition(
        name = "save_note",
        description = "Save a note locally in ANDROGENT's offline Room database",
        category = ToolCategory.MEMORY,
        parameters = listOf(ToolParameter("content", ParameterType.STRING, "Note text"))
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult {
        val content = arguments["content"].orEmpty().trim()
        val id = repository.saveNote(content)
        return ToolResult(definition.name, true, "Saved note #$id: \"$content\"")
    }
}

class CreateReminderTool(private val repository: LocalMemoryRepository) : LocalTool {
    override val definition = ToolDefinition(
        name = "create_reminder",
        description = "Save a local reminder inside ANDROGENT (no cloud sync)",
        category = ToolCategory.MEMORY,
        parameters = listOf(ToolParameter("title", ParameterType.STRING, "Reminder title"))
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult {
        val title = arguments["title"].orEmpty().trim()
        val id = repository.saveReminder(title)
        return ToolResult(definition.name, true, "Created local reminder #$id: \"$title\"")
    }
}
