package com.aio.juegos.motor

/**
 * Valve's text KeyValues format (libraryfolders.vdf, appmanifest_*.acf, loginusers.vdf,
 * localconfig.vdf). Keys are matched case-insensitively, as Steam itself does.
 */
internal class VdfNode(
    val children: MutableMap<String, VdfNode> = linkedMapOf(),
    var value: String? = null,
) {
    operator fun get(key: String): VdfNode? =
        children[key] ?: children.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value

    fun string(key: String): String? = get(key)?.value

    fun long(key: String): Long? = string(key)?.trim()?.toLongOrNull()

    /** Follows a path of keys, e.g. path("UserLocalConfigStore", "Software", "Valve", "Steam", "apps"). */
    fun path(vararg keys: String): VdfNode? {
        var node: VdfNode? = this
        for (key in keys) node = node?.get(key) ?: return null
        return node
    }

    val entries: List<Pair<String, VdfNode>> get() = children.entries.map { it.key to it.value }
}

internal object Vdf {
    fun parse(text: String): VdfNode {
        val root = VdfNode()
        val stack = ArrayDeque<VdfNode>()
        stack.addLast(root)
        var pendingKey: String? = null
        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            when {
                c.isWhitespace() -> i++
                c == '/' && i + 1 < n && text[i + 1] == '/' -> {
                    while (i < n && text[i] != '\n') i++
                }
                c == '{' -> {
                    val node = VdfNode()
                    val key = pendingKey ?: ""
                    stack.last().children[key] = node
                    stack.addLast(node)
                    pendingKey = null
                    i++
                }
                c == '}' -> {
                    if (stack.size > 1) stack.removeLast()
                    pendingKey = null
                    i++
                }
                c == '"' -> {
                    val sb = StringBuilder()
                    i++
                    while (i < n && text[i] != '"') {
                        if (text[i] == '\\' && i + 1 < n) {
                            when (val next = text[i + 1]) {
                                'n' -> sb.append('\n')
                                't' -> sb.append('\t')
                                '\\' -> sb.append('\\')
                                '"' -> sb.append('"')
                                else -> {
                                    sb.append('\\')
                                    sb.append(next)
                                }
                            }
                            i += 2
                        } else {
                            sb.append(text[i])
                            i++
                        }
                    }
                    i++ // closing quote
                    val token = sb.toString()
                    if (pendingKey == null) {
                        pendingKey = token
                    } else {
                        stack.last().children[pendingKey!!] = VdfNode(value = token)
                        pendingKey = null
                    }
                }
                else -> {
                    // Unquoted token (rare in Steam files) up to whitespace or a brace.
                    val start = i
                    while (i < n && !text[i].isWhitespace() && text[i] != '{' && text[i] != '}' && text[i] != '"') i++
                    val token = text.substring(start, i)
                    if (token.startsWith("[") && token.endsWith("]")) {
                        // Conditional like [$WIN32]: ignored.
                    } else if (pendingKey == null) {
                        pendingKey = token
                    } else {
                        stack.last().children[pendingKey!!] = VdfNode(value = token)
                        pendingKey = null
                    }
                }
            }
        }
        return root
    }
}
