package com.example.grass.todo

enum class AttachmentType { NOTE, RECORD, AUDIO, IMAGE, DOCUMENT, LOCATION }

data class LeadAttachment(
    val id: Long,
    val type: AttachmentType,
    val content: String, // Text for NOTE, URI/Path for others
    val timestamp: Long = System.currentTimeMillis()
)

data class Lead(
    val id: Long,
    val name: String,
    val phone: String,
    val notes: String = "",
    val source: String = "Calls",
    val imageUri: String? = null,
    val attachments: List<LeadAttachment> = emptyList()
)
