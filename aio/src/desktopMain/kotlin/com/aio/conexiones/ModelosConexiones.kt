package com.aio.conexiones

/*
 * Lo que se sabe del equipo en «Conexiones rápidas»: Bluetooth, Wi-Fi, monitores, sonido, brillo y sistema. Son datos sueltos: de
 * dónde salen lo decide el [ProveedorConexiones].
 */

/** Algo que no se pudo leer o hacer, con el motivo como se le dice al usuario. */
class FallaConexion(val motivo: String, val codigo: String = "") : Exception(motivo)

/** Lo leído de una sección. */
sealed interface Lectura<out T> {
    data object Leyendo : Lectura<Nothing>
    data class Lista<T>(val valor: T) : Lectura<T>
    /** Este equipo no lo tiene, o Windows no lo deja ver. */
    data class No(val motivo: String) : Lectura<Nothing>
}

val <T> Lectura<T>.valor: T? get() = (this as? Lectura.Lista<T>)?.valor

// ───────────── Bluetooth

enum class TipoBluetooth { Audio, Control, Teclado, Telefono, Computadora, Reloj, Otro }

/** Un dispositivo. [ids]: los que le da Windows (uno que habla los dos Bluetooth, el clásico y el de bajo consumo, tiene dos). */
data class DispositivoBluetooth(
    val ids: List<String>, val nombre: String, val direccion: String, val contenedor: String = "", val tipo: TipoBluetooth = TipoBluetooth.Otro,
    val conectado: Boolean = false, val bateria: Int? = null,
) {
    val clave: String get() = direccion.ifEmpty { ids.firstOrNull().orEmpty() }
}

data class EstadoBluetooth(val encendido: Boolean, val emparejados: List<DispositivoBluetooth> = emptyList())

/** Lo que se ha encontrado buscando. */
data class BusquedaBluetooth(val sigue: Boolean, val vistos: List<DispositivoBluetooth> = emptyList())

/** Lo que pide un dispositivo para emparejarse. */
data class PreguntaPareja(val que: Que, val pin: String = "") {
    enum class Que { /** Escribe [pin] en el dispositivo. */ Escribir, /** ¿El dispositivo enseña el mismo [pin]? */ Confirmar, /** Pide un PIN. */ Pedir }
}

// ───────────── Wi-Fi

enum class SeguridadWifi(val nombre: String, val clave: String, val pideClave: Boolean, /** AIO sabe conectarse a una nueva. */ val nueva: Boolean = true) {
    Abierta("Abierta", "abierta", false),
    Mejorada("Abierta con cifrado", "owe", false),
    Wpa("WPA", "wpa", true),
    WpaTkip("WPA", "wpa-tkip", true),
    Wpa2("WPA2", "wpa2", true),
    Wpa2Tkip("WPA2", "wpa2-tkip", true),
    Wpa3("WPA3", "wpa3", true),
    Empresa("De empresa o escuela", "", false, nueva = false),
    Otra("Seguridad antigua", "", false, nueva = false),
}

/** Una red. [hex]: su nombre tal cual lo manda (puede no ser texto). [perfil]: con qué nombre la guardó Windows (null: no la conoce). */
data class RedWifi(val ssid: String, val hex: String, val senal: Int, val seguridad: SeguridadWifi, val perfil: String? = null, val conectada: Boolean = false)

data class EstadoWifi(
    val encendido: Boolean,
    val actual: RedWifi? = null,
    val redes: List<RedWifi> = emptyList(),
    /** Las guardadas que ahora no se ven (su perfil). */
    val lejos: List<String> = emptyList(),
    /** Windows no deja ver las redes sin su permiso de ubicación. */
    val sinUbicacion: Boolean = false,
    val mbps: Int = 0,
)

// ───────────── Monitores

/** Lo mismo que Windows + P; [numero] es el de Windows. */
enum class Proyeccion(val numero: Int, val nombre: String, val detalle: String) {
    SoloPc(1, "Solo esta pantalla", "Apaga las demás"),
    Duplicar(2, "Duplicar", "Lo mismo en todas"),
    Extender(4, "Extender", "Cada una con lo suyo"),
    SoloSegunda(8, "Solo la segunda pantalla", "Apaga la de este equipo"),
}

data class ModoMonitor(val ancho: Int, val alto: Int, val hz: Int) {
    val resolucion get() = "$ancho × $alto"
    override fun toString() = "$resolucion a $hz Hz"
}

data class MonitorPc(val id: String, val nombre: String, val principal: Boolean, val modo: ModoMonitor, val modos: List<ModoMonitor>, val integrada: Boolean = false)

data class EstadoPantallas(val proyeccion: Proyeccion?, val monitores: List<MonitorPc>)

// ───────────── Sonido, brillo y sistema

data class AparatoSonido(val id: String, val nombre: String, val actual: Boolean)
/** El volumen de una aplicación; [nombre] vacío: los sonidos de Windows. */
data class SonidoApp(val nombre: String, val volumen: Int, val silencio: Boolean, val sonando: Boolean = false)
data class EstadoSonido(val volumen: Int?, val silencio: Boolean, val salidas: List<AparatoSonido>, val entradas: List<AparatoSonido>, val apps: List<SonidoApp> = emptyList())

data class BrilloPantalla(val id: String, val nombre: String, val nivel: Int)

enum class ModoEnergia(val nombre: String, val detalle: String) {
    Ahorro("Mejor eficiencia", "La batería dura más"),
    Equilibrado("Equilibrado", "Lo recomendado"),
    Rendimiento("Mejor rendimiento", "Para jugar; gasta más batería"),
}

data class ConexionRed(val cable: Boolean, val wifi: Boolean, val nombre: String, val mbps: Int, val ip: String)

data class SistemaPc(
    /** null: el equipo no tiene radios que apagar. */
    val avion: Boolean?,
    /** null: no tiene modos de energía. */
    val energia: ModoEnergia?,
    /** null: no tiene batería. */
    val bateria: Int?,
    val cargando: Boolean = false,
    val redes: List<ConexionRed> = emptyList(),
)
