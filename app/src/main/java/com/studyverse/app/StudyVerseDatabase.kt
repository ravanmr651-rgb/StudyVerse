package com.studyverse.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class StudyNote(
    val id: Long, val title: String, val subject: String, val chapter: String,
    val content: String, val author: String, val createdAt: Long, val saved: Boolean
)
data class StudyGroup(
    val id: Long, val title: String, val description: String,
    val className: String, val kind: String
)
data class ChatMessage(
    val id: Long, val groupId: Long, val sender: String,
    val body: String, val createdAt: Long
)

/**
 * Offline-first persistence. The same repository methods can later be wrapped by
 * a remote repository without changing the Compose screens.
 */
class StudyVerseDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "studyverse.db", null, 1) {

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS messages")
        db.execSQL("DROP TABLE IF EXISTS study_groups")
        db.execSQL("DROP TABLE IF EXISTS notes")
        onCreate(db)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE notes (
            _id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL,
            subject TEXT NOT NULL, chapter TEXT NOT NULL, content TEXT NOT NULL,
            author TEXT NOT NULL, created_at INTEGER NOT NULL, saved INTEGER NOT NULL DEFAULT 0
        )""")
        db.execSQL("""CREATE TABLE study_groups (
            _id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL,
            description TEXT NOT NULL, class_name TEXT NOT NULL, kind TEXT NOT NULL DEFAULT 'group'
        )""")
        db.execSQL("""CREATE TABLE messages (
            _id INTEGER PRIMARY KEY AUTOINCREMENT, group_id INTEGER NOT NULL,
            sender TEXT NOT NULL, body TEXT NOT NULL, created_at INTEGER NOT NULL
        )""")
        seed(db)
    }

    private fun seed(db: SQLiteDatabase) {
        val now = System.currentTimeMillis()
        val groups = listOf(
            arrayOf("Class 10 Science Circle", "Doubts, revision and chapter-wise discussions.", "Class 10", "group"),
            arrayOf("Math Problem Solvers", "Daily practice and step-by-step solutions.", "All classes", "group"),
            arrayOf("Study Buddy · Direct chat", "A local sample one-to-one conversation.", "Class 10", "direct")
        )
        groups.forEach { row ->
            val values = ContentValues().apply {
                put("title", row[0]); put("description", row[1]); put("class_name", row[2]); put("kind", row[3])
            }
            db.insert("study_groups", null, values)
        }
        val notes = listOf(
            arrayOf("Chemical Reactions – Quick Revision", "Science", "Chemical Reactions", "A chemical reaction forms new substances. Look for changes in colour, state, temperature or gas formation. Balance equations by conserving each type of atom.", "StudyVerse Team"),
            arrayOf("Real Numbers – Key Ideas", "Mathematics", "Real Numbers", "The Euclidean division lemma states a = bq + r, where 0 ≤ r < b. The Fundamental Theorem of Arithmetic gives a unique prime factorisation, apart from order.", "StudyVerse Team"),
            arrayOf("Electricity – Formula Sheet", "Science", "Electricity", "Ohm's law: V = IR. Power: P = VI = I²R = V²/R. Series resistances add; for parallel resistors, reciprocals add.", "StudyVerse Team")
        )
        notes.forEach { row ->
            val values = ContentValues().apply {
                put("title", row[0]); put("subject", row[1]); put("chapter", row[2])
                put("content", row[3]); put("author", row[4]); put("created_at", now); put("saved", 0)
            }
            db.insert("notes", null, values)
        }
        val starterMessages = listOf(
            Triple(1L, "Aarav", "Welcome! Share a concept or ask a chapter doubt."),
            Triple(1L, "Mira", "I am revising chemical reactions today."),
            Triple(3L, "Study Buddy", "Hey! Which subject are you studying?")
        )
        starterMessages.forEach { (groupId, sender, body) ->
            val values = ContentValues().apply {
                put("group_id", groupId); put("sender", sender); put("body", body); put("created_at", now)
            }
            db.insert("messages", null, values)
        }
    }

    fun getNotes(search: String = "", savedOnly: Boolean = false): List<StudyNote> {
        val db = readableDatabase
        val where = buildList {
            if (savedOnly) add("saved = 1")
            if (search.isNotBlank()) add("(title LIKE ? OR subject LIKE ? OR chapter LIKE ? OR content LIKE ?)")
        }.joinToString(" AND ").ifBlank { null }
        val args = if (search.isNotBlank()) arrayOf("%$search%", "%$search%", "%$search%", "%$search%") else null
        val result = mutableListOf<StudyNote>()
        db.query("notes", null, where, args, null, null, "created_at DESC").use { c ->
            while (c.moveToNext()) result += StudyNote(
                c.getLong(c.getColumnIndexOrThrow("_id")),
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getString(c.getColumnIndexOrThrow("subject")),
                c.getString(c.getColumnIndexOrThrow("chapter")),
                c.getString(c.getColumnIndexOrThrow("content")),
                c.getString(c.getColumnIndexOrThrow("author")),
                c.getLong(c.getColumnIndexOrThrow("created_at")),
                c.getInt(c.getColumnIndexOrThrow("saved")) == 1
            )
        }
        return result
    }

    fun addNote(title: String, subject: String, chapter: String, content: String, author: String) {
        val values = ContentValues().apply {
            put("title", title.trim()); put("subject", subject.trim()); put("chapter", chapter.trim())
            put("content", content.trim()); put("author", author.trim())
            put("created_at", System.currentTimeMillis()); put("saved", 0)
        }
        writableDatabase.insert("notes", null, values)
    }

    fun deleteNote(id: Long) {
        writableDatabase.delete("notes", "_id = ?", arrayOf(id.toString()))
    }

    fun setSaved(id: Long, saved: Boolean) {
        val values = ContentValues().apply { put("saved", if (saved) 1 else 0) }
        writableDatabase.update("notes", values, "_id = ?", arrayOf(id.toString()))
    }

    fun getGroups(): List<StudyGroup> {
        val result = mutableListOf<StudyGroup>()
        readableDatabase.query("study_groups", null, null, null, null, null, "_id ASC").use { c ->
            while (c.moveToNext()) result += StudyGroup(
                c.getLong(c.getColumnIndexOrThrow("_id")),
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getString(c.getColumnIndexOrThrow("description")),
                c.getString(c.getColumnIndexOrThrow("class_name")),
                c.getString(c.getColumnIndexOrThrow("kind"))
            )
        }
        return result
    }

    fun createGroup(title: String, description: String, className: String) {
        val values = ContentValues().apply {
            put("title", title.trim()); put("description", description.trim())
            put("class_name", className.trim()); put("kind", "group")
        }
        writableDatabase.insert("study_groups", null, values)
    }

    fun getMessages(groupId: Long): List<ChatMessage> {
        val result = mutableListOf<ChatMessage>()
        readableDatabase.query("messages", null, "group_id = ?", arrayOf(groupId.toString()), null, null, "_id ASC").use { c ->
            while (c.moveToNext()) result += ChatMessage(
                c.getLong(c.getColumnIndexOrThrow("_id")),
                c.getLong(c.getColumnIndexOrThrow("group_id")),
                c.getString(c.getColumnIndexOrThrow("sender")),
                c.getString(c.getColumnIndexOrThrow("body")),
                c.getLong(c.getColumnIndexOrThrow("created_at"))
            )
        }
        return result
    }

    fun sendMessage(groupId: Long, sender: String, body: String) {
        val values = ContentValues().apply {
            put("group_id", groupId); put("sender", sender); put("body", body.trim())
            put("created_at", System.currentTimeMillis())
        }
        writableDatabase.insert("messages", null, values)
    }
}
