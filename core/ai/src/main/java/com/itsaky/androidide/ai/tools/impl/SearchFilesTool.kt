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

/**
 * Searches the active project for a regex pattern, returning the first
 * [MAX_HITS] matches with `path:line: snippet`. Useful when the agent needs
 * to find where a symbol/string is defined.
 */
class SearchFilesTool : Tool {
  override val name = "search_files"
  override val description = """
    Recursively search the project for a regex pattern. Returns matching
    `path:line: snippet` entries.
  """.trimIndent()

  override val parameters = listOf(
    ToolParameter("regex", "Java regex pattern to match against each line."),
    ToolParameter("path", "Project-relative subdirectory to search (default: project root).", required = false),
    ToolParameter("file_pattern", "Glob to filter file names (e.g. '*.kt').", required = false),
  )

  override suspend fun execute(args: Map<String, String>, ctx: ToolContext): ToolResult {
    val regexStr = args["regex"]?.trim().orEmpty()
    if (regexStr.isEmpty()) return ToolResult.error("Missing required parameter: regex")
    val pattern = runCatching { Regex(regexStr) }
      .getOrElse { return ToolResult.error("Invalid regex: ${it.message}") }
    val subPath = args["path"]?.trim().ifBlankOrNull(".")
    val glob = args["file_pattern"]?.trim()?.takeIf { it.isNotBlank() }

    return runCatching {
      val root = ctx.safeResolve(subPath)
      val hits = mutableListOf<String>()
      val matcher = glob?.let { globToRegex(it) }
      root.walkTopDown().forEach inner@{ f ->
        if (hits.size >= MAX_HITS) return@inner
        if (!f.isFile) return@inner
        if (IGNORED_DIRS.any { f.path.contains("/$it/") }) return@inner
        if (matcher != null && !matcher.matches(f.name)) return@inner
        if (f.length() > MAX_FILE_BYTES) return@inner
        runCatching {
          f.useLines { lines ->
            lines.forEachIndexed { idx, line ->
              if (hits.size >= MAX_HITS) return@useLines
              if (pattern.containsMatchIn(line)) {
                val rel = f.relativeTo(ctx.projectDir).path
                hits += "$rel:${idx + 1}: ${line.trim().take(200)}"
              }
            }
          }
        }
      }
      if (hits.isEmpty()) ToolResult.ok("No matches.")
      else ToolResult.ok("Matches:\n" + hits.joinToString("\n"))
    }.getOrElse { ToolResult.error("Search failed: ${it.message}") }
  }

  private fun globToRegex(glob: String): Regex {
    val sb = StringBuilder("^")
    for (c in glob) when (c) {
      '*' -> sb.append(".*")
      '?' -> sb.append('.')
      '.' -> sb.append("\\.")
      else -> sb.append(Regex.escape(c.toString()))
    }
    sb.append('$')
    return Regex(sb.toString())
  }

  private fun String?.ifBlankOrNull(default: String): String =
    if (this.isNullOrBlank()) default else this

  companion object {
    private const val MAX_HITS = 200
    private const val MAX_FILE_BYTES = 1024 * 1024L
    private val IGNORED_DIRS = setOf("build", ".gradle", ".idea", "node_modules", ".git")
  }
}
