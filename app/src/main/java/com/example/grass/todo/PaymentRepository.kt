package com.example.grass.todo

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class PaymentRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("todo_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val KEY = "payments_json"

    fun loadPayments(): MutableList<PaymentItem> {
        val json = prefs.getString(KEY, null) ?: return mutableListOf()
        val type = object : TypeToken<MutableList<PaymentItem>>() {}.type
        return gson.fromJson(json, type) ?: mutableListOf()
    }

    fun savePayments(list: List<PaymentItem>) {
        prefs.edit().putString(KEY, gson.toJson(list)).apply()
    }

    fun addPayment(item: PaymentItem) {
        val list = loadPayments()
        list.add(item)
        savePayments(list)
    }

    fun removePayment(id: Long) {
        val list = loadPayments()
        val updated = list.filter { it.id != id }
        savePayments(updated)
    }

    fun updatePayment(item: PaymentItem) {
        val list = loadPayments()
        val updated = list.map { if (it.id == item.id) item else it }
        savePayments(updated)
    }
}
