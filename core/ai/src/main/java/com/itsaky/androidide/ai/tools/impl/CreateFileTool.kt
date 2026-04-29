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

class CreateFileTool : Tool {
  override val name = "create_file"
  override val description = """
    Create a new file at the given path inside the active project, writing the
    provided content. Overwrites the file if it already exists.
  """.trimIndent()

  override val parameters = listOf(
    ToolParameter("path", "Project-relative path of the file to create."),
    ToolParameter("content", "Full UTF-8 contents of the file."),
  )

  override suspend fun execute(args: Map<String, String>, ctx: ToolContext): ToolResult {
    val path = args["path"]?.trim().orEmpty()
    val content = args["content"] ?: ""
    if (path.isEmpty()) return ToolResult.error("Missing required parameter: path")

    return runCatching {
      val target = ctx.safeResolve(path)
      target.parentFile?.mkdirs()
      target.writeText(content)
      ToolResult.ok("Wrote ${content.length} chars to ${target.relativeTo(ctx.projectDir)}")
    }.getOrElse { ToolResult.error("Failed to write $path: ${it.message}") }
  }
}
