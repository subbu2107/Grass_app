package com.example.grass.todo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra("item_id", 0L)
        val type = intent.getStringExtra("item_type") ?: ""
        val title = intent.getStringExtra("task_title") ?: "Reminder"
        val desc = intent.getStringExtra("task_desc") ?: "It's time for your task"

        NotificationHelper.createChannel(context)
        NotificationHelper.showNotification(context, id, type, title, desc)
    }
}
