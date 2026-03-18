package com.example.grass.todo

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class CallRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("todo_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val KEY = "calls_json"

    fun loadCalls(): MutableList<CallItem> {
        val json = prefs.getString(KEY, null) ?: return mutableListOf()
        val type = object : TypeToken<MutableList<CallItem>>() {}.type
        return gson.fromJson(json, type) ?: mutableListOf()
    }

    fun saveCalls(list: List<CallItem>) {
        prefs.edit().putString(KEY, gson.toJson(list)).apply()
    }

    fun addCall(item: CallItem) {
        val list = loadCalls()
        list.add(item)
        saveCalls(list)
    }

    fun removeCall(id: Long) {
        val list = loadCalls()
        val updated = list.filter { it.id != id }
        saveCalls(updated)
    }

    fun updateCall(item: CallItem) {
        val list = loadCalls()
        val updated = list.map { if (it.id == item.id) item else it }
        saveCalls(updated)
    }
}
