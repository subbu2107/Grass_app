package com.example.grass.todo

data class CallItem(
    val id: Long,
    val name: String,
    val phone: String,
    val notes: String = "",
    val type: String = "Personal",
    val timeMillis: Long,
    val completed: Boolean = false,
    val reminderMinutesBefore: Int = 0,
    val audioPath: String? = null
)
