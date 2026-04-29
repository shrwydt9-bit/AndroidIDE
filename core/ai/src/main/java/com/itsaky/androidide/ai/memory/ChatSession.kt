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

/** Lightweight data classes serialised to JSON by [ChatMemory]. */

data class ChatSession(
  val id: String,
  val title: String,
  val createdAt: Long,
  val updatedAt: Long,
  val messages: List<ChatRecord>,
) {
  fun toMeta(): ChatSessionMeta = ChatSessionMeta(id, title, createdAt, updatedAt, messages.size)
}

data class ChatSessionMeta(
  val id: String,
  val title: String,
  val createdAt: Long,
  val updatedAt: Long,
  val messageCount: Int,
)

/**
 * One message in a session. We keep both human-friendly text and the
 * structured payload (tool name + args + result data) so the chat UI can
 * re-render exactly what happened — including tool calls — when a session
 * is reopened.
 */
data class ChatRecord(
  /** "user" | "assistant" | "tool" | "system". */
  val role: String,
  val text: String,
  val timestamp: Long = System.currentTimeMillis(),
  val tool: String? = null,
  val toolArgs: Map<String, String>? = null,
  val toolData: Map<String, String>? = null,
  val toolOk: Boolean? = null,
)

data class ProjectNotes(
  val projectPath: String,
  val notes: List<String>,
)
