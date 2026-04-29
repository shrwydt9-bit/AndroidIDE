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

class ReadFileTool : Tool {
  override val name = "read_file"
  override val description = "Read the full contents of a UTF-8 text file from the active project."
  override val parameters = listOf(
    ToolParameter("path", "Project-relative path of the file to read."),
  )

  override suspend fun execute(args: Map<String, String>, ctx: ToolContext): ToolResult {
    val path = args["path"]?.trim().orEmpty()
    if (path.isEmpty()) return ToolResult.error("Missing required parameter: path")
    return runCatching {
      val target = ctx.safeResolve(path)
      if (!target.exists()) return ToolResult.error("File not found: $path")
      if (target.isDirectory) return ToolResult.error("Path is a directory: $path")
      val text = target.readText()
      val trimmed = if (text.length > MAX_BYTES) text.substring(0, MAX_BYTES) +
        "\n... (truncated, ${text.length - MAX_BYTES} bytes omitted)" else text
      ToolResult.ok("File ${target.relativeTo(ctx.projectDir)}:\n$trimmed")
    }.getOrElse { ToolResult.error("Failed to read $path: ${it.message}") }
  }

  companion object {
    private const val MAX_BYTES = 64 * 1024
  }
}
