package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.juegos.motor.KeyValueStore
import com.aio.juegos.motor.MemoryStore
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** «Horas jugadas»: de dónde salen las horas de cada juego. */
enum class HorasJugadas(val titulo: String) {
    /** Las de la tienda o las de AIO, la que sea mayor (así nada se cuenta dos veces). */
    Combinar("Combinar"),
    SoloTiendas("Solo de las tiendas"),
    SoloAio("Solo de AIO"),
}

/** «Transiciones entre páginas». */
enum class Transiciones(val titulo: String) { Completas("Completas"), Sencillas("Sencillas"), Ninguna("Ninguna") }

/** «Modo Big Picture»: cuándo AIO se maneja con control (pistas de botones). */
enum class ModoBigPicture(val titulo: String) {
    Automatico("Al conectar un control"),
    Siempre("Siempre"),
    Nunca("Nunca"),
}

/** Si AIO está en Big Picture con [hayControl]. */
fun ModoBigPicture.activo(hayControl: Boolean): Boolean = when (this) {
    ModoBigPicture.Automatico -> hayControl
    ModoBigPicture.Siempre -> true
    ModoBigPicture.Nunca -> false
}

/** «Fundido al cambiar de juego» (segundos). */
val FundidosMusica = listOf(0, 1, 2, 3, 5)

/** Volúmenes que se eligen con A (de 10 en 10, y vuelve a 0). */
fun siguienteVolumen(v: Int): Int = if (v >= 100) 0 else ((v / 10) + 1) * 10

/**
 * Configuración › Juegos (Biblioteca y portadas; Sonidos, música y animaciones), guardada en el Ajustes.json de la
 * carpeta de Juegos. Cada cambio se ve al momento y se guarda.
 */
class PreferenciasJuegos internal constructor(private val almacen: KeyValueStore) {
    constructor() : this(MemoryStore())

    private class Guardado<T>(private val almacen: KeyValueStore, private val clave: String, inicial: T, private val texto: (T) -> String) :
        ReadWriteProperty<Any?, T> {
        private var valor by mutableStateOf(inicial)
        override fun getValue(thisRef: Any?, property: KProperty<*>): T = valor
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            if (value == valor) return
            valor = value
            almacen.putString(clave, texto(value))
        }
    }

    private fun si(clave: String, defecto: Boolean) =
        Guardado(almacen, clave, almacen.getString(clave)?.toBooleanStrictOrNull() ?: defecto) { it.toString() }

    private fun numero(clave: String, defecto: Int, rango: IntRange) =
        Guardado(almacen, clave, (almacen.getString(clave)?.toIntOrNull() ?: defecto).coerceIn(rango)) { it.toString() }

    private fun conjunto(clave: String) =
        Guardado(almacen, clave, almacen.getString(clave).orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()) {
            it.sorted().joinToString(",")
        }

    private fun texto(clave: String, defecto: String, valido: (String) -> Boolean) =
        Guardado(almacen, clave, almacen.getString(clave)?.takeIf(valido) ?: defecto) { it }

    private inline fun <reified E : Enum<E>> opcion(clave: String, defecto: E) =
        Guardado(almacen, clave, enumValues<E>().firstOrNull { it.name == almacen.getString(clave) } ?: defecto) { it.name }

    // ── Biblioteca y portadas
    var tamano by opcion("aio_portadas_tamano", TamanoPortadas.Mediana)
    var portadasAnimadas by si("aio_portadas_animadas", true)
    var animadasEnFicha by si("aio_animadas_ficha", true)
    var todosLosFormatos by si("aio_todos_formatos", true)
    var amigosEnPortada by si("aio_amigos_portada", true)
    var iconoTienda by si("aio_icono_tienda", true)
    var buscarPortadas by si("aio_buscar_portadas", true)
    var filtroAlAbrir by opcion("aio_filtro_abrir", Mostrar.Instalados)
    var ordenAlAbrir by opcion("aio_orden_abrir", OrdenBiblioteca.Recientes)
    var horas by opcion("aio_horas", HorasJugadas.Combinar)
    var mostrarOcultos by si("aio_mostrar_ocultos", false)

    // ── Sonidos, música y animaciones
    var musicaFondo by si("aio_musica_fondo", true)
    var musicaVolumen by numero("aio_musica_volumen", 30, 0..100)
    var fundido by numero("aio_musica_fundido", 2, 0..10)
    var pausaMusica by si("aio_pausa_musica", true)
    var pausaCine by si("aio_pausa_cine", true)
    var pausaJuego by si("aio_pausa_juego", true)
    var sonidosVolumen by numero("aio_sonidos_volumen", 45, 0..100)
    var portadaAlAbrir by si("aio_portada_abrir", true)
    var favoritoChispas by si("aio_favorito_chispas", true)
    var transiciones by opcion("aio_transiciones", Transiciones.Completas)
    var reducirSinCargador by si("aio_reducir_sin_cargador", true)
    /** «Animación al iniciar un juego» (1 a 9; 1 es «CD a consola»). */
    var animacionInicio by numero("aio_animacion_inicio", 1, 1..9)

    // ── Tiendas y cuentas
    /** Tiendas apagadas (nombres de GameSource): no se buscan y sus juegos no se ven. */
    var tiendasApagadas by conjunto("aio_tiendas_apagadas")
    var buscarAlIniciar by si("aio_buscar_al_iniciar", true)
    /** «Agregar mis apps como juegos»: programas instalados que parecen juegos (fuera de las tiendas). */
    var appsComoJuegos by si("aio_apps_como_juegos", false)

    // ── Menú rápido y Big Picture
    var modoBigPicture by opcion("aio_modo_big_picture", ModoBigPicture.Automatico)
    /** Vista + Menú (y Alt + Q en todo Windows) abren el menú rápido aunque un juego esté al frente. */
    var menuSobreJuegos by si("aio_menu_sobre_juegos", true)
    /** Los accesos del menú rápido en su orden («Volumen,Brillo,…»; vacío: los de fábrica). */
    var menuRapido by texto("aio_menu_rapido", "") { true }

    // ── Rendimiento en juego
    var minimizarAlJugar by si("aio_minimizar_al_jugar", true)
    var volverAlSalir by si("aio_volver_al_salir", true)
    /** El atajo que AIO manda a Lossless Scaling (el mismo clave «ls_hotkey» de los ajustes del motor). */
    var atajoLossless by texto("ls_hotkey", "ctrl+alt+s") { com.aio.juegos.motor.HotkeySender.parse(it) != null }
    // Configuración › Cine › 60 FPS
    var losslessCineEnMenu by si("aio_cine_ls_menu", true)
    var losslessCineAlEmpezar by si("aio_cine_ls_auto", false)
    var losslessCineTriple by si("aio_cine_ls_x3", false)

    // ── Estadísticas y calificaciones
    var contarHoras by si("aio_contar_horas", true)
    var calificacionesComunidad by si("aio_calificaciones", true)
    var cuantoDura by si("aio_cuanto_dura", true)
}

/** Si un juego se ve en la Biblioteca y el Inicio por su tienda (las apps agregadas a mano siempre se ven). */
internal fun PreferenciasJuegos.tiendaVisible(g: com.aio.juegos.motor.Game): Boolean = when (g.source) {
    com.aio.juegos.motor.GameSource.MANUAL -> true
    com.aio.juegos.motor.GameSource.INSTALLED -> appsComoJuegos
    else -> g.source.name !in tiendasApagadas
}
