package com.example.grass.todo

import android.content.Context
import android.provider.ContactsContract

data class PhoneContact(
    val name: String,
    val phoneNumbers: List<String>
)

fun fetchPhoneContacts(context: Context): List<PhoneContact> {
    val contactMap = mutableMapOf<String, MutableList<String>>() // Map Name -> List of Phones
    val contentResolver = context.contentResolver
    
    // Projection: Only fetch what we need
    val projection = arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
        ContactsContract.CommonDataKinds.Phone.NUMBER
    )

    val cursor = contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        projection,
        null,
        null,
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY + " ASC"
    )

    if (cursor != null) {
        val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
        val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

        while (cursor.moveToNext()) {
            if (nameIndex != -1 && numberIndex != -1) {
                val name = cursor.getString(nameIndex) ?: continue
                val number = cursor.getString(numberIndex) ?: continue
                
                if (contactMap.containsKey(name)) {
                    contactMap[name]?.add(number)
                } else {
                    contactMap[name] = mutableListOf(number)
                }
            }
        }
        cursor.close()
    }

    return contactMap.map { PhoneContact(it.key, it.value) }
}
