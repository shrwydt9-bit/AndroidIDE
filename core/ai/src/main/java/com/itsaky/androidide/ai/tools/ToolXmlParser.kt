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

/**
 * Lightweight, regex-based parser for Cline-style tool calls embedded in
 * model output. We don't rely on OpenAI native function calling because not
 * every OpenRouter model supports it.
 *
 * The expected format is:
 *
 * ```
 * <tool_name>
 *   <param1>value1</param1>
 *   <param2>value2</param2>
 * </tool_name>
 * ```
 *
 * Multiple tool calls in one assistant message are returned in document
 * order; the agent loop is free to execute only the first one.
 */
data class ParsedToolCall(
  val name: String,
  val args: Map<String, String>,
  /** Raw original block, useful for echoing back into chat history. */
  val raw: String,
)

object ToolXmlParser {

  // Match a top-level <name>...</name> block where <name> is a known tool.
  // The body can contain arbitrary text including newlines.
  fun parse(text: String, knownTools: Set<String>): List<ParsedToolCall> {
    if (knownTools.isEmpty()) return emptyList()
    val nameAlt = knownTools.joinToString("|") { Regex.escape(it) }
    val toolPattern = Regex(
      "<($nameAlt)>([\\s\\S]*?)</\\1>",
      RegexOption.IGNORE_CASE,
    )
    return toolPattern.findAll(text).map { match ->
      val name = match.groupValues[1].lowercase()
      val body = match.groupValues[2]
      ParsedToolCall(
        name = name,
        args = parseParams(body),
        raw = match.value,
      )
    }.toList()
  }

  private val paramPattern = Regex("<([a-zA-Z_][\\w-]*)>([\\s\\S]*?)</\\1>")

  private fun parseParams(body: String): Map<String, String> {
    val map = LinkedHashMap<String, String>()
    paramPattern.findAll(body).forEach { m ->
      val key = m.groupValues[1]
      val value = m.groupValues[2].trim()
      map[key] = value
    }
    return map
  }
}
