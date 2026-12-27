package com.aio.conexiones

import kotlinx.coroutines.delay

/**
 * Un equipo de mentira, en memoria: para las pruebas y para lo que no es Windows ([sinNada]: por qué no hay nada que manejar). Hace lo que
 * se le pide y lo recuerda; [fallas] dice qué cosas fallan y con qué motivo.
 */
class ProveedorSimulado(private val sinNada: String? = null, private val tardanza: Long = 0) : ProveedorConexiones {
    var bt = EstadoBluetooth(
        true,
        listOf(
            DispositivoBluetooth(listOf("bt1"), "Audífonos WH-1000XM5", "AA:BB:CC:00:00:01", tipo = TipoBluetooth.Audio, conectado = true, bateria = 80),
            DispositivoBluetooth(listOf("bt2"), "Xbox Wireless Controller", "AA:BB:CC:00:00:02", tipo = TipoBluetooth.Control, conectado = true, bateria = 45),
            DispositivoBluetooth(listOf("bt3"), "Bocina de la sala", "AA:BB:CC:00:00:03", tipo = TipoBluetooth.Audio),
            DispositivoBluetooth(listOf("bt4"), "Teclado K380", "AA:BB:CC:00:00:04", tipo = TipoBluetooth.Teclado),
        ),
    )
    var cerca = listOf(DispositivoBluetooth(listOf("n1"), "Galaxy Buds2 Pro", "AA:BB:CC:00:00:11", tipo = TipoBluetooth.Audio), DispositivoBluetooth(listOf("n2"), "Pro Controller", "AA:BB:CC:00:00:12", tipo = TipoBluetooth.Control))
    /** Lo que pide el próximo que se empareje. */
    var pregunta: PreguntaPareja? = null
    var redes = listOf(
        RedWifi("Casa 5G", "01", 92, SeguridadWifi.Wpa2, "Casa 5G", true), RedWifi("Casa", "02", 78, SeguridadWifi.Wpa2, "Casa"),
        RedWifi("Vecinos", "03", 55, SeguridadWifi.Wpa3), RedWifi("Plaza gratis", "04", 31, SeguridadWifi.Abierta), RedWifi("Oficina", "05", 20, SeguridadWifi.Empresa),
    )
    var wifiSi = true
    var lejos = listOf("Hotel Centro")
    var sinUbicacion = false
    var clave = "secreta123"
    private val modos = LecturasWindows.modos(listOf("2560x1600@144", "2560x1600@60", "1920x1200@144", "1920x1200@60", "1280x800@144", "1280x800@60"))
    var monitores = listOf(
        MonitorPc("\\\\.\\DISPLAY1", "Pantalla de este equipo", true, modos[0], modos, true),
        MonitorPc("\\\\.\\DISPLAY2", "LG ULTRAGEAR", false, ModoMonitor(1920, 1080, 165), listOf(ModoMonitor(1920, 1080, 165), ModoMonitor(1920, 1080, 60))),
    )
    var proyeccion = Proyeccion.Extender
    var audio = EstadoSonido(
        45, false,
        listOf(AparatoSonido("s1", "Altavoces (Realtek Audio)", true), AparatoSonido("s2", "Audífonos (WH-1000XM5)", false)), listOf(AparatoSonido("e1", "Micrófono (Realtek Audio)", true)),
        listOf(SonidoApp("Spotify", 70, false, true), SonidoApp("Discord", 100, false), SonidoApp("", 50, false)),
    )
    var luz = listOf(BrilloPantalla("wmi:0", "Pantalla de este equipo", 60))
    var pc = SistemaPc(false, ModoEnergia.Equilibrado, 82, true, listOf(ConexionRed(true, false, "Ethernet", 1000, "192.168.1.20")))
    var fallas = mapOf<String, String>()
    /** Lo que se le ha pedido, en orden. */
    val pedidos = mutableListOf<String>()
    var lecturas = 0
        private set
    var cerrado = 0
        private set
    private var contesto: Pair<Boolean, String>? = null

    private suspend fun leer(que: String) { lecturas++; sinNada?.let { throw FallaConexion(it) }; fallas["leer:$que"]?.let { throw FallaConexion(it) } }
    private suspend fun hacer(que: String, dato: Any = "") { pedidos += if (dato == "") que else "$que:$dato"; if (tardanza > 0) delay(tardanza); fallas[que]?.let { throw FallaConexion(it) } }

    override suspend fun bluetooth(): EstadoBluetooth { leer("bluetooth"); return bt }
    override suspend fun encenderBluetooth(si: Boolean) { hacer("bt.encender", si); bt = bt.copy(encendido = si, emparejados = bt.emparejados.map { it.copy(conectado = it.conectado && si) }) }
    override suspend fun buscarBluetooth() = hacer("bt.buscar")
    override suspend fun vistosBluetooth() = BusquedaBluetooth(true, cerca)
    override suspend fun pararBluetooth() = hacer("bt.parar")
    override suspend fun emparejar(d: DispositivoBluetooth, preguntar: (PreguntaPareja?) -> Unit) {
        hacer("bt.emparejar", d.nombre)
        pregunta?.let { p ->
            contesto = null; preguntar(p)
            while (contesto == null) delay(5)
            preguntar(null)
            if (contesto?.first != true) throw FallaConexion(LecturasWindows.motivoPareja("RejectedByHandler"))
        }
        cerca = cerca - d; bt = bt.copy(emparejados = bt.emparejados + d.copy(conectado = true))
    }
    override suspend fun responderPareja(si: Boolean, pin: String) { hacer("bt.responder", si); contesto = si to pin }
    private fun cambiar(d: DispositivoBluetooth, conectado: Boolean) { bt = bt.copy(emparejados = bt.emparejados.map { if (it.clave == d.clave) it.copy(conectado = conectado) else it }) }
    override suspend fun conectar(d: DispositivoBluetooth) { hacer("bt.conectar", d.nombre); cambiar(d, true) }
    override suspend fun desconectar(d: DispositivoBluetooth) { hacer("bt.desconectar", d.nombre); cambiar(d, false) }
    override suspend fun olvidar(d: DispositivoBluetooth) { hacer("bt.olvidar", d.nombre); bt = bt.copy(emparejados = bt.emparejados.filter { it.clave != d.clave }) }

    override suspend fun wifi(): EstadoWifi {
        leer("wifi")
        val r = redes.sortedByDescending { it.conectada }
        return if (!wifiSi) EstadoWifi(false) else EstadoWifi(true, r.firstOrNull { it.conectada }, if (sinUbicacion) emptyList() else r, lejos, sinUbicacion, 866)
    }
    override suspend fun encenderWifi(si: Boolean) { hacer("wifi.encender", si); wifiSi = si }
    override suspend fun buscarRedes() = hacer("wifi.buscar")
    private fun unir(cual: (RedWifi) -> Boolean, guardar: Boolean) { redes = redes.map { it.copy(conectada = cual(it), perfil = if (cual(it) && guardar) it.ssid else it.perfil) } }
    override suspend fun conectarGuardada(perfil: String) { hacer("wifi.guardada", perfil); unir({ it.perfil == perfil }, false) }
    override suspend fun conectarNueva(red: RedWifi, contrasena: String) {
        hacer("wifi.nueva", red.ssid)
        if (red.seguridad.pideClave && contrasena != clave) throw FallaConexion("No se pudo conectar. Revisa la contraseña.")
        unir({ it.hex == red.hex }, true)
    }
    override suspend fun desconectarWifi() { hacer("wifi.desconectar"); unir({ false }, false) }
    override suspend fun olvidarRed(perfil: String) { hacer("wifi.olvidar", perfil); lejos = lejos - perfil; redes = redes.map { if (it.perfil == perfil) it.copy(perfil = null, conectada = false) else it } }
    override suspend fun abrirUbicacion() = hacer("wifi.ubicacion")

    override suspend fun pantallas(): EstadoPantallas { leer("pantallas"); return EstadoPantallas(proyeccion, monitores) }
    override suspend fun proyectar(p: Proyeccion) { hacer("proyectar", p); proyeccion = p }
    override suspend fun ponerModo(monitor: String, modo: ModoMonitor, guardar: Boolean) { hacer(if (guardar) "modo.guardar" else "modo", modo); monitores = monitores.map { if (it.id == monitor) it.copy(modo = modo) else it } }
    override suspend fun ponerPrincipal(monitor: String) { hacer("principal", monitor); monitores = monitores.map { it.copy(principal = it.id == monitor) } }

    override suspend fun sonido(): EstadoSonido { leer("sonido"); return audio }
    override suspend fun ponerVolumen(n: Int) { hacer("volumen", n); audio = audio.copy(volumen = n) }
    override suspend fun silenciar(si: Boolean) { hacer("silencio", si); audio = audio.copy(silencio = si) }
    override suspend fun ponerVolumenApp(nombre: String, n: Int, silencio: Boolean) { hacer("app", "$nombre=$n"); audio = audio.copy(apps = audio.apps.map { if (it.nombre == nombre) it.copy(volumen = n, silencio = silencio) else it }) }
    override suspend fun elegirAparato(id: String) {
        hacer("aparato", id)
        fun List<AparatoSonido>.con() = if (none { it.id == id }) this else map { it.copy(actual = it.id == id) }
        audio = audio.copy(salidas = audio.salidas.con(), entradas = audio.entradas.con())
    }

    override suspend fun brillo(): List<BrilloPantalla> { leer("brillo"); return luz }
    override suspend fun ponerBrillo(id: String, n: Int) { hacer("brillo", n); luz = luz.map { if (it.id == id) it.copy(nivel = n) else it } }

    override suspend fun sistema(): SistemaPc { leer("sistema"); return pc }
    override suspend fun modoAvion(si: Boolean) { hacer("avion", si); pc = pc.copy(avion = si); wifiSi = !si; bt = bt.copy(encendido = !si) }
    override suspend fun ponerEnergia(m: ModoEnergia) { hacer("energia", m); pc = pc.copy(energia = m) }

    override fun cerrar() { cerrado++ }
}
