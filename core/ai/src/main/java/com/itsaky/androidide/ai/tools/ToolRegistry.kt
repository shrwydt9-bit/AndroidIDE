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

import com.itsaky.androidide.ai.tools.impl.AttemptCompletionTool
import com.itsaky.androidide.ai.tools.impl.CreateFileTool
import com.itsaky.androidide.ai.tools.impl.EditFileTool
import com.itsaky.androidide.ai.tools.impl.ExecuteCommandTool
import com.itsaky.androidide.ai.tools.impl.GradleBuildTool
import com.itsaky.androidide.ai.tools.impl.InstallApkTool
import com.itsaky.androidide.ai.tools.impl.ListFilesTool
import com.itsaky.androidide.ai.tools.impl.NewProjectTool
import com.itsaky.androidide.ai.tools.impl.ReadFileTool
import com.itsaky.androidide.ai.tools.impl.SearchFilesTool

/** Holds the set of tools the agent is allowed to invoke for a given session. */
class ToolRegistry(tools: List<Tool>) {

  val tools: Map<String, Tool> = tools.associateBy { it.name }
  val names: Set<String> get() = tools.keys

  fun get(name: String): Tool? = tools[name.lowercase()]

  fun describe(): String = buildString {
    tools.values.forEach { tool ->
      append("## ").append(tool.name).append('\n')
      append(tool.description.trim()).append("\n\n")
      if (tool.parameters.isNotEmpty()) {
        append("Parameters:\n")
        tool.parameters.forEach { p ->
          append("- `").append(p.name).append('`')
          if (p.required) append(" (required)") else append(" (optional)")
          append(": ").append(p.description).append('\n')
        }
        append('\n')
      }
      append("Usage:\n```xml\n<").append(tool.name).append('>')
      tool.parameters.forEach { p ->
        append("\n  <").append(p.name).append('>').append("...").append("</").append(p.name).append('>')
      }
      append("\n</").append(tool.name).append(">\n```\n\n")
    }
  }

  companion object {
    /** Default tool set wired with no extra dependencies. */
    fun default(): ToolRegistry = ToolRegistry(
      listOf(
        NewProjectTool(),
        CreateFileTool(),
        ReadFileTool(),
        EditFileTool(),
        ListFilesTool(),
        SearchFilesTool(),
        ExecuteCommandTool(),
        GradleBuildTool(),
        InstallApkTool(),
        AttemptCompletionTool(),
      ),
    )
  }
}
