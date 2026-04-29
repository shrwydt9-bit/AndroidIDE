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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Builds the active Gradle project by invoking `./gradlew <task>`. After the
 * build finishes, the tool scans the project for produced APKs and surfaces
 * the newest one to the UI via [ToolResult.data] (key `apk_path`) so the
 * Chat screen can render an Install button.
 */
class GradleBuildTool : Tool {
  override val name = "gradle_build"
  override val description = """
    Run a Gradle task in the active project (defaults to `assembleDebug`).
    Returns the combined Gradle log; on success surfaces the produced APK
    path so the user can install it with one tap.
  """.trimIndent()

  override val parameters = listOf(
    ToolParameter("task", "Gradle task name (default: assembleDebug).", required = false),
    ToolParameter("extra_args", "Extra CLI args appended to gradlew.", required = false),
  )

  override suspend fun execute(args: Map<String, String>, ctx: ToolContext): ToolResult {
    val task = args["task"]?.trim().orEmpty().ifEmpty { "assembleDebug" }
    val extra = args["extra_args"]?.trim().orEmpty()
    val gradlew = File(ctx.projectDir, "gradlew")
    if (!gradlew.exists()) {
      return ToolResult.error("gradlew not found in ${ctx.projectDir.path}. Initialise the project first.")
    }
    if (!gradlew.canExecute()) {
      runCatching { gradlew.setExecutable(true) }
    }

    return withContext(Dispatchers.IO) {
      runCatching {
        val cmd = buildString {
          append("./gradlew ").append(task)
          if (extra.isNotBlank()) append(' ').append(extra)
          append(" --no-daemon --console=plain")
        }
        val proc = ProcessBuilder("/system/bin/sh", "-c", cmd)
          .directory(ctx.projectDir)
          .redirectErrorStream(true)
          .start()

        val output = StringBuilder()
        proc.inputStream.bufferedReader().useLines { lines ->
          lines.forEach { line ->
            output.append(line).append('\n')
            ctx.onProgress(line)
            if (output.length > MAX_LOG) return@useLines
          }
        }
        val finished = proc.waitFor(BUILD_TIMEOUT_SECONDS, java.util.concurrent.TimeUnit.SECONDS)
        if (!finished) {
          proc.destroyForcibly()
          return@runCatching ToolResult.error(
            "Gradle build timed out after $BUILD_TIMEOUT_SECONDS s.\n${output.takeLast(2000)}",
          )
        }
        val exit = proc.exitValue()
        val log = if (output.length > MAX_LOG) output.substring(output.length - MAX_LOG) else output.toString()
        if (exit != 0) {
          return@runCatching ToolResult.error(
            "Gradle build failed (exit $exit). Tail of build log:\n$log",
          )
        }
        val apk = findNewestApk(ctx.projectDir)
        if (apk != null) {
          ToolResult.ok(
            "Build succeeded. APK: ${apk.relativeTo(ctx.projectDir)}",
            mapOf(
              "apk_path" to apk.absolutePath,
              "task" to task,
            ),
          )
        } else {
          ToolResult.ok("Build succeeded for task '$task' (no APK detected).")
        }
      }.getOrElse { ToolResult.error("Gradle build failed: ${it.message}") }
    }
  }

  private fun findNewestApk(root: File): File? {
    return root.walkTopDown()
      .filter { it.isFile && it.extension.equals("apk", ignoreCase = true) }
      .maxByOrNull { it.lastModified() }
  }

  companion object {
    private const val BUILD_TIMEOUT_SECONDS = 30L * 60L // 30 minutes
    private const val MAX_LOG = 64 * 1024
  }
}
