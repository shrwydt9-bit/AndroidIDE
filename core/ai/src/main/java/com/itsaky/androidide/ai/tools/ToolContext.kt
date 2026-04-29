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

import android.content.Context
import java.io.File

/**
 * Information passed to every tool invocation. [projectDir] is the working
 * root for relative paths the agent uses; tools must refuse paths that
 * escape it.
 */
class ToolContext(
  val androidContext: Context,
  val projectDir: File,
  val onProgress: (String) -> Unit = {},
) {

  /**
   * Resolve a (possibly relative) path against [projectDir] and reject any
   * attempt to escape the project root via `..` or absolute paths outside
   * the project / public storage scoped at the project parent.
   */
  fun safeResolve(path: String): File {
    val raw = path.trim()
    val target = if (raw.startsWith("/")) File(raw) else File(projectDir, raw)
    val canonical = target.canonicalFile
    val rootCanonical = projectDir.canonicalFile
    require(canonical.path.startsWith(rootCanonical.path)) {
      "Path '$path' resolves outside the project root"
    }
    return canonical
  }
}
