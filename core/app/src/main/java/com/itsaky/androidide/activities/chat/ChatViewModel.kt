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

package com.itsaky.androidide.activities.chat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.itsaky.androidide.ai.agent.AgentEvent
import com.itsaky.androidide.ai.memory.ChatMemory
import com.itsaky.androidide.ai.memory.ChatRecord
import com.itsaky.androidide.ai.memory.ChatSession
import com.itsaky.androidide.ai.orchestrator.Orchestrator
import com.itsaky.androidide.utils.Environment
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * State holder for [ChatActivity]. Owns the orchestrator coroutine and the
 * persistent chat session backed by [ChatMemory].
 */
class ChatViewModel(application: Application) : AndroidViewModel(application) {

  private val memory = ChatMemory(application)
  private val orchestrator = Orchestrator(application)

  private val _state = MutableStateFlow(ChatUiState())
  val state: StateFlow<ChatUiState> = _state.asStateFlow()

  private var session: ChatSession = memory.newSession("New chat")
  private var runJob: Job? = null

  init {
    _state.update { it.copy(records = session.messages) }
  }

  fun newSession() {
    runJob?.cancel()
    session = memory.newSession("New chat")
    _state.update { ChatUiState(records = session.messages) }
  }

  fun loadSession(id: String) {
    val s = memory.loadSession(id) ?: return
    runJob?.cancel()
    session = s
    _state.update { ChatUiState(records = session.messages) }
  }

  fun sendMessage(text: String) {
    if (text.isBlank() || _state.value.busy) return
    val record = ChatRecord(role = "user", text = text)
    appendRecord(record)

    val projectDir = activeProjectDir()
    runJob = viewModelScope.launch {
      _state.update { it.copy(busy = true, lastApkPath = null) }
      orchestrator.run(text, projectDir).collect { event ->
        handleEvent(event)
      }
      _state.update { it.copy(busy = false) }
    }
  }

  private fun handleEvent(event: AgentEvent) {
    when (event) {
      is AgentEvent.AssistantText -> {
        appendRecord(ChatRecord(role = "assistant", text = event.text))
      }
      is AgentEvent.ToolStart -> {
        appendRecord(
          ChatRecord(
            role = "tool",
            text = "Running ${event.tool}…",
            tool = event.tool,
            toolArgs = event.args,
          ),
        )
      }
      is AgentEvent.ToolEnd -> {
        appendRecord(
          ChatRecord(
            role = "tool",
            text = event.result.output,
            tool = event.tool,
            toolData = event.result.data,
            toolOk = event.result.ok,
          ),
        )
        event.result.data["apk_path"]?.let { apk ->
          _state.update { it.copy(lastApkPath = apk) }
        }
      }
      is AgentEvent.ToolProgress -> {
        // Streamed to UI via state, but we don't persist every progress line.
        _state.update { it.copy(lastProgress = event.line) }
      }
      is AgentEvent.Completed -> {
        appendRecord(ChatRecord(role = "assistant", text = event.summary))
        event.data["apk_path"]?.let { apk ->
          _state.update { it.copy(lastApkPath = apk) }
        }
      }
      is AgentEvent.Error -> {
        appendRecord(ChatRecord(role = "assistant", text = "⚠ ${event.message}"))
      }
    }
  }

  private fun appendRecord(record: ChatRecord) {
    val updated = memory.appendMessage(session.id, record) ?: return
    session = updated
    _state.update { it.copy(records = updated.messages) }
  }

  private fun activeProjectDir(): File {
    val projectsRoot = Environment.PROJECTS_DIR
    if (!projectsRoot.exists()) projectsRoot.mkdirs()
    return projectsRoot
  }
}

/** Immutable UI state used by [ChatActivity]. */
data class ChatUiState(
  val records: List<ChatRecord> = emptyList(),
  val busy: Boolean = false,
  val lastProgress: String? = null,
  val lastApkPath: String? = null,
)
