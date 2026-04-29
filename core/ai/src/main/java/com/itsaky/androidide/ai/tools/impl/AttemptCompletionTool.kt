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

package com.itsaky.androidide.ai.tools.impl

import com.itsaky.androidide.ai.tools.Tool
import com.itsaky.androidide.ai.tools.ToolContext
import com.itsaky.androidide.ai.tools.ToolParameter
import com.itsaky.androidide.ai.tools.ToolResult

/**
 * The agent calls this tool when it believes the user's request is fully
 * satisfied. The Agent loop terminates after this tool runs.
 */
class AttemptCompletionTool : Tool {
  override val name = "attempt_completion"
  override val description = """
    Signal that the user's task is complete. Provide a short final summary
    of what was done. Calling this terminates the agent loop, so make sure
    every previous tool call has succeeded before invoking it.
  """.trimIndent()

  override val parameters = listOf(
    ToolParameter("result", "Final summary message to show the user."),
  )

  override suspend fun execute(args: Map<String, String>, ctx: ToolContext): ToolResult {
    val result = args["result"]?.trim().orEmpty()
    return ToolResult.ok(
      result.ifBlank { "Done." },
      mapOf("completion" to "true"),
    )
  }
}
