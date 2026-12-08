package com.aio.juegos.motor

import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.ptr.IntByReference

/**
 * Frames per second of the game in front, read from RivaTuner Statistics Server (RTSS, the one
 * that comes with MSI Afterburner). RTSS measures every game it hooks and shares the numbers in a
 * block of memory ("RTSSSharedMemoryV2"); reading it costs nothing. Without RTSS there's no FPS.
 */
internal object RtssFps {
    private const val FILE_MAP_READ = 0x0004
    private const val SIGNATURE = 0x52545353 // 'RTSS'

    /** One reading: the game's name (exe) and its FPS. */
    data class Reading(val processId: Int, val name: String, val fps: Double)

    enum class Status { OK, NOT_RUNNING, NO_GAME }

    /** The FPS of the window in front (or of the game RTSS updated last), and why there's none. */
    fun read(): Pair<Status, Reading?> {
        if (!WinEnv.isWindows) return Status.NOT_RUNNING to null
        val kernel = runCatching { Kernel32.INSTANCE }.getOrNull() ?: return Status.NOT_RUNNING to null
        val mapping: WinNT.HANDLE = runCatching { kernel.OpenFileMapping(FILE_MAP_READ, false, "RTSSSharedMemoryV2") }.getOrNull()
            ?: return Status.NOT_RUNNING to null
        try {
            val view = kernel.MapViewOfFile(mapping, FILE_MAP_READ, 0, 0, 0) ?: return Status.NOT_RUNNING to null
            try {
                val entries = parse(view)
                if (entries == null) return Status.NOT_RUNNING to null
                val front = foregroundPid()
                val pick = entries.firstOrNull { it.processId == front && it.fps > 0 }
                    ?: entries.filter { it.fps > 0 }.maxByOrNull { it.fps }
                return if (pick != null) Status.OK to pick else Status.NO_GAME to null
            } finally {
                runCatching { kernel.UnmapViewOfFile(view) }
            }
        } finally {
            runCatching { kernel.CloseHandle(mapping) }
        }
    }

    /** The app entries of the RTSS memory (null when it isn't RTSS's or RTSS closed). */
    internal fun parse(memory: Pointer): List<Reading>? {
        val signature = memory.getInt(0)
        val version = memory.getInt(4)
        if (signature != SIGNATURE || version < 0x00020000) return null
        val entrySize = memory.getInt(8)
        val arrayOffset = memory.getInt(12)
        val arraySize = memory.getInt(16)
        if (entrySize <= 0 || arraySize <= 0 || arraySize > 512) return emptyList()
        val result = ArrayList<Reading>()
        for (i in 0 until arraySize) {
            val base = arrayOffset.toLong() + i.toLong() * entrySize
            val pid = memory.getInt(base)
            if (pid == 0) continue
            val name = memory.getString(base + 4, "windows-1252").substringAfterLast('\\').take(80)
            val time0 = memory.getInt(base + 268).toLong() and 0xFFFFFFFFL
            val time1 = memory.getInt(base + 272).toLong() and 0xFFFFFFFFL
            val frames = memory.getInt(base + 276).toLong() and 0xFFFFFFFFL
            val fps = if (time0 != 0L && time1 > time0 && frames > 0) 1000.0 * frames / (time1 - time0) else 0.0
            result += Reading(pid, name, fps)
        }
        return result
    }

    private fun foregroundPid(): Int = runCatching {
        val hwnd = User32.INSTANCE.GetForegroundWindow() ?: return 0
        val pid = IntByReference()
        User32.INSTANCE.GetWindowThreadProcessId(hwnd, pid)
        pid.value
    }.getOrDefault(0)
}
