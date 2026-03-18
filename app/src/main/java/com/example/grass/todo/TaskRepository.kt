package com.example.grass.todo

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class TaskRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("todo_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val KEY = "tasks_json"

    fun loadTasks(): MutableList<Task> {
        val json = prefs.getString(KEY, null) ?: return mutableListOf()
        val type = object : TypeToken<MutableList<Task>>() {}.type
        return gson.fromJson(json, type) ?: mutableListOf()
    }

    fun saveTasks(list: List<Task>) {
        prefs.edit().putString(KEY, gson.toJson(list)).apply()
    }

    fun addTask(task: Task) {
        val list = loadTasks()
        list.add(task)
        saveTasks(list)
    }

    fun updateTask(task: Task) {
        val list = loadTasks()
        val updated = list.map { if (it.id == task.id) task else it }
        saveTasks(updated)
    }

    fun removeTask(id: Long) {
        val list = loadTasks()
        val updated = list.filter { it.id != id }
        saveTasks(updated)
    }
}
