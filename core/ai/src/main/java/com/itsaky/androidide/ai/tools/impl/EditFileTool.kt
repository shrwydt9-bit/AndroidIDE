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
 * Edits an existing file by replacing the first occurrence of `old_string`
 * with `new_string`. The agent must include enough surrounding context to
 * make `old_string` unique within the target file.
 */
class EditFileTool : Tool {
  override val name = "edit_file"
  override val description = """
    Replace `old_string` with `new_string` in an existing file. The
    `old_string` MUST match the file contents exactly (whitespace included)
    and MUST be unique within the file.
  """.trimIndent()

  override val parameters = listOf(
    ToolParameter("path", "Project-relative path of the file to edit."),
    ToolParameter("old_string", "Exact text snippet to replace."),
    ToolParameter("new_string", "Replacement text."),
  )

  override suspend fun execute(args: Map<String, String>, ctx: ToolContext): ToolResult {
    val path = args["path"]?.trim().orEmpty()
    val oldStr = args["old_string"] ?: ""
    val newStr = args["new_string"] ?: ""
    if (path.isEmpty()) return ToolResult.error("Missing required parameter: path")
    if (oldStr.isEmpty()) return ToolResult.error("Missing required parameter: old_string")

    return runCatching {
      val target = ctx.safeResolve(path)
      if (!target.exists()) return ToolResult.error("File not found: $path")
      val text = target.readText()
      val first = text.indexOf(oldStr)
      if (first < 0) return ToolResult.error("old_string not found in $path")
      val second = text.indexOf(oldStr, first + 1)
      if (second >= 0) return ToolResult.error("old_string is not unique in $path; add more context")
      val updated = text.substring(0, first) + newStr + text.substring(first + oldStr.length)
      target.writeText(updated)
      ToolResult.ok("Edited ${target.relativeTo(ctx.projectDir)} (-${oldStr.length}/+${newStr.length} chars)")
    }.getOrElse { ToolResult.error("Failed to edit $path: ${it.message}") }
  }
}
