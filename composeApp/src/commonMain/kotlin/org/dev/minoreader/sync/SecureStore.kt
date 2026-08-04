package org.dev.minoreader.sync

/**
 * Small key→value store for the sync secret + bookkeeping. Platform-provided so the token is kept
 * with the best available protection (Android Keystore-encrypted; a 0600 file on desktop).
 */
interface SecureStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
}
