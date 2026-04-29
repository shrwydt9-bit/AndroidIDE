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

package com.itsaky.androidide.activities.chat.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.itsaky.androidide.ai.memory.ChatRecord
import com.itsaky.androidide.databinding.ItemChatAssistantBinding
import com.itsaky.androidide.databinding.ItemChatToolBinding
import com.itsaky.androidide.databinding.ItemChatUserBinding

/**
 * Renders chat history as a vertical list. Three view types: user, assistant
 * and tool. Tool messages render the tool name + status chip + collapsible
 * output, plus an Install APK action when [ChatRecord.toolData] holds an
 * `apk_path` and the tool succeeded.
 */
class ChatRecyclerAdapter(
  private val onInstallApk: (String) -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

  private val items = mutableListOf<ChatRecord>()

  fun submit(records: List<ChatRecord>) {
    items.clear()
    items.addAll(records)
    notifyDataSetChanged()
  }

  override fun getItemCount(): Int = items.size

  override fun getItemViewType(position: Int): Int = when (items[position].role) {
    "user" -> TYPE_USER
    "tool" -> TYPE_TOOL
    else -> TYPE_ASSISTANT
  }

  override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
    val inflater = LayoutInflater.from(parent.context)
    return when (viewType) {
      TYPE_USER -> UserVH(ItemChatUserBinding.inflate(inflater, parent, false))
      TYPE_TOOL -> ToolVH(ItemChatToolBinding.inflate(inflater, parent, false), onInstallApk)
      else -> AssistantVH(ItemChatAssistantBinding.inflate(inflater, parent, false))
    }
  }

  override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
    val record = items[position]
    when (holder) {
      is UserVH -> holder.bind(record)
      is ToolVH -> holder.bind(record)
      is AssistantVH -> holder.bind(record)
    }
  }

  class UserVH(private val binding: ItemChatUserBinding) :
    RecyclerView.ViewHolder(binding.root) {
    fun bind(record: ChatRecord) {
      binding.tvText.text = record.text
    }
  }

  class AssistantVH(private val binding: ItemChatAssistantBinding) :
    RecyclerView.ViewHolder(binding.root) {
    fun bind(record: ChatRecord) {
      binding.tvText.text = record.text
    }
  }

  class ToolVH(
    private val binding: ItemChatToolBinding,
    private val onInstallApk: (String) -> Unit,
  ) : RecyclerView.ViewHolder(binding.root) {
    fun bind(record: ChatRecord) {
      val name = record.tool ?: "tool"
      binding.tvToolName.text = name
      binding.tvOutput.text = record.text
      val ok = record.toolOk
      binding.tvStatus.text = when (ok) {
        true -> "OK"
        false -> "FAIL"
        null -> "…"
      }
      binding.tvStatus.isActivated = ok == true
      binding.tvStatus.isSelected = ok == false

      val apk = record.toolData?.get("apk_path")
      if (apk != null && ok == true) {
        binding.btnInstall.visibility = android.view.View.VISIBLE
        binding.btnInstall.setOnClickListener { onInstallApk(apk) }
      } else {
        binding.btnInstall.visibility = android.view.View.GONE
        binding.btnInstall.setOnClickListener(null)
      }
    }
  }

  companion object {
    private const val TYPE_USER = 1
    private const val TYPE_ASSISTANT = 2
    private const val TYPE_TOOL = 3
  }
}
