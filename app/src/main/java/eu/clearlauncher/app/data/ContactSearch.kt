package eu.clearlauncher.app.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Contacts
import android.util.Log
import eu.clearlauncher.app.model.Layout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** A contact the search found; [number] is the main phone number, null if there is none. */
data class ContactHit(val lookupUri: Uri, val name: String, val photoUri: Uri?, val number: String?) {
    /** Shows the contact in the contacts app. */
    fun openIntent() = Intent(Intent.ACTION_VIEW, lookupUri)

    /** Opens the phone app with the number filled in; it does not call. */
    fun dialIntent() = number?.let { Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", it, null)) }

    /** Opens the messaging app with an empty message to the number. */
    fun messageIntent() = number?.let { Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", it, null)) }
}

/**
 * Looks up contacts by name while the user types. They are read from Android each time, kept only
 * in memory while shown, and never leave the phone. Contacts of a work profile are not searched.
 */
class ContactSearch(private val context: Context) {
    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    suspend fun find(query: String, limit: Int = 5): List<ContactHit> = withContext(Dispatchers.IO) {
        val text = query.trim()
        if (text.length < MIN_SEARCH_CHARS || !hasPermission()) return@withContext emptyList()
        try {
            val hits = mutableListOf<ContactHit>()
            context.contentResolver.query(
                Uri.withAppendedPath(Contacts.CONTENT_FILTER_URI, Uri.encode(text)),
                arrayOf(Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME_PRIMARY, Contacts.PHOTO_THUMBNAIL_URI, Contacts.HAS_PHONE_NUMBER),
                null,
                null,
                null,
            )?.use { c ->
                while (hits.size < limit && c.moveToNext()) {
                    ensureActive()
                    val name = c.getString(2) ?: continue
                    if (!nameMatches(name, text)) continue
                    val id = c.getLong(0)
                    hits += ContactHit(
                        lookupUri = Contacts.getLookupUri(id, c.getString(1)) ?: continue,
                        name = name,
                        photoUri = c.getString(3)?.let(Uri::parse),
                        number = if (c.getInt(4) > 0) mainNumber(id) else null,
                    )
                }
            }
            hits
        } catch (e: SecurityException) {
            // The right was taken away in this moment.
            emptyList()
        } catch (e: RuntimeException) {
            if (e is kotlin.coroutines.cancellation.CancellationException) throw e
            // Contacts storage missing or broken: the search goes on without them.
            Log.w(TAG, "Searching contacts failed", e)
            emptyList()
        }
    }

    /** The number marked as default, otherwise the first one. */
    private fun mainNumber(contactId: Long): String? = context.contentResolver.query(
        Phone.CONTENT_URI,
        arrayOf(Phone.NUMBER),
        "${Phone.CONTACT_ID} = ?",
        arrayOf(contactId.toString()),
        "${Phone.IS_SUPER_PRIMARY} DESC, ${Phone.IS_PRIMARY} DESC, ${Phone._ID}",
    )?.use { c -> if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null }

    private companion object {
        const val TAG = "ContactSearch"
    }
}

/**
 * Whether every word of [query] is found in the [name]. Android's own filter also goes by phone
 * numbers, mail addresses and companies, which would look like wrong hits here.
 */
fun nameMatches(name: String, query: String): Boolean {
    val words = query.searchable().split(' ').filter { it.isNotBlank() }
    val text = name.searchable()
    return words.isNotEmpty() && words.all { it in text }
}

/** Contacts are searched only if the user wants it and Android allows it. */
fun effectiveSearchContacts(setting: Boolean, granted: Boolean): Boolean = setting && granted

/** The wish from a backup counts only if this phone already allows it; restoring never asks for the right. */
fun Layout.restoreSearchContacts(fromBackup: Boolean, granted: Boolean): Layout =
    copy(searchContacts = effectiveSearchContacts(fromBackup, granted))
