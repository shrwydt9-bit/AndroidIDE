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

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

/** Retrofit interface for the OpenRouter Chat Completions API. */
interface OpenRouterApi {

  @POST("api/v1/chat/completions")
  suspend fun chat(
    @Header("Authorization") authorization: String,
    @Header("HTTP-Referer") referer: String = "https://androidide.com",
    @Header("X-Title") title: String = "AndroidIDE",
    @Body body: ChatRequest,
  ): Response<ChatResponse>
}
