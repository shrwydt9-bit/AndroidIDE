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

package com.itsaky.androidide.ai.agent

import com.itsaky.androidide.ai.tools.ToolResult

/** Stream of high-level events emitted by the agent loop for UI consumption. */
sealed class AgentEvent {

  /** Free-form assistant text produced before/around a tool call. */
  data class AssistantText(val role: String, val text: String) : AgentEvent()

  /** Agent invoked a tool. */
  data class ToolStart(val tool: String, val args: Map<String, String>) : AgentEvent()

  /** Tool finished executing. */
  data class ToolEnd(val tool: String, val result: ToolResult) : AgentEvent()

  /** A streaming progress line from a long-running tool (gradle, terminal). */
  data class ToolProgress(val tool: String, val line: String) : AgentEvent()

  /** Agent decided the task is finished. */
  data class Completed(val summary: String, val data: Map<String, String>) : AgentEvent()

  /** Unrecoverable error. */
  data class Error(val message: String) : AgentEvent()
}
