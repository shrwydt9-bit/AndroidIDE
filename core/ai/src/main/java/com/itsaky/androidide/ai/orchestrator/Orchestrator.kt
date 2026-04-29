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

package com.itsaky.androidide.ai.orchestrator

import android.content.Context
import com.itsaky.androidide.ai.agent.Agent
import com.itsaky.androidide.ai.agent.AgentEvent
import com.itsaky.androidide.ai.config.AIConfig
import com.itsaky.androidide.ai.openrouter.OpenRouterClient
import com.itsaky.androidide.ai.prompt.SystemPrompt
import com.itsaky.androidide.ai.tools.ToolContext
import com.itsaky.androidide.ai.tools.ToolRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import org.slf4j.LoggerFactory
import java.io.File

/**
 * Multi-agent pipeline. The Orchestrator runs three Agents in sequence:
 *
 * 1. **Planner** (default `minimax/minimax-m2.5:free`) – produces a plan
 *    for the user without touching the filesystem. The plan is shown in the
 *    chat as the first assistant message.
 * 2. **Coder** (default `openai/gpt-oss-120b:free`) – executes the plan,
 *    creating files and running `gradle_build`.
 * 3. **Fixer** (default `tencent/hy3-preview:free`) – kicks in only when
 *    the Coder ends with a failed `gradle_build`. It re-reads the failing
 *    log and applies a focused diff before retrying.
 *
 * The orchestrator emits a single merged stream of [AgentEvent]s so the UI
 * doesn't need to know about the role boundaries.
 */
class Orchestrator(
  private val androidContext: Context,
  private val client: OpenRouterClient = OpenRouterClient(),
) {

  private val log = LoggerFactory.getLogger(Orchestrator::class.java)

  fun run(
    userMessage: String,
    projectDir: File,
  ): Flow<AgentEvent> = flow {
    val ctx = androidContext
    val apiKey = AIConfig.apiKey(ctx)
    if (apiKey.isBlank()) {
      emit(AgentEvent.Error("Set your OpenRouter API key in Settings → AI before chatting."))
      return@flow
    }
    val tools = ToolRegistry.default()
    val toolCtx = ToolContext(ctx, projectDir)

    // 1) Planning pass — read-only conversation, no tools executed.
    log.info("Orchestrator: planning…")
    val planner = Agent(
      client = client,
      apiKey = apiKey,
      model = AIConfig.plannerModel(ctx),
      tools = ToolRegistry(emptyList()),
      maxIterations = 1,
      temperature = 0.4,
    )
    planner.run(
      systemPrompt = SystemPrompt.planner(projectDir.absolutePath),
      initialUserMessage = userMessage,
      initialContext = toolCtx,
    ).collect { emit(it) }

    // 2) Coding pass — runs the actual tools.
    log.info("Orchestrator: coding…")
    val coder = Agent(
      client = client,
      apiKey = apiKey,
      model = AIConfig.coderModel(ctx),
      tools = tools,
      maxIterations = AIConfig.maxIterations(ctx),
      temperature = 0.2,
    )

    var lastBuildLog = ""
    var sawCompletion = false
    coder.run(
      systemPrompt = SystemPrompt.coder(projectDir.absolutePath, tools),
      initialUserMessage = userMessage,
      initialContext = toolCtx,
    ).onEach { ev ->
      if (ev is AgentEvent.ToolEnd && ev.tool == "gradle_build" && !ev.result.ok) {
        lastBuildLog = ev.result.output
      }
      if (ev is AgentEvent.Completed) sawCompletion = true
    }.collect { emit(it) }

    // 3) Optional fixer pass — only if a failing build was the last thing.
    if (!sawCompletion && lastBuildLog.isNotBlank()) {
      log.info("Orchestrator: invoking fixer agent")
      val fixer = Agent(
        client = client,
        apiKey = apiKey,
        model = AIConfig.fixerModel(ctx),
        tools = tools,
        maxIterations = 8,
        temperature = 0.1,
      )
      fixer.run(
        systemPrompt = SystemPrompt.fixer(projectDir.absolutePath, lastBuildLog, tools),
        initialUserMessage = "Fix the failing build above.",
        initialContext = toolCtx,
      ).collect { emit(it) }
    }
  }
}


