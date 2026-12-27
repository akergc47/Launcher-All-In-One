package com.aio.conexiones

import com.aio.juegos.motor.ProcessRunner
import com.aio.juegos.motor.SystemActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Windows de verdad, por medio del [Ayudante]. No pide permisos de administrador: lo que los necesite se avisa y ya. */
internal class ProveedorWindows(
    private val canal: CanalWindows,
    /** Cuánto se espera entre pregunta y pregunta de lo que tarda (las pruebas, casi nada). */
    private val paso: Long = 500,
    private val bateria: () -> Pair<Int?, Boolean> = { SystemActions.stats().let { it.batteryPercent to (it.charging == true) } },
    private val abrir: (String) -> Unit = { ProcessRunner.openUri(it) },
) : ProveedorConexiones {
    private suspend fun pedir(que: String, vararg con: Pair<String, Any?>, segundos: Int = 12): JSONObject =
        withContext(Dispatchers.IO) { canal.pedir(que, JSONObject().apply { con.forEach { (k, v) -> put(k, v) } }, segundos) }

    /** Pregunta cada [paso] hasta que [listo] no sea null, a lo más [ms]. */
    private suspend fun <T : Any> hasta(ms: Long, listo: suspend () -> T?): T? {
        repeat((ms / 500).toInt()) { delay(paso); listo()?.let { return it } }
        return null
    }

    // ───────────── Bluetooth

    override suspend fun bluetooth() = LecturasWindows.bluetooth(pedir("bt.leer", segundos = 25))
    override suspend fun encenderBluetooth(si: Boolean) { pedir("radio.poner", "clase" to "Bluetooth", "encender" to si, segundos = 15) }
    override suspend fun buscarBluetooth() { pedir("bt.buscar") }
    override suspend fun vistosBluetooth() = LecturasWindows.busqueda(pedir("bt.vistos"))
    override suspend fun pararBluetooth() { pedir("bt.parar") }

    override suspend fun emparejar(d: DispositivoBluetooth, preguntar: (PreguntaPareja?) -> Unit) {
        pedir("bt.emparejar", "id" to d.ids.first())
        try {
            val r = hasta(90_000) {
                val o = pedir("bt.pareja")
                preguntar(LecturasWindows.pregunta(o))
                o.takeIf { it.optString("estado") != "corriendo" }
            } ?: throw FallaConexion(LecturasWindows.motivoPareja("AuthenticationTimeout"))
            if (r.optString("estado") != "lista") throw FallaConexion(LecturasWindows.motivoPareja(r.optString("motivo")))
        } finally { preguntar(null) }
    }

    override suspend fun responderPareja(si: Boolean, pin: String) { pedir("bt.responder", "si" to si, "pin" to pin) }

    private fun datos(d: DispositivoBluetooth) = arrayOf("ids" to JSONArray(d.ids), "contenedor" to d.contenedor, "direccion" to d.direccion)
    private suspend fun quedo(d: DispositivoBluetooth, conectado: Boolean, ms: Long) = hasta(ms) { bluetooth().emparejados.firstOrNull { it.clave == d.clave }?.takeIf { it.conectado == conectado } } != null

    override suspend fun conectar(d: DispositivoBluetooth) {
        val medio = pedir("bt.conectar", *datos(d), segundos = 20).optString("medio")
        if (!quedo(d, true, 15_000)) throw FallaConexion(
            if (medio == "sonido") "No contestó. Revisa que esté encendido, cerca y sin usarse en otro equipo."
            else "Enciéndelo o presiona uno de sus botones: este tipo de dispositivo se conecta solo.",
        )
    }

    override suspend fun desconectar(d: DispositivoBluetooth) {
        pedir("bt.desconectar", *datos(d), segundos = 20)
        if (!quedo(d, false, 8_000)) throw FallaConexion("Sigue conectado: volvió a enlazarse solo. Apágalo para soltarlo.")
    }

    override suspend fun olvidar(d: DispositivoBluetooth) { pedir("bt.olvidar", "ids" to JSONArray(d.ids), segundos = 35) }

    // ───────────── Wi-Fi

    override suspend fun wifi() = LecturasWindows.wifi(pedir("wifi.leer", segundos = 15))
    override suspend fun encenderWifi(si: Boolean) { pedir("radio.poner", "clase" to "WiFi", "encender" to si, segundos = 15) }
    override suspend fun buscarRedes() { pedir("wifi.buscar") }

    override suspend fun conectarGuardada(perfil: String) {
        pedir("wifi.conectar", "perfil" to perfil)
        esperarWifi("No se pudo conectar. Si cambió la contraseña, olvida la red y conéctate otra vez.")
    }

    override suspend fun conectarNueva(red: RedWifi, contrasena: String) {
        if (!red.seguridad.nueva) throw Ayudante.falla("seguridad")
        if (red.seguridad.pideClave) LecturasWindows.problemaDeClave(contrasena)?.let { throw FallaConexion(it) }
        pedir("wifi.conectar", "ssid" to red.ssid, "hex" to red.hex, "seguridad" to red.seguridad.clave, "clave" to if (red.seguridad.pideClave) contrasena else "")
        esperarWifi(if (red.seguridad.pideClave) "No se pudo conectar. Revisa la contraseña." else "No se pudo conectar. Acércate más a la red.")
    }

    private suspend fun esperarWifi(siNo: String) {
        val r = hasta(25_000) { pedir("wifi.conexion").optString("estado").takeIf { it != "corriendo" } }
        if (r == "lista") return
        // la contraseña equivocada no se queda guardada en Windows
        pedir("wifi.rendirse")
        throw FallaConexion(siNo)
    }

    override suspend fun desconectarWifi() { pedir("wifi.desconectar") }
    override suspend fun olvidarRed(perfil: String) { pedir("wifi.olvidar", "perfil" to perfil) }
    override suspend fun abrirUbicacion() = withContext(Dispatchers.IO) { abrir("ms-settings:privacy-location") }

    // ───────────── Monitores

    override suspend fun pantallas() = LecturasWindows.pantallas(pedir("pantallas.leer"))
    override suspend fun proyectar(p: Proyeccion) { pedir("pantallas.proyectar", "que" to p.numero, segundos = 20) }
    override suspend fun ponerModo(monitor: String, modo: ModoMonitor, guardar: Boolean) {
        pedir("pantallas.modo", "id" to monitor, "ancho" to modo.ancho, "alto" to modo.alto, "hz" to modo.hz, "guardar" to guardar, segundos = 20)
    }
    override suspend fun ponerPrincipal(monitor: String) { pedir("pantallas.principal", "id" to monitor, segundos = 20) }

    // ───────────── Sonido y brillo

    override suspend fun sonido() = LecturasWindows.sonido(pedir("sonido.leer"))
    override suspend fun ponerVolumen(n: Int) { pedir("sonido.volumen", "nivel" to n.coerceIn(0, 100)) }
    override suspend fun silenciar(si: Boolean) { pedir("sonido.silencio", "si" to si) }
    override suspend fun ponerVolumenApp(nombre: String, n: Int, silencio: Boolean) { pedir("sonido.app", "nombre" to nombre, "nivel" to n.coerceIn(0, 100), "silencio" to silencio) }
    override suspend fun elegirAparato(id: String) { pedir("sonido.elegir", "id" to id) }

    override suspend fun brillo() = LecturasWindows.brillo(pedir("brillo.leer", segundos = 20))
        .ifEmpty { throw FallaConexion("Esta pantalla no deja cambiar su brillo desde Windows. Usa los botones del monitor; en algunos hay que encender «DDC/CI» en su menú.") }
    override suspend fun ponerBrillo(id: String, n: Int) { pedir("brillo.poner", "id" to id, "nivel" to n.coerceIn(0, 100)) }

    // ───────────── Sistema

    /** Lo que estaba encendido antes del modo avión: al quitarlo solo eso regresa. */
    private var antesDelAvion: List<String> = emptyList()

    override suspend fun sistema(): SistemaPc {
        val (b, cargando) = withContext(Dispatchers.IO) { bateria() }
        return LecturasWindows.sistema(pedir("sistema.leer"), b, cargando)
    }

    override suspend fun modoAvion(si: Boolean) {
        if (si) antesDelAvion = LecturasWindows.radiosEncendidas(pedir("sistema.leer"))
        val solo = antesDelAvion
        if (solo.isEmpty()) pedir("radio.poner", "clase" to "todas", "encender" to !si, segundos = 25)
        else pedir("radio.poner", "clase" to "todas", "solo" to JSONArray(solo), "encender" to !si, segundos = 25)
    }

    override suspend fun ponerEnergia(m: ModoEnergia) { pedir("sistema.energia", "modo" to m.ordinal) }

    override fun cerrar() = canal.cerrar()
}
