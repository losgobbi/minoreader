package org.dev.minoreader.sync

import org.dev.minoreader.data.appDataDir
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import java.util.Properties

/**
 * Desktop has no Keystore; the token lives in a properties file locked to the owner (0600) in the
 * app data dir. Adequate for a personal machine; an OS keychain could replace this later.
 */
class DesktopSecureStore : SecureStore {
    private val file = File(appDataDir(), "sync.properties")
    private val props = Properties().apply {
        if (file.exists()) file.inputStream().use { load(it) }
    }

    override fun getString(key: String): String? = props.getProperty(key)

    override fun putString(key: String, value: String) {
        props.setProperty(key, value)
        persist()
    }

    override fun remove(key: String) {
        props.remove(key)
        persist()
    }

    private fun persist() {
        file.outputStream().use { props.store(it, "minoreader sync — keep private") }
        runCatching {
            Files.setPosixFilePermissions(
                file.toPath(),
                setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
            )
        }
    }
}
