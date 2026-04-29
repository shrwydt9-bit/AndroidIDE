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
 * Surfaces an APK to the UI so the user can install it with one tap. The
 * actual installation intent is launched from the Chat screen because that
 * requires an Activity context; this tool just returns the APK path in
 * [ToolResult.data].
 */
class InstallApkTool : Tool {
  override val name = "install_apk"
  override val description = """
    Surface a built APK file so the user can install it with a single tap.
    Use this only after `gradle_build` succeeded.
  """.trimIndent()

  override val parameters = listOf(
    ToolParameter("path", "Absolute or project-relative path to the APK file."),
  )

  override suspend fun execute(args: Map<String, String>, ctx: ToolContext): ToolResult {
    val raw = args["path"]?.trim().orEmpty()
    if (raw.isEmpty()) return ToolResult.error("Missing required parameter: path")
    val candidate: File = if (raw.startsWith("/")) File(raw) else ctx.safeResolve(raw)
    if (!candidate.exists() || !candidate.isFile) {
      return ToolResult.error("APK not found: $raw")
    }
    if (!candidate.name.endsWith(".apk", ignoreCase = true)) {
      return ToolResult.error("Not an APK file: ${candidate.name}")
    }
    return ToolResult.ok(
      "APK ready to install: ${candidate.absolutePath}",
      mapOf("apk_path" to candidate.absolutePath, "install_request" to "true"),
    )
  }
}
