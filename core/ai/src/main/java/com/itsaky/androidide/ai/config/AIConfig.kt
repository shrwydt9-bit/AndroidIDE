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

package com.itsaky.androidide.ai.config

import android.content.Context
import android.content.SharedPreferences

/**
 * User-facing configuration for the AI agent. Backed by SharedPreferences so
 * the existing preferences UI can edit these values without touching this
 * module.
 */
object AIConfig {

  private const val PREFS_NAME = "androidide_ai"

  const val PREF_API_KEY = "ide.ai.openrouter.apiKey"
  const val PREF_PLANNER_MODEL = "ide.ai.model.planner"
  const val PREF_CODER_MODEL = "ide.ai.model.coder"
  const val PREF_FIXER_MODEL = "ide.ai.model.fixer"
  const val PREF_AUTO_BUILD = "ide.ai.autoBuild"
  const val PREF_MAX_ITERATIONS = "ide.ai.maxIterations"
  const val PREF_LAUNCH_CHAT_FIRST = "ide.ai.launchChatFirst"

  const val DEFAULT_PLANNER_MODEL = "minimax/minimax-m2.5:free"
  const val DEFAULT_CODER_MODEL = "openai/gpt-oss-120b:free"
  const val DEFAULT_FIXER_MODEL = "tencent/hy3-preview:free"

  private fun prefs(ctx: Context): SharedPreferences =
    ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun apiKey(ctx: Context): String =
    prefs(ctx).getString(PREF_API_KEY, "").orEmpty()

  fun setApiKey(ctx: Context, value: String) {
    prefs(ctx).edit().putString(PREF_API_KEY, value).apply()
  }

  fun plannerModel(ctx: Context): String =
    prefs(ctx).getString(PREF_PLANNER_MODEL, DEFAULT_PLANNER_MODEL) ?: DEFAULT_PLANNER_MODEL

  fun coderModel(ctx: Context): String =
    prefs(ctx).getString(PREF_CODER_MODEL, DEFAULT_CODER_MODEL) ?: DEFAULT_CODER_MODEL

  fun fixerModel(ctx: Context): String =
    prefs(ctx).getString(PREF_FIXER_MODEL, DEFAULT_FIXER_MODEL) ?: DEFAULT_FIXER_MODEL

  fun maxIterations(ctx: Context): Int =
    prefs(ctx).getInt(PREF_MAX_ITERATIONS, 25)

  fun isAutoBuildEnabled(ctx: Context): Boolean =
    prefs(ctx).getBoolean(PREF_AUTO_BUILD, true)

  fun launchChatFirst(ctx: Context): Boolean =
    prefs(ctx).getBoolean(PREF_LAUNCH_CHAT_FIRST, true)

  fun setLaunchChatFirst(ctx: Context, value: Boolean) {
    prefs(ctx).edit().putBoolean(PREF_LAUNCH_CHAT_FIRST, value).apply()
  }
}
