package com.aio.conexiones

import androidx.compose.ui.graphics.vector.ImageVector
import com.aio.reproduccion.DisponibleLossless
import com.aio.shell.Pista
import com.aio.ui.AioIconos

/*
 * Qué renglones tiene cada sección de «Conexiones rápidas» y qué hacen sus botones. El dibujo está en PanelConexiones.kt.
 */

/** Un renglón del panel. Se enfoca si hace algo; los títulos y las explicaciones, no. */
class FilaConexion(
    val clave: String,
    val titulo: String,
    val detalle: String = "",
    val icono: ImageVector? = null,
    val clase: Clase = Clase.Accion,
    /** Interruptor encendido u opción elegida. */
    val activa: Boolean = false,
    /** De 0 a 100, en una barra. */
    val nivel: Int = 0,
    val apagada: Boolean = false,
    val derecha: String = "",
    val a: (() -> Unit)? = null,
    val textoA: String = "",
    /** Lo de X: su botón se ve a la derecha del renglón, para el dedo y el ratón. */
    val x: (() -> Unit)? = null,
    val textoX: String = "",
    /** Lo que se pide dos veces (con X, o con A si no hay X), con esta pregunta. */
    val confirmar: String? = null,
    /** La barra se puso en este nivel. */
    val poner: ((Int) -> Unit)? = null,
    /** En lugar de [icono], el monograma «LS»: encendido o apagado. */
    val ls: Boolean? = null,
) {
    enum class Clase { Titulo, Nota, Accion, Interruptor, Opcion, Barra, Campo }

    val enfocable get() = a != null || x != null || poner != null
}

/** Cuánto sube o baja una barra con cada ← →. */
internal const val PasoNivel = 5

private fun titulo(t: String) = FilaConexion("t:$t", t, clase = FilaConexion.Clase.Titulo)
private fun nota(t: String, icono: ImageVector? = null, detalle: String = "") = FilaConexion("nota:$t", t, detalle, icono, FilaConexion.Clase.Nota)
private fun interruptor(clave: String, t: String, icono: ImageVector, si: Boolean, detalle: String, confirmar: String? = null, cambiar: () -> Unit) =
    FilaConexion(clave, t, detalle, icono, FilaConexion.Clase.Interruptor, activa = si, a = cambiar, textoA = if (si) "Apagar" else "Encender", confirmar = confirmar)

/** Apagar el Bluetooth con un control Bluetooth en las manos deja sin control: se pregunta antes. */
private fun EstadoConexiones.perderiaElControl(): Boolean = bluetooth.valor?.let { b -> b.encendido && b.emparejados.any { it.conectado && it.tipo == TipoBluetooth.Control } } == true
private const val AvisoControl = "Tu control Bluetooth se va a desconectar. ¿Apagarlo?"

internal fun iconoDe(t: TipoBluetooth): ImageVector = when (t) {
    TipoBluetooth.Audio -> AioIconos.Audifonos
    TipoBluetooth.Control -> AioIconos.Juegos
    TipoBluetooth.Teclado -> AioIconos.Teclado
    TipoBluetooth.Computadora -> AioIconos.Monitor
    TipoBluetooth.Reloj -> AioIconos.Reloj
    TipoBluetooth.Telefono, TipoBluetooth.Otro -> AioIconos.Bluetooth
}

/** Una línea con lo que hay en cada sección: se ve en su pestaña. */
fun EstadoConexiones.resumen(s: SeccionConexiones): String {
    fun <T> de(l: Lectura<T>, como: (T) -> String) = when (l) { Lectura.Leyendo -> "Leyendo…"; is Lectura.No -> "No disponible"; is Lectura.Lista -> como(l.valor) }
    return when (s) {
        SeccionConexiones.Bluetooth -> de(bluetooth) { b -> val n = b.emparejados.count { it.conectado }; if (!b.encendido) "Apagado" else if (n == 0) "Sin conectar" else if (n == 1) "1 conectado" else "$n conectados" }
        SeccionConexiones.Wifi -> de(wifi) { w -> if (!w.encendido) "Apagado" else w.actual?.ssid ?: "Sin conectar" }
        SeccionConexiones.Pantallas -> de(pantallas) { p -> if (p.monitores.size > 1) "${p.monitores.size} monitores" else p.monitores.firstOrNull()?.modo?.let { "${it.hz} Hz" } ?: "Sin monitor" }
        SeccionConexiones.Sonido -> de(sonido) { a -> val v = a.volumen; if (v == null) "Sin salida" else if (a.silencio) "En silencio" else "${nivel("volumen", v)} %" }
        SeccionConexiones.Brillo -> de(brillo) { l -> l.firstOrNull()?.let { "${nivel("brillo:${it.id}", it.nivel)} %" } ?: "No disponible" }
        SeccionConexiones.Lossless -> de(lossless) { d -> if (ls.interruptor.activo) "Activado" else if (d == DisponibleLossless.NoInstalado) "No instalado" else "Desactivado" }
        SeccionConexiones.Sistema -> de(sistema) { p -> if (p.avion == true) "Modo avión" else p.bateria?.let { "Batería $it %" } ?: p.energia?.nombre ?: "Energía y red" }
    }
}

/** Los renglones de lo que se está viendo. */
fun EstadoConexiones.filas(): List<FilaConexion> = pagina?.let(::filasDe) ?: when (seccion) {
    SeccionConexiones.Bluetooth -> conLectura(bluetooth, AioIconos.Bluetooth, ::filasBluetooth)
    SeccionConexiones.Wifi -> conLectura(wifi, AioIconos.Wifi, ::filasWifi)
    SeccionConexiones.Pantallas -> conLectura(pantallas, AioIconos.Monitor, ::filasPantallas)
    SeccionConexiones.Sonido -> conLectura(sonido, AioIconos.Volumen, ::filasSonido)
    SeccionConexiones.Brillo -> conLectura(brillo, AioIconos.Brillo, ::filasBrillo)
    SeccionConexiones.Lossless -> conLectura(lossless, AioIconos.Capas, ::filasLossless)
    SeccionConexiones.Sistema -> conLectura(sistema, AioIconos.Rayo, ::filasSistema)
}

private fun <T> conLectura(l: Lectura<T>, icono: ImageVector, filas: (T) -> List<FilaConexion>): List<FilaConexion> = when (l) {
    Lectura.Leyendo -> listOf(nota("Leyendo…", icono))
    is Lectura.No -> listOf(nota("No disponible en este equipo", icono, l.motivo))
    is Lectura.Lista -> filas(l.valor)
}

// ───────────── Bluetooth

private fun EstadoConexiones.filasBluetooth(b: EstadoBluetooth): List<FilaConexion> = buildList {
    add(interruptor("bt", "Bluetooth", AioIconos.Bluetooth, b.encendido, if (b.encendido) "Encendido" else "Apagado", AvisoControl) {
        val si = !b.encendido
        val cambiar = { hacer("bt", if (si) "Encendiendo…" else "Apagando…") { proveedor.encenderBluetooth(si) }; Unit }
        if (!si && perderiaElControl()) conConfirmacion("bt", cambiar) else cambiar()
    })
    if (!b.encendido) { add(nota("Enciéndelo para ver y conectar tus dispositivos.")); return@buildList }
    add(titulo("Tus dispositivos"))
    if (b.emparejados.isEmpty()) add(nota("Todavía no hay ninguno emparejado."))
    b.emparejados.forEach { d ->
        val k = "bt:${d.clave}"
        add(FilaConexion(
            k, d.nombre, if (d.conectado) "Conectado" else "Sin conectar", iconoDe(d.tipo), activa = d.conectado, derecha = d.bateria?.takeIf { d.conectado }?.let { "Batería $it %" }.orEmpty(),
            a = { if (d.conectado) hacer(k, "Desconectando…", "Desconectado") { proveedor.desconectar(d) } else hacer(k, "Conectando…", "Conectado") { proveedor.conectar(d) } },
            textoA = if (d.conectado) "Desconectar" else "Conectar",
            x = { conConfirmacion(k) { hacer(k, "Olvidando…") { proveedor.olvidar(d) } } }, textoX = "Olvidar", confirmar = "¿Olvidar este dispositivo?",
        ))
    }
    add(titulo("Dispositivos nuevos"))
    add(FilaConexion(
        "buscar", if (buscando) "Buscando…" else "Buscar dispositivos nuevos", if (buscando) "Pon el dispositivo en modo de emparejamiento" else "Audífonos, controles, teclados y más",
        AioIconos.Buscar, activa = buscando, a = { alternarBusqueda() }, textoA = if (buscando) "Dejar de buscar" else "Buscar",
    ))
    vistos.forEach { d -> add(FilaConexion("nuevo:${d.clave}", d.nombre, "Nuevo", iconoDe(d.tipo), a = { emparejar(d) }, textoA = "Emparejar")) }
}

// ───────────── Wi-Fi

private fun senal(n: Int) = when { n >= 75 -> "Señal excelente"; n >= 50 -> "Buena señal"; n >= 25 -> "Señal regular"; else -> "Señal débil" }

private fun EstadoConexiones.filasWifi(w: EstadoWifi): List<FilaConexion> = buildList {
    add(interruptor("wifi", "Wi-Fi", AioIconos.Wifi, w.encendido, w.actual?.let { "Conectado a ${it.ssid}" } ?: if (w.encendido) "Sin conectar" else "Apagado") {
        val si = !w.encendido
        hacer("wifi", if (si) "Encendiendo…" else "Apagando…") { proveedor.encenderWifi(si) }
    })
    if (!w.encendido) { add(nota("Enciéndelo para ver las redes.")); return@buildList }
    fun red(r: RedWifi) = "red:${r.hex}".let { k ->
        val perfil = r.perfil
        FilaConexion(
            k, r.ssid, listOfNotNull(if (r.conectada) "Conectada" else if (perfil != null) "Guardada" else null, senal(r.senal), if (r.conectada && w.mbps > 0) "${w.mbps} Mb/s" else r.seguridad.nombre.takeIf { r.seguridad != SeguridadWifi.Otra || !r.conectada }).joinToString(" · "),
            if (r.seguridad.pideClave && perfil == null) AioIconos.Candado else AioIconos.Wifi, activa = r.conectada, derecha = "${r.senal} %",
            a = { conectarRed(r) }, textoA = if (r.conectada) "Desconectar" else "Conectar",
            x = perfil?.let { p -> { conConfirmacion(k) { hacer(k, "Olvidando…") { proveedor.olvidarRed(p) } } } }, textoX = "Olvidar", confirmar = "¿Olvidar esta red y su contraseña?",
        )
    }
    if (w.sinUbicacion) {
        w.actual?.let { add(red(it)) }
        add(nota("Windows no deja ver las redes de alrededor", AioIconos.Ubicacion, "Pide que la ubicación esté encendida, también para las aplicaciones de escritorio."))
        add(FilaConexion("ubicacion", "Abrir el permiso de Windows", "Privacidad › Ubicación", AioIconos.Engrane, a = { hacer("ubicacion", "Abriendo…") { proveedor.abrirUbicacion() } }, textoA = "Abrir"))
    } else {
        add(titulo("Redes"))
        if (w.redes.isEmpty()) add(nota("Buscando redes…"))
        w.redes.forEach { add(red(it)) }
    }
    if (w.lejos.isNotEmpty()) add(titulo(if (w.sinUbicacion) "Redes guardadas" else "Guardadas, fuera de alcance"))
    w.lejos.forEach { p ->
        val k = "lejos:$p"
        add(FilaConexion(
            k, p, "Guardada", AioIconos.Wifi, apagada = !w.sinUbicacion,
            a = if (w.sinUbicacion) ({ hacer(k, "Conectando…", "Conectada") { proveedor.conectarGuardada(p) } }) else null, textoA = "Conectar",
            x = { conConfirmacion(k) { hacer(k, "Olvidando…") { proveedor.olvidarRed(p) } } }, textoX = "Olvidar", confirmar = "¿Olvidar esta red y su contraseña?",
        ))
    }
}

// ───────────── Pantallas

private fun EstadoConexiones.filasPantallas(p: EstadoPantallas): List<FilaConexion> = buildList {
    add(titulo("Usar"))
    Proyeccion.entries.forEach { m ->
        val k = "proy:${m.name}"
        add(FilaConexion(k, m.nombre, m.detalle, AioIconos.Monitor, FilaConexion.Clase.Opcion, activa = p.proyeccion == m, textoA = "Usar", a = {
            val antes = p.proyeccion
            if (antes != m) probarPantalla(k, m.nombre, { proveedor.proyectar(m) }, { proveedor.proyectar(antes ?: Proyeccion.SoloPc) })
        }))
    }
    add(titulo(if (p.monitores.size > 1) "Monitores" else "Monitor"))
    p.monitores.forEach { m ->
        val k = "mon:${m.id}"
        add(FilaConexion(
            k, m.nombre, (if (m.principal && p.monitores.size > 1) "Principal · " else "") + m.modo, AioIconos.Monitor, activa = m.principal && p.monitores.size > 1,
            a = { abrir(PaginaConexiones.Modos(m.id)); enfocar("modo:${m.modo}") }, textoA = "Resolución y frecuencia",
            x = if (m.principal) null else ({
                val antes = p.monitores.firstOrNull { it.principal }?.id
                probarPantalla(k, "${m.nombre} como principal", { proveedor.ponerPrincipal(m.id) }, { if (antes != null) proveedor.ponerPrincipal(antes) })
            }),
            textoX = "Usar como principal",
        ))
    }
}

private fun EstadoConexiones.filasDe(p: PaginaConexiones): List<FilaConexion> = when (p) {
    is PaginaConexiones.Clave -> listOf(
        titulo("Contraseña de «${p.red.ssid}»"),
        FilaConexion("clave", "Contraseña", icono = AioIconos.Candado, clase = FilaConexion.Clase.Campo, a = {}, textoA = "Escribir"),
        interruptor("verClave", "Mostrar la contraseña", AioIconos.Ojo, verClave, "") { verClave = !verClave },
        FilaConexion("mandar", "Conectar", icono = AioIconos.Wifi, a = { mandarClave() }, textoA = "Conectar"),
        nota("La contraseña la guarda Windows. AIO no la anota."),
    )
    is PaginaConexiones.Modos -> {
        val m = pantallas.valor?.monitores?.firstOrNull { it.id == p.monitor }
        if (m == null) listOf(nota("Ese monitor ya no está conectado.", AioIconos.Monitor))
        else listOf(titulo(m.nombre)) + m.modos.map { x ->
            FilaConexion("modo:$x", x.resolucion, "", AioIconos.Monitor, FilaConexion.Clase.Opcion, activa = x == m.modo, derecha = "${x.hz} Hz", textoA = "Usar", a = {
                val antes = m.modo
                if (x != antes) probarPantalla("modo:$x", "$x", { proveedor.ponerModo(m.id, x, false) }, { proveedor.ponerModo(m.id, antes, false) }, { proveedor.ponerModo(m.id, x, true) })
            })
        }
    }
}

// ───────────── Sonido y brillo

private fun EstadoConexiones.filasSonido(s: EstadoSonido): List<FilaConexion> = buildList {
    val v = s.volumen
    if (v == null) add(nota("No hay ninguna salida de sonido", AioIconos.VolumenBajo, "Conecta unos audífonos o una bocina."))
    else add(FilaConexion(
        "volumen", "Volumen", if (s.silencio) "En silencio" else "", if (s.silencio) AioIconos.VolumenBajo else AioIconos.Volumen, FilaConexion.Clase.Barra, nivel = nivel("volumen", v), apagada = s.silencio,
        a = { hacer("volumen", if (s.silencio) "Regresando el sonido…" else "Silenciando…") { proveedor.silenciar(!s.silencio) } }, textoA = if (s.silencio) "Quitar silencio" else "Silenciar",
        poner = { n -> ponerNivel("volumen", n) { proveedor.ponerVolumen(it); if (s.silencio && it > v) proveedor.silenciar(false) } },
    ))
    fun aparatos(t: String, l: List<AparatoSonido>, icono: ImageVector) {
        if (l.isEmpty()) return
        add(titulo(t))
        l.forEach { x -> add(FilaConexion("son:${x.id}", x.nombre, "", icono, FilaConexion.Clase.Opcion, activa = x.actual, textoA = "Usar", a = { if (!x.actual) hacer("son:${x.id}", "Cambiando…") { proveedor.elegirAparato(x.id) } })) }
    }
    aparatos("Salida", s.salidas, AioIconos.Audifonos)
    aparatos("Entrada", s.entradas, AioIconos.Microfono)
    if (s.apps.isNotEmpty()) add(titulo("Volumen por aplicación"))
    s.apps.forEach { x ->
        val k = "app:${x.nombre}"
        add(FilaConexion(
            k, x.nombre.ifEmpty { "Sonidos de Windows" }, if (x.silencio) "En silencio" else "", if (x.silencio) AioIconos.VolumenBajo else AioIconos.Volumen, FilaConexion.Clase.Barra, nivel = nivel(k, x.volumen), apagada = x.silencio,
            a = { hacer(k, "Cambiando…") { proveedor.ponerVolumenApp(x.nombre, nivel(k, x.volumen), !x.silencio) } }, textoA = if (x.silencio) "Quitar silencio" else "Silenciar",
            poner = { n -> ponerNivel(k, n) { proveedor.ponerVolumenApp(x.nombre, it, x.silencio && it <= x.volumen) } },
        ))
    }
}

private fun EstadoConexiones.filasBrillo(l: List<BrilloPantalla>): List<FilaConexion> = l.map { b ->
    val k = "brillo:${b.id}"
    FilaConexion(k, b.nombre, "", AioIconos.Brillo, FilaConexion.Clase.Barra, nivel = nivel(k, b.nivel), poner = { n -> ponerNivel(k, n) { proveedor.ponerBrillo(b.id, it) } })
}

// ───────────── Lossless Scaling

private fun EstadoConexiones.filasLossless(d: DisponibleLossless): List<FilaConexion> = buildList {
    val si = ls.interruptor.activo
    val esta = d != DisponibleLossless.NoInstalado
    add(FilaConexion(
        "ls", "Lossless Scaling", if (!esta) "No está instalado, o AIO no lo encuentra" else if (si) "Activado" else if (d == DisponibleLossless.Cerrado) "Desactivado · al activarlo, AIO lo abre" else "Desactivado",
        clase = FilaConexion.Clase.Interruptor, activa = si, apagada = !esta, ls = si, a = if (esta) ({ alternarLossless() }) else null, textoA = if (si) "Desactivar" else "Activar",
    ))
    add(FilaConexion("lsAbrir", if (esta) "Abrir Lossless Scaling" else "Buscar otra vez y abrir", if (d == DisponibleLossless.Abierto) "Ya está abierto: trae su ventana al frente" else if (esta) "Para cambiar sus perfiles y ajustes" else "", AioIconos.Expandir, a = { abrirLossless() }, textoA = "Abrir"))
    if (!esta) add(nota("Dónde se buscó", AioIconos.Buscar, listOf(losslessBuscado, "Si lo tienes en otro lugar, pon su ruta en Configuración › Juegos › Mientras juegas.").filter { it.isNotEmpty() }.joinToString("\n")))
    else add(nota("Se aplica a la ventana de AIO, con el mismo atajo que usa el reproductor de Cine. Si lo cambias con tu teclado, AIO no se entera: presiona otra vez para emparejarlo."))
}

// ───────────── Sistema

private fun EstadoConexiones.filasSistema(p: SistemaPc): List<FilaConexion> = buildList {
    if (p.avion != null) add(interruptor("avion", "Modo avión", AioIconos.Transmitir, p.avion, "Apaga el Wi-Fi y el Bluetooth", AvisoControl) {
        val cambiar = { hacer("avion", if (p.avion) "Encendiendo las conexiones…" else "Apagando las conexiones…") { proveedor.modoAvion(!p.avion); actualizar(SeccionConexiones.Wifi); actualizar(SeccionConexiones.Bluetooth) }; Unit }
        if (!p.avion && perderiaElControl()) conConfirmacion("avion", cambiar) else cambiar()
    })
    if (p.energia != null) {
        add(titulo("Modo de energía"))
        ModoEnergia.entries.forEach { m -> add(FilaConexion("energia:${m.name}", m.nombre, m.detalle, AioIconos.Rayo, FilaConexion.Clase.Opcion, activa = p.energia == m, textoA = "Usar", a = { if (p.energia != m) hacer("energia:${m.name}", "Cambiando…") { proveedor.ponerEnergia(m) } })) }
    }
    if (p.bateria != null) { add(titulo("Batería")); add(nota("${p.bateria} %", AioIconos.BateriaPc, if (p.cargando) "Conectada a la corriente" else "Usando la batería")) }
    add(titulo("Red"))
    if (p.redes.isEmpty()) add(nota("Sin conexión de red", AioIconos.Enlace))
    p.redes.forEach { r -> add(nota(if (r.cable) "Ethernet" else if (r.wifi) "Wi-Fi" else r.nombre, if (r.wifi) AioIconos.Wifi else AioIconos.Enlace, listOfNotNull("Conectado", "${r.mbps} Mb/s".takeIf { r.mbps > 0 }, r.ip.takeIf { it.isNotEmpty() }).joinToString(" · "))) }
}

/** Las indicaciones de abajo para el renglón enfocado. */
fun EstadoConexiones.pistas(): List<Pista> {
    if (cambio != null) return listOf(Pista("A", "Conservar"), Pista("B", "Deshacer"))
    pregunta?.let { p -> return when (p.que) {
        PreguntaPareja.Que.Escribir -> listOf(Pista("B", "Cancelar"))
        PreguntaPareja.Que.Confirmar -> listOf(Pista("A", "Sí, es el mismo"), Pista("B", "Cancelar"))
        PreguntaPareja.Que.Pedir -> listOf(Pista("A", "Escribir el PIN"), Pista("X", "Emparejar"), Pista("B", "Cancelar"))
    } }
    val f = enfocada(filas())
    return listOfNotNull(
        f?.takeIf { it.poner != null }?.let { Pista("← →", "Bajar o subir") },
        f?.takeIf { it.a != null }?.let { Pista("A", if (confirmando == it.clave && it.x == null) "Sí, apagar" else it.textoA, destacada = true) },
        f?.takeIf { it.x != null }?.let { Pista("X", if (confirmando == it.clave) "Sí, olvidar" else it.textoX) },
        Pista("LB · RB", "Sección").takeIf { pagina == null },
        Pista("B", if (confirmando != null) "Cancelar" else "Regresar"),
    )
}
