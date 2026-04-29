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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Thin wrapper around [OpenRouterApi] that handles authentication, retries
 * and error mapping. It is intentionally stateless — pass the API key on each
 * call so we can hot-swap keys from the settings UI.
 */
class OpenRouterClient(
  baseUrl: String = "https://openrouter.ai/",
) {

  private val log = LoggerFactory.getLogger(OpenRouterClient::class.java)

  private val api: OpenRouterApi = Retrofit.Builder()
    .baseUrl(baseUrl)
    .addConverterFactory(GsonConverterFactory.create())
    .build()
    .create(OpenRouterApi::class.java)

  suspend fun chat(
    apiKey: String,
    request: ChatRequest,
  ): Result<ChatMessage> = withContext(Dispatchers.IO) {
    if (apiKey.isBlank()) {
      return@withContext Result.failure(IllegalStateException("Missing OpenRouter API key"))
    }

    runCatching {
      val response = api.chat("Bearer $apiKey", body = request)
      if (!response.isSuccessful) {
        val err = response.errorBody()?.string().orEmpty()
        log.error("OpenRouter HTTP ${response.code()}: $err")
        error("OpenRouter error ${response.code()}: $err")
      }

      val body = response.body() ?: error("Empty response body")
      body.error?.let { error("OpenRouter API error: ${it.message}") }

      body.choices.firstOrNull()?.message
        ?: error("No choices returned from OpenRouter")
    }
  }
}
