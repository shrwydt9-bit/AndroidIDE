/*
 *  This file is part of AndroidIDE.
 *
 *  AndroidIDE is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  AndroidIDE is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *   along with AndroidIDE.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.itsaky.androidide.ai.memory

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.UUID

/**
 * Persistent storage for chat sessions and per-project memory snippets.
 * Uses simple JSON files under the app's `filesDir/ai-memory` so we don't
 * need to add Room or Realm.
 *
 * Data layout:
 * ```
 * filesDir/ai-memory/
 *   sessions/<sessionId>.json     -> ChatSession
 *   sessions/index.json           -> List<ChatSessionMeta> (recent first)
 *   projects/<sha>.json           -> ProjectNotes (key=project absolute path)
 * ```
 */
class ChatMemory(context: Context) {

  private val root = File(context.applicationContext.filesDir, "ai-memory").also { it.mkdirs() }
  private val sessionsDir = File(root, "sessions").also { it.mkdirs() }
  private val projectsDir = File(root, "projects").also { it.mkdirs() }
  private val gson = Gson()

  fun newSession(title: String): ChatSession {
    val s = ChatSession(
      id = UUID.randomUUID().toString(),
      title = title,
      createdAt = System.currentTimeMillis(),
      updatedAt = System.currentTimeMillis(),
      messages = emptyList(),
    )
    save(s)
    upsertIndex(s.toMeta())
    return s
  }

  fun loadSession(id: String): ChatSession? {
    val f = File(sessionsDir, "$id.json")
    if (!f.exists()) return null
    return runCatching { gson.fromJson(f.readText(), ChatSession::class.java) }.getOrNull()
  }

  fun listSessions(): List<ChatSessionMeta> {
    val idx = File(sessionsDir, "index.json")
    if (!idx.exists()) return emptyList()
    return runCatching {
      val type = object : TypeToken<List<ChatSessionMeta>>() {}.type
      gson.fromJson<List<ChatSessionMeta>>(idx.readText(), type) ?: emptyList()
    }.getOrElse { emptyList() }
  }

  fun appendMessage(sessionId: String, message: ChatRecord): ChatSession? {
    val current = loadSession(sessionId) ?: return null
    val updated = current.copy(
      messages = current.messages + message,
      updatedAt = System.currentTimeMillis(),
    )
    save(updated)
    upsertIndex(updated.toMeta())
    return updated
  }

  fun renameSession(sessionId: String, title: String) {
    val current = loadSession(sessionId) ?: return
    val updated = current.copy(title = title, updatedAt = System.currentTimeMillis())
    save(updated)
    upsertIndex(updated.toMeta())
  }

  fun deleteSession(sessionId: String) {
    File(sessionsDir, "$sessionId.json").delete()
    val list = listSessions().filter { it.id != sessionId }
    File(sessionsDir, "index.json").writeText(gson.toJson(list))
  }

  // --- Per-project notes (long-lived memory the agent can read) ---

  fun loadProjectNotes(projectDir: File): ProjectNotes {
    val f = File(projectsDir, projectKey(projectDir) + ".json")
    if (!f.exists()) return ProjectNotes(projectDir.absolutePath, emptyList())
    return runCatching { gson.fromJson(f.readText(), ProjectNotes::class.java) }
      .getOrElse { ProjectNotes(projectDir.absolutePath, emptyList()) }
  }

  fun appendProjectNote(projectDir: File, note: String) {
    val current = loadProjectNotes(projectDir)
    val updated = current.copy(notes = current.notes + note)
    val f = File(projectsDir, projectKey(projectDir) + ".json")
    f.writeText(gson.toJson(updated))
  }

  private fun save(session: ChatSession) {
    File(sessionsDir, "${session.id}.json").writeText(gson.toJson(session))
  }

  private fun upsertIndex(meta: ChatSessionMeta) {
    val current = listSessions().filter { it.id != meta.id }.toMutableList()
    current.add(0, meta)
    File(sessionsDir, "index.json").writeText(gson.toJson(current))
  }

  private fun projectKey(projectDir: File): String =
    projectDir.absolutePath.hashCode().toString()
}
