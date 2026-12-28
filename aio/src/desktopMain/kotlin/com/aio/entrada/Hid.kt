package com.aio.entrada

import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import com.sun.jna.win32.StdCallLibrary

/** Un aparato HID que se ve en el sistema (todavía sin abrir). */
data class InfoHid(
    val ruta: String,
    val vendor: Int,
    val producto: Int,
    val nombre: String,
    /** USB o Bluetooth, según la ruta del aparato. */
    val bluetooth: Boolean,
    /** Largo de los reportes de entrada y de salida con su número de reporte (HidP_GetCaps). */
    val largoEntrada: Int,
    val largoSalida: Int,
    val largoCaracteristica: Int,
    /** Página y uso de arriba (1 y 5: control de juego). */
    val pagina: Int,
    val uso: Int,
)

/** Un aparato HID abierto. */
interface AparatoHid {
    /** Lee un reporte de entrada: los bytes leídos, 0 si pasaron [esperaMs] sin nada, −1 si el aparato se fue. */
    fun leer(buffer: ByteArray, esperaMs: Int): Int
    /** Manda un reporte de salida (con su número de reporte en el primer byte). */
    fun escribir(datos: ByteArray): Boolean
    /** Lee un reporte de característica (el primer byte es su número). */
    fun caracteristica(numero: Int, largo: Int): ByteArray?
    fun cerrar()
}

/** De dónde salen los aparatos HID: Windows por hid.dll y SetupAPI; en otro sistema, ninguno. */
interface BusHid {
    fun listar(): List<InfoHid>
    fun abrir(info: InfoHid): AparatoHid?
}

object SinHid : BusHid {
    override fun listar() = emptyList<InfoHid>()
    override fun abrir(info: InfoHid): AparatoHid? = null
}

/**
 * HID de Windows con JNA sobre hid.dll, setupapi.dll y kernel32.dll (nada que no estuviera ya en AIO). Los aparatos se
 * leen con ReadFile en modo asíncrono (para poder esperar con tiempo y cancelar). Solo Windows: en otro sistema
 * [disponible] es falso y no se hace nada. NO SE PUEDE PROBAR FUERA DE WINDOWS: se compila aquí y se revisa por lectura.
 */
object HidWindows : BusHid {
    private interface Hid : StdCallLibrary {
        fun HidD_GetHidGuid(guid: Pointer)
        fun HidD_GetAttributes(h: Pointer, atributos: Pointer): Boolean
        fun HidD_GetProductString(h: Pointer, buffer: Pointer, largo: Int): Boolean
        fun HidD_GetPreparsedData(h: Pointer, datos: PointerByReference): Boolean
        fun HidD_FreePreparsedData(datos: Pointer): Boolean
        fun HidD_GetFeature(h: Pointer, buffer: Pointer, largo: Int): Boolean
        fun HidP_GetCaps(datos: Pointer, caps: Pointer): Int
    }

    private interface SetupApi : StdCallLibrary {
        fun SetupDiGetClassDevsW(guid: Pointer, enumerador: Pointer?, ventana: Pointer?, banderas: Int): Pointer
        fun SetupDiEnumDeviceInterfaces(conjunto: Pointer, info: Pointer?, guid: Pointer, indice: Int, datos: Pointer): Boolean
        fun SetupDiGetDeviceInterfaceDetailW(conjunto: Pointer, datos: Pointer, detalle: Pointer?, largo: Int, necesario: IntByReference?, info: Pointer?): Boolean
        fun SetupDiDestroyDeviceInfoList(conjunto: Pointer): Boolean
    }

    private interface Kernel : StdCallLibrary {
        fun CreateFileW(nombre: WString, acceso: Int, compartir: Int, seguridad: Pointer?, apertura: Int, banderas: Int, plantilla: Pointer?): Pointer
        fun ReadFile(h: Pointer, buffer: Pointer, largo: Int, leidos: IntByReference?, solapado: Pointer?): Boolean
        fun WriteFile(h: Pointer, buffer: Pointer, largo: Int, escritos: IntByReference?, solapado: Pointer?): Boolean
        fun GetOverlappedResult(h: Pointer, solapado: Pointer, bytes: IntByReference, esperar: Boolean): Boolean
        fun CreateEventW(seguridad: Pointer?, manual: Boolean, inicial: Boolean, nombre: WString?): Pointer
        fun WaitForSingleObject(h: Pointer, ms: Int): Int
        fun ResetEvent(h: Pointer): Boolean
        fun CancelIoEx(h: Pointer, solapado: Pointer?): Boolean
        fun CloseHandle(h: Pointer): Boolean
        fun GetLastError(): Int
    }

    private val hid: Hid? = cargar("hid", Hid::class.java)
    private val setup: SetupApi? = cargar("setupapi", SetupApi::class.java)
    private val kernel: Kernel? = cargar("kernel32", Kernel::class.java)

    private fun <T : Library> cargar(nombre: String, clase: Class<T>): T? =
        if (!System.getProperty("os.name", "").contains("win", true)) null else runCatching { Native.load(nombre, clase) }.getOrNull()

    val disponible get() = hid != null && setup != null && kernel != null

    private const val DIGCF_PRESENT = 0x02
    private const val DIGCF_DEVICEINTERFACE = 0x10
    private const val GENERIC_READ = 0x80000000.toInt()
    private const val GENERIC_WRITE = 0x40000000
    private const val FILE_SHARE_READ = 1
    private const val FILE_SHARE_WRITE = 2
    private const val OPEN_EXISTING = 3
    private const val FILE_FLAG_OVERLAPPED = 0x40000000
    private const val ERROR_IO_PENDING = 997
    private const val WAIT_OBJECT_0 = 0
    private const val HIDP_STATUS_SUCCESS = 0x110000

    private fun valido(h: Pointer) = Pointer.nativeValue(h) != -1L && Pointer.nativeValue(h) != 0L

    override fun listar(): List<InfoHid> {
        val h = hid ?: return emptyList()
        val s = setup ?: return emptyList()
        val k = kernel ?: return emptyList()
        val salida = mutableListOf<InfoHid>()
        val guid = Memory(16)
        h.HidD_GetHidGuid(guid)
        val conjunto = s.SetupDiGetClassDevsW(guid, null, null, DIGCF_PRESENT or DIGCF_DEVICEINTERFACE)
        if (!valido(conjunto)) return emptyList()
        try {
            // SP_DEVICE_INTERFACE_DATA: DWORD cbSize, GUID, DWORD flags, ULONG_PTR reservado
            val tamanoDatos = if (Native.POINTER_SIZE == 8) 32 else 28
            var i = 0
            while (i < 256) {
                val datos = Memory(tamanoDatos.toLong()).apply { clear(); setInt(0, tamanoDatos) }
                if (!s.SetupDiEnumDeviceInterfaces(conjunto, null, guid, i++, datos)) break
                val ruta = rutaDe(s, conjunto, datos) ?: continue
                infoDe(h, k, ruta)?.let { salida += it }
            }
        } finally {
            s.SetupDiDestroyDeviceInfoList(conjunto)
        }
        return salida
    }

    /** La ruta del aparato (SP_DEVICE_INTERFACE_DETAIL_DATA_W: DWORD cbSize y luego la ruta en UTF-16). */
    private fun rutaDe(s: SetupApi, conjunto: Pointer, datos: Pointer): String? {
        val necesario = IntByReference()
        s.SetupDiGetDeviceInterfaceDetailW(conjunto, datos, null, 0, necesario, null)
        val n = necesario.value
        if (n <= 4 || n > 4096) return null
        val detalle = Memory(n.toLong()).apply { clear(); setInt(0, if (Native.POINTER_SIZE == 8) 8 else 6) }
        if (!s.SetupDiGetDeviceInterfaceDetailW(conjunto, datos, detalle, n, null, null)) return null
        return detalle.getWideString(4)
    }

    /** Abre la ruta solo para preguntarle quién es; null si no es un control de juego o no se puede. */
    private fun infoDe(h: Hid, k: Kernel, ruta: String): InfoHid? {
        // se mira primero la ruta (USB: vid_054c&pid_0ce6; Bluetooth: vid&0002054c_pid&0ce6): solo se abre lo que AIO sabe leer
        val vidRuta = Regex("vid[_&]([0-9a-f]{4,8})", RegexOption.IGNORE_CASE).find(ruta)?.groupValues?.get(1)?.takeLast(4)?.toInt(16) ?: return null
        val pidRuta = Regex("pid[_&]([0-9a-f]{4})", RegexOption.IGNORE_CASE).find(ruta)?.groupValues?.get(1)?.toInt(16) ?: return null
        if (!DualSense.esDualSense(vidRuta, pidRuta) && !esDualShock4(vidRuta, pidRuta) && !ControlNintendo.esNintendo(vidRuta, pidRuta)) return null
        val f = k.CreateFileW(WString(ruta), 0, FILE_SHARE_READ or FILE_SHARE_WRITE, null, OPEN_EXISTING, 0, null)
        if (!valido(f)) return null
        try {
            // HIDD_ATTRIBUTES: ULONG Size (12), USHORT VendorID, ProductID, VersionNumber
            val atributos = Memory(12).apply { clear(); setInt(0, 12) }
            if (!h.HidD_GetAttributes(f, atributos)) return null
            val vid = atributos.getShort(4).toInt() and 0xFFFF
            val pid = atributos.getShort(6).toInt() and 0xFFFF
            if (!DualSense.esDualSense(vid, pid) && !esDualShock4(vid, pid) && !ControlNintendo.esNintendo(vid, pid)) return null
            val pre = PointerByReference()
            if (!h.HidD_GetPreparsedData(f, pre)) return null
            try {
                // HIDP_CAPS: Usage, UsagePage, InputReportByteLength, OutputReportByteLength, FeatureReportByteLength (USHORT cada uno)
                val caps = Memory(64).apply { clear() }
                if (h.HidP_GetCaps(pre.value, caps) != HIDP_STATUS_SUCCESS) return null
                val uso = caps.getShort(0).toInt() and 0xFFFF
                val pagina = caps.getShort(2).toInt() and 0xFFFF
                // los controles son página 1 (escritorio genérico), uso 4 (joystick) o 5 (control de juego)
                if (pagina != 1 || (uso != 4 && uso != 5)) return null
                val nombre = Memory(256).apply { clear() }
                val texto = if (h.HidD_GetProductString(f, nombre, 254)) nombre.getWideString(0) else ""
                return InfoHid(
                    ruta, vid, pid, texto,
                    bluetooth = ruta.contains("bthenum", true) || ruta.contains("00001124-0000-1000-8000-00805f9b34fb", true) ||
                        ruta.contains("00001812-0000-1000-8000-00805f9b34fb", true),
                    largoEntrada = caps.getShort(4).toInt() and 0xFFFF,
                    largoSalida = caps.getShort(6).toInt() and 0xFFFF,
                    largoCaracteristica = caps.getShort(8).toInt() and 0xFFFF,
                    pagina = pagina, uso = uso,
                )
            } finally {
                h.HidD_FreePreparsedData(pre.value)
            }
        } finally {
            k.CloseHandle(f)
        }
    }

    override fun abrir(info: InfoHid): AparatoHid? {
        val h = hid ?: return null
        val k = kernel ?: return null
        var f = k.CreateFileW(WString(info.ruta), GENERIC_READ or GENERIC_WRITE, FILE_SHARE_READ or FILE_SHARE_WRITE, null, OPEN_EXISTING, FILE_FLAG_OVERLAPPED, null)
        // algunos aparatos no dejan escribir: se abre solo para leer (sin vibración)
        if (!valido(f)) f = k.CreateFileW(WString(info.ruta), GENERIC_READ, FILE_SHARE_READ or FILE_SHARE_WRITE, null, OPEN_EXISTING, FILE_FLAG_OVERLAPPED, null)
        if (!valido(f)) return null
        return Abierto(h, k, f, info)
    }

    private class Abierto(val h: Hid, val k: Kernel, val f: Pointer, val info: InfoHid) : AparatoHid {
        // OVERLAPPED: Internal, InternalHigh (punteros), Offset, OffsetHigh, hEvent
        private val tamanoSolapado = Native.POINTER_SIZE * 2 + 8 + Native.POINTER_SIZE
        private val posicionEvento = Native.POINTER_SIZE * 2 + 8
        private val evLectura = k.CreateEventW(null, true, false, null)
        private val solLectura = Memory(tamanoSolapado.toLong())
        private val bufLectura = Memory(maxOf(info.largoEntrada, 64).toLong())
        private var lecturaPendiente = false
        @Volatile private var cerrado = false

        private fun preparar(sol: Memory, ev: Pointer) {
            sol.clear()
            sol.setPointer(posicionEvento.toLong(), ev)
        }

        override fun leer(buffer: ByteArray, esperaMs: Int): Int {
            if (cerrado) return -1
            if (!lecturaPendiente) {
                k.ResetEvent(evLectura)
                preparar(solLectura, evLectura)
                val ok = k.ReadFile(f, bufLectura, minOf(buffer.size, bufLectura.size().toInt()), null, solLectura)
                if (!ok && k.GetLastError() != ERROR_IO_PENDING) return -1
                lecturaPendiente = true
            }
            val r = k.WaitForSingleObject(evLectura, esperaMs)
            if (r != WAIT_OBJECT_0) return if (cerrado) -1 else 0
            lecturaPendiente = false
            val n = IntByReference()
            if (!k.GetOverlappedResult(f, solLectura, n, false)) return -1
            bufLectura.read(0, buffer, 0, minOf(n.value, buffer.size))
            return n.value
        }

        override fun escribir(datos: ByteArray): Boolean {
            if (cerrado) return false
            val ev = k.CreateEventW(null, true, false, null)
            try {
                val sol = Memory(tamanoSolapado.toLong())
                preparar(sol, ev)
                // el reporte de salida debe medir lo que dice el aparato
                val largo = if (info.largoSalida > 0) info.largoSalida else datos.size
                val buf = Memory(largo.toLong()).apply { clear(); write(0, datos, 0, minOf(datos.size, largo)) }
                val ok = k.WriteFile(f, buf, largo, null, sol)
                if (!ok && k.GetLastError() != ERROR_IO_PENDING) return false
                if (k.WaitForSingleObject(ev, 500) != WAIT_OBJECT_0) { k.CancelIoEx(f, sol); return false }
                val n = IntByReference()
                return k.GetOverlappedResult(f, sol, n, false)
            } finally {
                k.CloseHandle(ev)
            }
        }

        override fun caracteristica(numero: Int, largo: Int): ByteArray? {
            if (cerrado) return null
            val buf = Memory(largo.toLong()).apply { clear(); setByte(0, numero.toByte()) }
            if (!h.HidD_GetFeature(f, buf, largo)) return null
            return buf.getByteArray(0, largo)
        }

        override fun cerrar() {
            if (cerrado) return
            cerrado = true
            runCatching { k.CancelIoEx(f, null) }
            runCatching { k.CloseHandle(f) }
            runCatching { k.CloseHandle(evLectura) }
        }
    }
}
