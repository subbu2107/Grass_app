package com.example.grass.todo

data class Task(
    val id: Long,
    val title: String,
    val description: String = "",
    val timeMillis: Long,
    val category: String = "General",
    val type: String = "Personal",
    val completed: Boolean = false,
    val reminderMinutesBefore: Int = 0, // 0 = at task time, 15 = 15 min before, etc.
    val audioPath: String? = null // Path to recorded audio file
)
