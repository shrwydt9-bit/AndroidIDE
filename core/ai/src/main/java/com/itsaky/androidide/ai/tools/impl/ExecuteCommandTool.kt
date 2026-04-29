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
 * Run a shell command inside the project directory. On Android we use
 * `/system/bin/sh -c` and capture stdout+stderr. The Termux environment
 * (PATH, PREFIX, HOME) is honoured if exposed via env vars.
 */
class ExecuteCommandTool : Tool {
  override val name = "execute_command"
  override val description = """
    Execute a shell command from the project directory and return combined
    stdout/stderr. Use this for short utility commands. For Gradle builds,
    prefer `gradle_build` which knows how to surface errors.
  """.trimIndent()

  override val parameters = listOf(
    ToolParameter("command", "Shell command to execute."),
    ToolParameter("timeout_seconds", "Hard timeout in seconds (default 120).", required = false),
  )

  override suspend fun execute(args: Map<String, String>, ctx: ToolContext): ToolResult {
    val command = args["command"]?.trim().orEmpty()
    if (command.isEmpty()) return ToolResult.error("Missing required parameter: command")
    val timeout = args["timeout_seconds"]?.toLongOrNull() ?: 120L

    return withContext(Dispatchers.IO) {
      runCatching {
        val proc = ProcessBuilder("/system/bin/sh", "-c", command)
          .directory(ctx.projectDir)
          .redirectErrorStream(true)
          .start()
        val output = StringBuilder()
        val reader = proc.inputStream.bufferedReader()
        val readerThread = Thread {
          reader.useLines { lines ->
            lines.forEach { line ->
              synchronized(output) {
                output.append(line).append('\n')
                if (output.length > MAX_OUTPUT) return@forEach
              }
              ctx.onProgress(line)
            }
          }
        }
        readerThread.start()
        val finished = proc.waitFor(timeout, java.util.concurrent.TimeUnit.SECONDS)
        if (!finished) {
          proc.destroyForcibly()
          readerThread.interrupt()
          return@runCatching ToolResult.error(
            "Command timed out after $timeout s. Partial output:\n$output",
          )
        }
        readerThread.join(2000)
        val tail = if (output.length > MAX_OUTPUT) {
          output.substring(0, MAX_OUTPUT) + "\n... (truncated)"
        } else output.toString()
        val exit = proc.exitValue()
        if (exit == 0) {
          ToolResult.ok("$ $command\n$tail")
        } else {
          ToolResult.error("$ $command\n[exit $exit]\n$tail")
        }
      }.getOrElse { ToolResult.error("Failed to run '$command': ${it.message}") }
    }
  }

  companion object {
    private const val MAX_OUTPUT = 32 * 1024
  }
}
