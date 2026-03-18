package com.example.grass.todo

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class LeadRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("todo_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val KEY = "leads_json"

    fun loadLeads(): MutableList<Lead> {
        val json = prefs.getString(KEY, null) ?: return mutableListOf()
        val type = object : TypeToken<MutableList<Lead>>() {}.type
        val leads: MutableList<Lead> = gson.fromJson(json, type) ?: mutableListOf()
        // Sanitize for migration: GSON can leave new fields as null
        return leads.map { 
            if (it.attachments == null) it.copy(attachments = emptyList()) else it 
        }.toMutableList()
    }

    fun saveLeads(list: List<Lead>) {
        prefs.edit().putString(KEY, gson.toJson(list)).apply()
    }

    fun addLead(item: Lead) {
        val list = loadLeads()
        val existingIndex = list.indexOfFirst { it.phone == item.phone }
        if (existingIndex == -1) {
            list.add(item)
        } else {
            val existing = list[existingIndex]
            // Only update name if it was previously default/blank, and preserve notes
            list[existingIndex] = existing.copy(
                name = if (existing.name.isBlank() || existing.name.startsWith("+")) item.name else existing.name,
                notes = if (existing.notes.isBlank()) item.notes else existing.notes
            )
        }
        saveLeads(list)
    }

    fun removeLead(id: Long) {
        val list = loadLeads()
        val updated = list.filter { it.id != id }
        saveLeads(updated)
    }

    fun updateLead(item: Lead) {
        val list = loadLeads()
        val updated = list.map { if (it.id == item.id) item else it }
        saveLeads(updated)
    }
}
