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
import java.io.File

class ListFilesTool : Tool {
  override val name = "list_files"
  override val description = """
    List files and directories at the given path within the project. Set
    `recursive` to `true` to walk subdirectories. Heavy directories like
    `build/` and `.gradle/` are skipped automatically.
  """.trimIndent()

  override val parameters = listOf(
    ToolParameter("path", "Project-relative path. Use '.' for the project root.", required = false),
    ToolParameter("recursive", "'true' to recurse into subdirectories.", required = false),
  )

  override suspend fun execute(args: Map<String, String>, ctx: ToolContext): ToolResult {
    val path = args["path"]?.trim().ifBlankOrNull(".")
    val recursive = args["recursive"]?.equals("true", ignoreCase = true) == true
    return runCatching {
      val target = ctx.safeResolve(path)
      if (!target.exists()) return ToolResult.error("Path not found: $path")
      val list = collect(target, recursive, ctx.projectDir)
      val text = if (list.isEmpty()) "(empty)" else list.joinToString("\n")
      ToolResult.ok("Contents of $path:\n$text")
    }.getOrElse { ToolResult.error("Failed to list $path: ${it.message}") }
  }

  private fun collect(root: File, recursive: Boolean, projectRoot: File): List<String> {
    val out = mutableListOf<String>()
    val walker = if (recursive) root.walkTopDown().maxDepth(MAX_DEPTH) else root.walkTopDown().maxDepth(1)
    walker.forEach { f ->
      if (f == root) return@forEach
      if (IGNORED_DIRS.any { ignored -> f.path.contains("/$ignored/") || f.name == ignored }) return@forEach
      val rel = f.relativeTo(projectRoot).path
      out += if (f.isDirectory) "$rel/" else rel
      if (out.size >= MAX_ENTRIES) return out + "... (truncated)"
    }
    return out
  }

  private fun String?.ifBlankOrNull(default: String): String =
    if (this.isNullOrBlank()) default else this

  companion object {
    private const val MAX_DEPTH = 6
    private const val MAX_ENTRIES = 500
    private val IGNORED_DIRS = setOf("build", ".gradle", ".idea", "node_modules", ".git")
  }
}
