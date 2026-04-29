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

package com.itsaky.androidide.activities.chat

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.itsaky.androidide.R
import com.itsaky.androidide.activities.MainActivity
import com.itsaky.androidide.activities.PreferencesActivity
import com.itsaky.androidide.activities.chat.adapter.ChatRecyclerAdapter
import com.itsaky.androidide.ai.config.AIConfig
import com.itsaky.androidide.databinding.ActivityChatBinding
import kotlinx.coroutines.launch
import java.io.File

/**
 * Lovable.dev-style chat front for AndroidIDE. The user types a description
 * of the app they want and the [ChatViewModel] orchestrator drives the
 * planner/coder/fixer agents to produce a buildable APK.
 */
class ChatActivity : AppCompatActivity() {

  private lateinit var binding: ActivityChatBinding
  private val viewModel by viewModels<ChatViewModel>()
  private val adapter = ChatRecyclerAdapter(
    onInstallApk = { path -> installApk(path) },
  )

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    binding = ActivityChatBinding.inflate(layoutInflater)
    setContentView(binding.root)

    setSupportActionBar(binding.toolbar)

    binding.recyclerChat.layoutManager = LinearLayoutManager(this).apply {
      stackFromEnd = true
    }
    binding.recyclerChat.adapter = adapter

    binding.btnSend.setOnClickListener { onSendClicked() }
    binding.btnNewChat.setOnClickListener { viewModel.newSession() }
    binding.btnSettings.setOnClickListener {
      startActivity(Intent(this, PreferencesActivity::class.java))
    }
    binding.btnIde.setOnClickListener {
      startActivity(Intent(this, MainActivity::class.java))
    }

    binding.editPrompt.addTextChangedListener(object : TextWatcher {
      override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
      override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
      override fun afterTextChanged(s: Editable?) {
        binding.btnSend.isEnabled = !s.isNullOrBlank()
      }
    })

    binding.suggestionNotes.setOnClickListener { fillPrompt(R.string.ai_suggestion_notes) }
    binding.suggestionTodo.setOnClickListener { fillPrompt(R.string.ai_suggestion_todo) }
    binding.suggestionWeather.setOnClickListener { fillPrompt(R.string.ai_suggestion_weather) }

    if (AIConfig.apiKey(this).isBlank()) {
      promptForApiKey()
    }

    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.state.collect { state ->
          adapter.submit(state.records)
          if (state.records.isNotEmpty()) {
            binding.recyclerChat.scrollToPosition(state.records.size - 1)
          }
          binding.progressIndicator.visibility = if (state.busy) View.VISIBLE else View.GONE
          binding.tvProgress.visibility = if (state.busy && state.lastProgress != null) View.VISIBLE else View.GONE
          binding.tvProgress.text = state.lastProgress.orEmpty()
          binding.btnSend.isEnabled = !state.busy && !binding.editPrompt.text.isNullOrBlank()
          binding.welcomeContainer.visibility = if (state.records.isEmpty()) View.VISIBLE else View.GONE

          state.lastApkPath?.let {
            binding.installApkBar.visibility = View.VISIBLE
            binding.tvApkPath.text = File(it).name
            binding.btnInstallApk.setOnClickListener { _ -> installApk(it) }
          } ?: run {
            binding.installApkBar.visibility = View.GONE
          }
        }
      }
    }
  }

  private fun promptForApiKey() {
    val input = TextInputEditText(this).apply {
      hint = getString(R.string.ai_api_key_hint)
      isSingleLine = true
    }
    val container = android.widget.FrameLayout(this).apply {
      val pad = (resources.displayMetrics.density * 24).toInt()
      setPadding(pad, pad / 2, pad, 0)
      addView(input)
    }
    MaterialAlertDialogBuilder(this)
      .setTitle(R.string.ai_api_key_title)
      .setMessage(R.string.ai_api_key_message)
      .setView(container)
      .setCancelable(false)
      .setPositiveButton(android.R.string.ok) { _, _ ->
        val key = input.text?.toString().orEmpty().trim()
        if (key.isNotEmpty()) AIConfig.setApiKey(this, key)
      }
      .setNegativeButton(android.R.string.cancel, null)
      .show()
  }

  private fun fillPrompt(resId: Int) {
    binding.editPrompt.setText(getString(resId))
    binding.editPrompt.setSelection(binding.editPrompt.text?.length ?: 0)
  }

  private fun onSendClicked() {
    val text = binding.editPrompt.text?.toString().orEmpty().trim()
    if (text.isEmpty()) return
    viewModel.sendMessage(text)
    binding.editPrompt.setText("")
  }

  private fun installApk(path: String) {
    val file = File(path)
    if (!file.exists()) {
      Toast.makeText(this, R.string.ai_apk_not_found, Toast.LENGTH_SHORT).show()
      return
    }
    val uri: Uri = try {
      FileProvider.getUriForFile(
        this,
        "${applicationContext.packageName}.providers.fileprovider",
        file,
      )
    } catch (e: IllegalArgumentException) {
      Uri.fromFile(file)
    }
    val intent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { startActivity(intent) }
      .onFailure { Toast.makeText(this, it.message, Toast.LENGTH_LONG).show() }
  }
}
