package com.sara.voiceassistant.commands

import android.content.Context
import android.database.Cursor
import android.provider.ContactsContract
import android.util.Log

/**
 * Manages contact lookup for voice-initiated calls and messages.
 */
class ContactsManager(private val context: Context) {

    companion object {
        private const val TAG = "ContactsManager"
    }

    data class Contact(
        val id: Long,
        val name: String,
        val phoneNumbers: List<PhoneNumber>
    )

    data class PhoneNumber(
        val number: String,
        val type: String  // Mobile, Home, Work, etc.
    )

    /**
     * Search contacts by name (fuzzy matching).
     * @param name Spoken contact name
     * @return List of matching contacts
     */
    fun findContactsByName(name: String): List<Contact> {
        val contacts = mutableListOf<Contact>()
        val normalizedSearch = name.lowercase().trim()

        try {
            val cursor: Cursor? = context.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                arrayOf(
                    ContactsContract.Contacts._ID,
                    ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                    ContactsContract.Contacts.HAS_PHONE_NUMBER
                ),
                "${ContactsContract.Contacts.HAS_PHONE_NUMBER} = 1",
                null,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY
            )

            cursor?.use {
                while (it.moveToNext()) {
                    val id = it.getLong(it.getColumnIndexOrThrow(ContactsContract.Contacts._ID))
                    val displayName = it.getString(it.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)) ?: continue
                    val normalizedName = displayName.lowercase()

                    // Check if contact matches the search
                    if (normalizedName.contains(normalizedSearch) ||
                        normalizedSearch.contains(normalizedName) ||
                        fuzzyMatch(normalizedSearch, normalizedName) > 0.7) {

                        val phoneNumbers = getPhoneNumbers(id)
                        if (phoneNumbers.isNotEmpty()) {
                            contacts.add(Contact(id, displayName, phoneNumbers))
                        }
                    }
                }
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "No permission to read contacts: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Error searching contacts: ${e.message}")
        }

        Log.d(TAG, "Found ${contacts.size} contacts for '$name'")
        return contacts
    }

    /**
     * Get phone numbers for a contact.
     */
    private fun getPhoneNumbers(contactId: Long): List<PhoneNumber> {
        val numbers = mutableListOf<PhoneNumber>()

        try {
            val cursor: Cursor? = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.TYPE
                ),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(contactId.toString()),
                null
            )

            cursor?.use {
                while (it.moveToNext()) {
                    val number = it.getString(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER))
                    val typeInt = it.getInt(it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.TYPE))
                    val type = getPhoneTypeLabel(typeInt)

                    if (!number.isNullOrBlank()) {
                        numbers.add(PhoneNumber(number.replace(" ", ""), type))
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting phone numbers: ${e.message}")
        }

        return numbers
    }

    /**
     * Get a human-readable label for a phone type integer.
     */
    private fun getPhoneTypeLabel(type: Int): String = when (type) {
        ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE -> "Mobile"
        ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> "Home"
        ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> "Work"
        ContactsContract.CommonDataKinds.Phone.TYPE_MAIN -> "Main"
        else -> "Other"
    }

    /**
     * Validate if a string looks like a phone number.
     */
    fun isPhoneNumber(input: String): Boolean {
        val cleaned = input.replace(" ", "").replace("-", "").replace("+", "")
        return cleaned.matches(Regex("\\d{7,15}"))
    }

    /**
     * Format a phone number for display.
     */
    fun formatPhoneNumber(number: String): String {
        val cleaned = number.replace("[^+\\d]".toRegex(), "")
        return when {
            cleaned.length == 10 -> "${cleaned.substring(0, 5)}-${cleaned.substring(5)}"
            cleaned.startsWith("+91") && cleaned.length == 13 ->
                "+91 ${cleaned.substring(3, 8)}-${cleaned.substring(8)}"
            else -> cleaned
        }
    }

    /**
     * Jaccard similarity for fuzzy name matching.
     */
    private fun fuzzyMatch(s1: String, s2: String): Double {
        if (s1 == s2) return 1.0
        if (s1.isEmpty() || s2.isEmpty()) return 0.0

        val set1 = s1.split(" ").toSet()
        val set2 = s2.split(" ").toSet()

        val intersection = set1.intersect(set2).size
        val union = set1.union(set2).size

        return if (union == 0) 0.0 else intersection.toDouble() / union.toDouble()
    }
}
