package com.sara.voiceassistant.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.sara.voiceassistant.R
import com.sara.voiceassistant.commands.CommandHistoryEntry
import java.text.SimpleDateFormat
import java.util.*

/**
 * RecyclerView adapter for displaying voice command history.
 */
class CommandHistoryAdapter : ListAdapter<CommandHistoryEntry, CommandHistoryAdapter.ViewHolder>(DIFF_CALLBACK) {

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<CommandHistoryEntry>() {
            override fun areItemsTheSame(old: CommandHistoryEntry, new: CommandHistoryEntry) =
                old.timestamp == new.timestamp

            override fun areContentsTheSame(old: CommandHistoryEntry, new: CommandHistoryEntry) =
                old == new
        }

        private val TIME_FORMAT = SimpleDateFormat("h:mm a", Locale.getDefault())
    }

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val userText: TextView = view.findViewById(R.id.tv_user_command)
        val assistantText: TextView = view.findViewById(R.id.tv_assistant_response)
        val timestampText: TextView = view.findViewById(R.id.tv_timestamp)
        val statusIcon: ImageView = view.findViewById(R.id.iv_status)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_command_history, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val entry = getItem(position)
        holder.userText.text = "You: ${entry.userInput}"
        holder.assistantText.text = "Sara: ${entry.assistantResponse}"
        holder.timestampText.text = TIME_FORMAT.format(Date(entry.timestamp))
        holder.statusIcon.setImageResource(
            if (entry.wasSuccessful) R.drawable.ic_check_circle else R.drawable.ic_error
        )
    }
}
