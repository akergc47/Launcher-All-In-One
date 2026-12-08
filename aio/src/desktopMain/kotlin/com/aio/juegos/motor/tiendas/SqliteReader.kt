package com.aio.juegos.motor.tiendas

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.sql.Connection
import java.sql.DriverManager

/**
 * Reads another app's SQLite database (GOG Galaxy, Amazon Games) without ever locking or changing
 * it: the file (and its write-ahead log) is copied to a temporary folder first.
 */
internal object SqliteReader {
    fun <T> read(database: Path, block: (Connection) -> T): T? {
        if (!Files.isRegularFile(database)) return null
        val tempDir = runCatching { Files.createTempDirectory("aio-sqlite") }.getOrNull() ?: return null
        return try {
            val copy = tempDir.resolve(database.fileName.toString())
            Files.copy(database, copy, StandardCopyOption.REPLACE_EXISTING)
            listOf("-wal", "-shm").forEach { suffix ->
                val side = database.resolveSibling(database.fileName.toString() + suffix)
                if (Files.isRegularFile(side)) {
                    runCatching { Files.copy(side, tempDir.resolve(side.fileName.toString()), StandardCopyOption.REPLACE_EXISTING) }
                }
            }
            runCatching { Class.forName("org.sqlite.JDBC") }
            DriverManager.getConnection("jdbc:sqlite:" + copy.toAbsolutePath().toString().replace('\\', '/')).use { connection ->
                block(connection)
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching {
                Files.walk(tempDir).use { s -> s.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) } }
            }
        }
    }

    fun columns(connection: Connection, table: String): Set<String> = runCatching {
        connection.createStatement().use { st ->
            st.executeQuery("PRAGMA table_info(\"$table\")").use { rs ->
                val out = HashSet<String>()
                while (rs.next()) out += rs.getString("name")
                out
            }
        }
    }.getOrDefault(emptySet())

    fun tables(connection: Connection): Set<String> = runCatching {
        connection.createStatement().use { st ->
            st.executeQuery("SELECT name FROM sqlite_master WHERE type='table'").use { rs ->
                val out = HashSet<String>()
                while (rs.next()) out += rs.getString(1)
                out
            }
        }
    }.getOrDefault(emptySet())

    /** Runs [sql] and maps each row to column-name → text. */
    fun rows(connection: Connection, sql: String): List<Map<String, String?>> = runCatching {
        connection.createStatement().use { st ->
            st.executeQuery(sql).use { rs ->
                val meta = rs.metaData
                val names = (1..meta.columnCount).map { meta.getColumnLabel(it) }
                val out = ArrayList<Map<String, String?>>()
                while (rs.next()) {
                    out += names.mapIndexed { i, name -> name to rs.getString(i + 1) }.toMap()
                }
                out
            }
        }
    }.getOrDefault(emptyList())
}
