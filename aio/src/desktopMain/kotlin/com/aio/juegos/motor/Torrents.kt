package com.aio.juegos.motor

import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.security.MessageDigest

/** Turns a .torrent file into a magnet link (info hash, name and trackers), for debrid services. */
internal object TorrentFiles {
    class BencodeException(message: String) : Exception(message)

    private class Reader(val data: ByteArray) {
        var pos = 0

        fun peek(): Int = if (pos < data.size) data[pos].toInt() else throw BencodeException("Fin inesperado")

        /** Parses one value; returns it and leaves [pos] after it. */
        fun value(): Any = when (val c = peek().toChar()) {
            'i' -> {
                pos++
                val end = indexOf('e')
                val number = String(data, pos, end - pos, Charsets.US_ASCII).toLong()
                pos = end + 1
                number
            }
            'l' -> {
                pos++
                val list = ArrayList<Any>()
                while (peek().toChar() != 'e') list += value()
                pos++
                list
            }
            'd' -> {
                pos++
                val map = LinkedHashMap<String, Any>()
                while (peek().toChar() != 'e') {
                    val key = String(bytes(), Charsets.UTF_8)
                    map[key] = value()
                }
                pos++
                map
            }
            in '0'..'9' -> bytes()
            else -> throw BencodeException("Carácter inesperado '$c'")
        }

        fun bytes(): ByteArray {
            val colon = indexOf(':')
            val length = String(data, pos, colon - pos, Charsets.US_ASCII).toInt()
            val start = colon + 1
            if (length < 0 || start + length > data.size) throw BencodeException("Longitud inválida")
            pos = start + length
            return data.copyOfRange(start, start + length)
        }

        private fun indexOf(ch: Char): Int {
            var i = pos
            while (i < data.size && data[i].toInt().toChar() != ch) i++
            if (i >= data.size) throw BencodeException("Fin inesperado")
            return i
        }
    }

    data class Info(val infoHash: String, val name: String?, val trackers: List<String>, val totalBytes: Long?)

    fun read(torrent: ByteArray): Info {
        val reader = Reader(torrent)
        if (reader.peek().toChar() != 'd') throw BencodeException("No es un archivo .torrent")
        reader.pos++
        var infoStart = -1
        var infoEnd = -1
        var info: Map<*, *>? = null
        val trackers = ArrayList<String>()
        while (reader.peek().toChar() != 'e') {
            val key = String(reader.bytes(), Charsets.UTF_8)
            if (key == "info") {
                infoStart = reader.pos
                info = reader.value() as? Map<*, *>
                infoEnd = reader.pos
            } else {
                val value = reader.value()
                when (key) {
                    "announce" -> (value as? ByteArray)?.let { trackers += String(it, Charsets.UTF_8) }
                    "announce-list" -> (value as? List<*>)?.forEach { tier ->
                        (tier as? List<*>)?.forEach { (it as? ByteArray)?.let { b -> trackers += String(b, Charsets.UTF_8) } }
                    }
                }
            }
        }
        if (infoStart < 0 || info == null) throw BencodeException("El .torrent no tiene sección info")
        val hash = MessageDigest.getInstance("SHA-1").digest(torrent.copyOfRange(infoStart, infoEnd))
            .joinToString("") { "%02x".format(it) }
        val name = (info["name.utf-8"] as? ByteArray ?: info["name"] as? ByteArray)?.let { String(it, Charsets.UTF_8) }
        val total = (info["length"] as? Long) ?: (info["files"] as? List<*>)?.sumOf { ((it as? Map<*, *>)?.get("length") as? Long) ?: 0L }
        return Info(hash, name, trackers.distinct(), total)
    }

    fun magnet(info: Info): String {
        val out = ByteArrayOutputStream()
        val parts = mutableListOf("xt=urn:btih:${info.infoHash}")
        info.name?.let { parts += "dn=" + URLEncoder.encode(it, Charsets.UTF_8) }
        info.trackers.take(20).forEach { parts += "tr=" + URLEncoder.encode(it, Charsets.UTF_8) }
        out.write(("magnet:?" + parts.joinToString("&")).toByteArray())
        return out.toString(Charsets.UTF_8)
    }

    /** The BitTorrent info hash inside a magnet link (lower-case hex), if it has one. */
    fun hashOf(magnet: String): String? =
        Regex("""xt=urn:btih:([a-zA-Z0-9]+)""").find(magnet)?.groupValues?.get(1)?.lowercase()
}
