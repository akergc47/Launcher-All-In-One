package com.aio.juegos.motor

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.platform.win32.WinReg

/**
 * Small, never-throwing wrapper over the Windows registry (through JNA, so names with accents and
 * other non-ASCII characters come back intact). Paths look like "HKLM\SOFTWARE\Valve\Steam".
 * Every call returns null / empty off Windows.
 */
internal object WinRegistry {
    private fun split(path: String): Pair<WinReg.HKEY, String>? {
        val normalized = path.replace('/', '\\').trim('\\')
        val rootName = normalized.substringBefore('\\').uppercase()
        val rest = normalized.substringAfter('\\', "")
        val root = when (rootName) {
            "HKLM", "HKEY_LOCAL_MACHINE" -> WinReg.HKEY_LOCAL_MACHINE
            "HKCU", "HKEY_CURRENT_USER" -> WinReg.HKEY_CURRENT_USER
            "HKCR", "HKEY_CLASSES_ROOT" -> WinReg.HKEY_CLASSES_ROOT
            "HKU", "HKEY_USERS" -> WinReg.HKEY_USERS
            else -> return null
        }
        return root to rest
    }

    fun keyExists(path: String): Boolean {
        if (!WinEnv.isWindows) return false
        val (root, key) = split(path) ?: return false
        return runCatching { Advapi32Util.registryKeyExists(root, key) }.getOrDefault(false)
    }

    /** Names of the direct sub keys. */
    fun subKeys(path: String, view64: Boolean = false): List<String> {
        if (!WinEnv.isWindows) return emptyList()
        val (root, key) = split(path) ?: return emptyList()
        return runCatching {
            if (view64) {
                Advapi32Util.registryGetKeys(root, key, WinNT.KEY_WOW64_64KEY).toList()
            } else {
                Advapi32Util.registryGetKeys(root, key).toList()
            }
        }.getOrDefault(emptyList())
    }

    /** All values of a key as strings (numbers are turned into their decimal text). */
    fun values(path: String, view64: Boolean = false): Map<String, String> {
        if (!WinEnv.isWindows) return emptyMap()
        val (root, key) = split(path) ?: return emptyMap()
        return runCatching {
            val raw = if (view64) {
                Advapi32Util.registryGetValues(root, key, WinNT.KEY_WOW64_64KEY)
            } else {
                Advapi32Util.registryGetValues(root, key)
            }
            raw.mapNotNull { (name, value) ->
                val text = when (value) {
                    is String -> value
                    is Number -> value.toString()
                    is Array<*> -> value.joinToString("\n")
                    else -> null
                }
                text?.let { name to it }
            }.toMap()
        }.getOrDefault(emptyMap())
    }

    fun queryValue(path: String, name: String): String? = values(path)[name]
        ?: values(path).entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    fun setString(path: String, name: String, value: String): Boolean {
        if (!WinEnv.isWindows) return false
        val (root, key) = split(path) ?: return false
        return runCatching {
            if (!Advapi32Util.registryKeyExists(root, key)) Advapi32Util.registryCreateKey(root, key)
            Advapi32Util.registrySetStringValue(root, key, name, value)
            true
        }.getOrDefault(false)
    }

    fun deleteValue(path: String, name: String): Boolean {
        if (!WinEnv.isWindows) return false
        val (root, key) = split(path) ?: return false
        return runCatching {
            if (Advapi32Util.registryValueExists(root, key, name)) Advapi32Util.registryDeleteValue(root, key, name)
            true
        }.getOrDefault(false)
    }

    /** Deletes a key with everything under it. */
    fun deleteKeyTree(path: String): Boolean {
        if (!WinEnv.isWindows) return false
        val (root, key) = split(path) ?: return false
        fun delete(k: String) {
            runCatching { Advapi32Util.registryGetKeys(root, k).toList() }.getOrDefault(emptyList()).forEach { delete("$k\\$it") }
            Advapi32Util.registryDeleteKey(root, k)
        }
        return runCatching {
            if (Advapi32Util.registryKeyExists(root, key)) delete(key)
            true
        }.getOrDefault(false)
    }

    /** One entry of "Apps & features" (the Uninstall keys). */
    data class InstalledProgram(
        val keyName: String,
        val displayName: String,
        val publisher: String?,
        val installLocation: String?,
        val displayIcon: String?,
        val uninstallString: String?,
        val estimatedSizeKb: Long?,
        val installDate: String?,
    )

    private val uninstallRoots = listOf(
        "HKLM\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Uninstall",
        "HKLM\\SOFTWARE\\WOW6432Node\\Microsoft\\Windows\\CurrentVersion\\Uninstall",
        "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall",
    )

    fun installedPrograms(): List<InstalledProgram> {
        if (!WinEnv.isWindows) return emptyList()
        val seen = HashSet<String>()
        val out = ArrayList<InstalledProgram>()
        for (root in uninstallRoots) {
            for (sub in subKeys(root)) {
                val values = values("$root\\$sub")
                val name = values["DisplayName"]?.trim().orEmpty()
                if (name.isBlank()) continue
                if (values["SystemComponent"] == "1") continue
                if (values["ParentKeyName"] != null) continue // updates and patches
                val dedupe = name.lowercase() + "|" + values["InstallLocation"].orEmpty().lowercase()
                if (!seen.add(dedupe)) continue
                out += InstalledProgram(
                    keyName = sub,
                    displayName = name,
                    publisher = values["Publisher"]?.trim()?.takeIf { it.isNotBlank() },
                    installLocation = values["InstallLocation"]?.trim()?.trim('"')?.takeIf { it.isNotBlank() },
                    displayIcon = values["DisplayIcon"]?.trim()?.takeIf { it.isNotBlank() },
                    uninstallString = values["UninstallString"]?.trim()?.takeIf { it.isNotBlank() },
                    estimatedSizeKb = values["EstimatedSize"]?.toLongOrNull(),
                    installDate = values["InstallDate"],
                )
            }
        }
        return out
    }
}
