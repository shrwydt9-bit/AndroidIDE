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

package com.itsaky.androidide.ai.tools

/**
 * Result of executing a [Tool]. The textual `output` is what the model sees
 * on its next turn; treat it as a "tool message". The optional `data` map
 * carries structured information back to the UI (e.g. an APK path so the
 * Chat screen can render an Install button).
 */
data class ToolResult(
  val ok: Boolean,
  val output: String,
  val data: Map<String, String> = emptyMap(),
) {
  companion object {
    fun ok(output: String, data: Map<String, String> = emptyMap()) = ToolResult(true, output, data)
    fun error(output: String) = ToolResult(false, output)
  }
}

/**
 * A tool the agent can invoke during its loop. Tools must be idempotent
 * given the same arguments and project state; long-running work should
 * stream progress via [ToolContext.onProgress].
 */
interface Tool {
  /** Stable, machine-readable name. Used in tag-based tool calls (e.g. `<read_file>`). */
  val name: String

  /** Human + LLM readable description, included in the system prompt. */
  val description: String

  /**
   * Documented parameters in {name -> short description} form. Rendered into
   * the system prompt so the model knows the contract.
   */
  val parameters: List<ToolParameter>

  /** Whether this tool requires user confirmation before running. */
  val requiresConfirmation: Boolean get() = false

  /** Execute the tool with the parsed arguments. */
  suspend fun execute(args: Map<String, String>, ctx: ToolContext): ToolResult
}

data class ToolParameter(
  val name: String,
  val description: String,
  val required: Boolean = true,
)
