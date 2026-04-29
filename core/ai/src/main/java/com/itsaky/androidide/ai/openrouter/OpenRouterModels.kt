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

package com.itsaky.androidide.ai.openrouter

import com.google.gson.annotations.SerializedName

/**
 * Wire-format data classes for the OpenRouter Chat Completions API
 * (OpenAI-compatible). Only the fields we actually use are declared;
 * everything else is ignored on deserialization.
 */

data class ChatRequest(
  val model: String,
  val messages: List<ChatMessage>,
  val temperature: Double? = null,
  @SerializedName("max_tokens") val maxTokens: Int? = null,
  val stream: Boolean = false,
  /**
   * Pass-through for OpenRouter-specific fields like `reasoning`.
   * Free models often need `{"reasoning": {"enabled": true}}`.
   */
  @SerializedName("reasoning") val reasoning: Reasoning? = null,
)

data class Reasoning(
  val enabled: Boolean = true,
)

data class ChatMessage(
  val role: String,
  val content: String,
  /**
   * Echo OpenRouter's reasoning_details unmodified so providers that
   * support multi-turn reasoning can continue from where they stopped.
   */
  @SerializedName("reasoning_details") val reasoningDetails: List<Map<String, Any?>>? = null,
)

data class ChatResponse(
  val id: String?,
  val model: String?,
  val choices: List<Choice> = emptyList(),
  val usage: Usage? = null,
  val error: ApiError? = null,
)

data class Choice(
  val index: Int = 0,
  val message: ChatMessage,
  @SerializedName("finish_reason") val finishReason: String? = null,
)

data class Usage(
  @SerializedName("prompt_tokens") val promptTokens: Int = 0,
  @SerializedName("completion_tokens") val completionTokens: Int = 0,
  @SerializedName("total_tokens") val totalTokens: Int = 0,
)

data class ApiError(
  val code: Int? = null,
  val message: String? = null,
)
