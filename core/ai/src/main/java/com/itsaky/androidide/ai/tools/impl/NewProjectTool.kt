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
import java.io.File

/**
 * Scaffold a minimal empty Android project at a sibling path. After this
 * tool returns, [ToolContext.projectDir] is *not* automatically switched —
 * the caller (the agent loop) should pass the new path back via the
 * `data["project_dir"]` value so subsequent tools target it.
 */
class NewProjectTool : Tool {
  override val name = "new_project"
  override val description = """
    Create a brand-new Gradle-based Android app project under the AndroidIDE
    projects directory. Generates a working `settings.gradle.kts`,
    `build.gradle.kts` for the `:app` module, an `AndroidManifest.xml`, an
    empty `MainActivity` and a single layout. Returns the absolute path of
    the new project — switch to it with subsequent tool calls.
  """.trimIndent()

  override val parameters = listOf(
    ToolParameter("name", "Display name of the project (also folder name, sanitized)."),
    ToolParameter("package", "Application package, e.g. `com.example.notes`."),
  )

  override suspend fun execute(args: Map<String, String>, ctx: ToolContext): ToolResult {
    val rawName = args["name"]?.trim().orEmpty()
    val pkg = args["package"]?.trim().orEmpty()
    if (rawName.isEmpty()) return ToolResult.error("Missing required parameter: name")
    if (pkg.isEmpty()) return ToolResult.error("Missing required parameter: package")
    if (!Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$").matches(pkg)) {
      return ToolResult.error("Invalid package id: $pkg")
    }

    val safeName = rawName.replace(Regex("[^A-Za-z0-9_-]"), "_")
    // The agent's working directory is the projects root; create siblings under it.
    val target = File(ctx.projectDir, safeName)
    if (target.exists()) {
      return ToolResult.error("Directory already exists: ${target.path}")
    }
    if (!ctx.projectDir.exists()) ctx.projectDir.mkdirs()

    return runCatching {
      target.mkdirs()
      writeRoot(target, safeName)
      writeAppModule(target, safeName, pkg)
      ToolResult.ok(
        "Created new project at ${target.absolutePath}. Switching to this project for subsequent tool calls.",
        mapOf("project_dir" to target.absolutePath, "package" to pkg, "name" to safeName),
      )
    }.getOrElse { ToolResult.error("Failed to create project: ${it.message}") }
  }

  private fun writeRoot(root: File, name: String) {
    File(root, "settings.gradle.kts").writeText(
      """
      pluginManagement {
        repositories {
          google()
          mavenCentral()
          gradlePluginPortal()
        }
      }
      dependencyResolutionManagement {
        repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
        repositories {
          google()
          mavenCentral()
        }
      }
      rootProject.name = "$name"
      include(":app")
      """.trimIndent(),
    )
    File(root, "build.gradle.kts").writeText(
      """
      // Top-level build file
      plugins {
        id("com.android.application") version "8.5.0" apply false
        id("org.jetbrains.kotlin.android") version "1.9.24" apply false
      }
      """.trimIndent(),
    )
    File(root, "gradle.properties").writeText(
      """
      org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
      android.useAndroidX=true
      kotlin.code.style=official
      """.trimIndent(),
    )
  }

  private fun writeAppModule(root: File, name: String, pkg: String) {
    val app = File(root, "app").also { it.mkdirs() }
    File(app, "build.gradle.kts").writeText(
      """
      plugins {
        id("com.android.application")
        id("org.jetbrains.kotlin.android")
      }

      android {
        namespace = "$pkg"
        compileSdk = 34

        defaultConfig {
          applicationId = "$pkg"
          minSdk = 26
          targetSdk = 34
          versionCode = 1
          versionName = "1.0"
        }

        buildTypes {
          release {
            isMinifyEnabled = false
          }
        }
        compileOptions {
          sourceCompatibility = JavaVersion.VERSION_17
          targetCompatibility = JavaVersion.VERSION_17
        }
        kotlinOptions { jvmTarget = "17" }
      }

      dependencies {
        implementation("androidx.appcompat:appcompat:1.7.0")
        implementation("com.google.android.material:material:1.12.0")
      }
      """.trimIndent(),
    )

    val srcMain = File(app, "src/main").also { it.mkdirs() }
    File(srcMain, "AndroidManifest.xml").writeText(
      """
      <?xml version="1.0" encoding="utf-8"?>
      <manifest xmlns:android="http://schemas.android.com/apk/res/android">
        <application
            android:allowBackup="true"
            android:label="$name"
            android:supportsRtl="true"
            android:theme="@style/Theme.AppCompat.DayNight">
          <activity
              android:name=".MainActivity"
              android:exported="true">
            <intent-filter>
              <action android:name="android.intent.action.MAIN"/>
              <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
          </activity>
        </application>
      </manifest>
      """.trimIndent(),
    )

    val pkgDir = File(srcMain, "java/" + pkg.replace('.', '/')).also { it.mkdirs() }
    File(pkgDir, "MainActivity.kt").writeText(
      """
      package $pkg

      import android.os.Bundle
      import androidx.appcompat.app.AppCompatActivity

      class MainActivity : AppCompatActivity() {
        override fun onCreate(savedInstanceState: Bundle?) {
          super.onCreate(savedInstanceState)
          setContentView(R.layout.activity_main)
        }
      }
      """.trimIndent(),
    )

    val resLayout = File(srcMain, "res/layout").also { it.mkdirs() }
    File(resLayout, "activity_main.xml").writeText(
      """
      <?xml version="1.0" encoding="utf-8"?>
      <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
          android:layout_width="match_parent"
          android:layout_height="match_parent"
          android:gravity="center"
          android:orientation="vertical">
        <TextView
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:text="Hello, $name"/>
      </LinearLayout>
      """.trimIndent(),
    )

    val resValues = File(srcMain, "res/values").also { it.mkdirs() }
    File(resValues, "strings.xml").writeText(
      """
      <resources>
        <string name="app_name">$name</string>
      </resources>
      """.trimIndent(),
    )
  }
}
