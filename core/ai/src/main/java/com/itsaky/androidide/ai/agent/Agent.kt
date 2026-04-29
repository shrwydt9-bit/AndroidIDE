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

package com.itsaky.androidide.ai.agent

import com.itsaky.androidide.ai.openrouter.ChatMessage
import com.itsaky.androidide.ai.openrouter.ChatRequest
import com.itsaky.androidide.ai.openrouter.OpenRouterClient
import com.itsaky.androidide.ai.openrouter.Reasoning
import com.itsaky.androidide.ai.tools.ToolContext
import com.itsaky.androidide.ai.tools.ToolRegistry
import com.itsaky.androidide.ai.tools.ToolResult
import com.itsaky.androidide.ai.tools.ToolXmlParser
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.slf4j.LoggerFactory
import java.io.File

/**
 * Generic agent loop: send conversation to the LLM, parse tool calls out of
 * the response, execute them, append the tool result as a `tool` message,
 * repeat until either the model calls `attempt_completion` or the iteration
 * budget is exhausted.
 *
 * The loop is intentionally framework-light so it can be reused by any of
 * the orchestrator roles (planner / coder / fixer).
 */
class Agent(
  private val client: OpenRouterClient,
  private val apiKey: String,
  private val model: String,
  private val tools: ToolRegistry,
  private val maxIterations: Int = 25,
  private val temperature: Double = 0.2,
) {

  private val log = LoggerFactory.getLogger(Agent::class.java)

  /**
   * Run the agent. Returns a cold flow of [AgentEvent]s. The [systemPrompt]
   * defines the role; [initialUserMessage] is what the user typed; [ctx]
   * provides the runtime tools need.
   */
  fun run(
    systemPrompt: String,
    initialUserMessage: String,
    initialContext: ToolContext,
  ): Flow<AgentEvent> = flow {
    val history = mutableListOf<ChatMessage>().apply {
      add(ChatMessage("system", systemPrompt))
      add(ChatMessage("user", initialUserMessage))
    }
    var ctx = initialContext

    repeat(maxIterations) { iteration ->
      val response = client.chat(
        apiKey = apiKey,
        request = ChatRequest(
          model = model,
          messages = history,
          temperature = temperature,
          reasoning = Reasoning(enabled = true),
        ),
      ).getOrElse {
        emit(AgentEvent.Error("LLM call failed: ${it.message}"))
        return@flow
      }

      val text = response.content
      log.debug("[$model] turn $iteration: ${text.take(200)}")
      // Surface assistant text immediately so the chat feels alive.
      val parsed = ToolXmlParser.parse(text, tools.names)
      val pretty = stripToolBlocks(text, parsed.map { it.raw })
      if (pretty.isNotBlank()) emit(AgentEvent.AssistantText("assistant", pretty))
      history += response

      if (parsed.isEmpty()) {
        // Model produced no tool call -> assume it's done explaining.
        emit(AgentEvent.Completed(pretty.ifBlank { "Done." }, emptyMap()))
        return@flow
      }

      // Execute the first tool call only — keep things deterministic.
      val call = parsed.first()
      val tool = tools.get(call.name) ?: run {
        emit(AgentEvent.Error("Unknown tool: ${call.name}"))
        return@flow
      }

      emit(AgentEvent.ToolStart(call.name, call.args))
      val progressChannel = Channel<String>(capacity = Channel.UNLIMITED)
      val onProgress: (String) -> Unit = { progressChannel.trySend(it) }
      val toolCtx = ToolContext(ctx.androidContext, ctx.projectDir, onProgress)
      val result: ToolResult = runCatching {
        tool.execute(call.args, toolCtx)
      }.getOrElse { ToolResult.error("Tool '${call.name}' threw: ${it.message}") }
      progressChannel.close()

      // Drain progress lines (best-effort).
      while (true) {
        val line = progressChannel.tryReceive().getOrNull() ?: break
        emit(AgentEvent.ToolProgress(call.name, line))
      }

      emit(AgentEvent.ToolEnd(call.name, result))

      // If the tool created a new project, switch the working directory.
      result.data["project_dir"]?.let { newPath ->
        ctx = ToolContext(ctx.androidContext, File(newPath), ctx.onProgress)
      }

      // If completion tool fired, we're done.
      if (call.name == "attempt_completion" || result.data["completion"] == "true") {
        emit(AgentEvent.Completed(result.output, result.data))
        return@flow
      }

      // Append tool result as a follow-up user message so any model
      // (including those without native tool support) can continue.
      history += ChatMessage(
        role = "user",
        content = "<tool_result tool=\"${call.name}\" ok=\"${result.ok}\">\n${result.output}\n</tool_result>",
      )
    }
    emit(AgentEvent.Error("Iteration budget ($maxIterations) exhausted."))
  }

  private fun stripToolBlocks(text: String, blocks: List<String>): String {
    var out = text
    blocks.forEach { out = out.replace(it, "") }
    return out.trim()
  }
}
