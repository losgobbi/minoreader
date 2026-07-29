package org.dev.minoreader.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import org.dev.minoreader.db.MinoDb
import java.io.File

class DesktopSqlDriverFactory : SqlDriverFactory {
    override fun create(): SqlDriver {
        val dbFile = File(appDataDir(), "minoreader.db")
        val isNew = !dbFile.exists()
        val driver = JdbcSqliteDriver("jdbc:sqlite:${dbFile.absolutePath}")
        val schema = MinoDb.Schema

        if (isNew) {
            schema.create(driver)
            driver.setUserVersion(schema.version)
        } else {
            // DBs created before version tracking report user_version 0 but already hold the
            // v1 schema, so treat 0 as 1 and apply only the newer migrations (never re-create v1).
            val from = driver.userVersion().let { if (it == 0L) 1L else it }
            if (from < schema.version) {
                schema.migrate(driver, from, schema.version)
                driver.setUserVersion(schema.version)
            }
        }
        driver.execute(null, "PRAGMA foreign_keys=ON;", 0)
        return driver
    }
}

private fun SqlDriver.userVersion(): Long =
    executeQuery(null, "PRAGMA user_version", { cursor ->
        cursor.next()
        QueryResult.Value(cursor.getLong(0) ?: 0L)
    }, 0).value

private fun SqlDriver.setUserVersion(version: Long) {
    execute(null, "PRAGMA user_version = $version", 0)
}

/** Per-OS data directory (Linux: ~/.local/share/minoreader). */
fun appDataDir(): File {
    val home = System.getProperty("user.home")
    val os = System.getProperty("os.name").lowercase()
    val dir = when {
        os.contains("win") -> File(System.getenv("APPDATA") ?: home, "minoreader")
        os.contains("mac") -> File(home, "Library/Application Support/minoreader")
        else -> File(System.getenv("XDG_DATA_HOME") ?: "$home/.local/share", "minoreader")
    }
    if (!dir.exists()) dir.mkdirs()
    return dir
}
