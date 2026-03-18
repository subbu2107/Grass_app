package com.example.grass.todo

data class PaymentItem(
    val id: Long,
    val amount: Double,
    val notes: String = "",
    val recurring: Boolean = false,
    val category: String = "Other",
    val timeMillis: Long,
    val completed: Boolean = false,
    val reminderMinutesBefore: Int = 0
)
