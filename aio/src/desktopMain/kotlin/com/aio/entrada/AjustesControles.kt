package com.aio.entrada

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Properties

/** Qué íconos llevan los botones de las pistas y de Configuración: los del control activo o los que elijas. */
enum class EstiloBotones(val titulo: String, val familia: FamiliaControl?) {
    Automatico("Automático", null),
    Xbox("Xbox", FamiliaControl.Xbox),
    PlayStation("PlayStation", FamiliaControl.PlayStation),
    Nintendo("Nintendo", FamiliaControl.Nintendo),
}

/** Cuánto vibra el control al moverte por AIO (Xbox y DualSense; los Joy-Con no vibran con AIO). */
enum class NivelVibracion(val titulo: String, val fuerte: Int, val debil: Int, val milisegundos: Int) {
    Apagada("Apagada", 0, 0, 0),
    Suave("Suave", 0, 70, 22),
    Media("Media", 0, 150, 32),
    Fuerte("Fuerte", 90, 210, 45),
}

/** Cuánto hay que inclinar la palanca izquierda para que cuente como una dirección de la cruceta. */
enum class ZonaMuertaNav(val titulo: String, val entra: Float) {
    Pequena("Pequeña", 0.30f),
    Media("Media", MezcladorControles.ZonaMuertaDeFabrica),
    Grande("Grande", 0.65f),
}

/**
 * Cómo se abre el menú rápido con el control (Configuración › Juegos › Menú rápido › «Combinación para abrirlo»). Alt + Q
 * del teclado siempre funciona. Se escucha en todo Windows (también encima de un juego), así que conviene una que el
 * juego no use. Ninguna choca con el mapa de botones de AIO: Guía y Menú solos son del menú lateral, B mantenido sale
 * del reproductor, L3 y R3 mantenidos abren la música y la imagen en imagen.
 *
 * [texto]: cómo se nombra en las pistas con los botones de Xbox (cada marca lo cambia por los suyos).
 */
enum class CombinacionMenuRapido(val titulo: String, val texto: String, val explicacion: String) {
    VistaMenu(
        "Vista + Menú", "Vista + Menú",
        "Los dos botones pequeños del centro, juntos. Es la de fábrica; Vista o Menú solos no la activan.",
    ),
    MantenerVista(
        "Mantener Vista", "Mantener Vista",
        "Vista presionado casi un segundo (un círculo se llena). Soltarlo antes cuenta como un toque normal de Vista.",
    ),
    L3R3(
        "L3 + R3 juntos", "L3 + R3",
        "Presionar las dos palancas a la vez. Mantener solo una abre la música (L3) o la imagen en imagen (R3).",
    ),
    LbRbAbajo(
        "LB + RB + Abajo", "LB + RB + Abajo",
        "Con LB y RB presionados, pulsar Abajo en la cruceta. Ninguno de los tres hace otra cosa en AIO.",
    ),
}

enum class PosicionTeclado(val titulo: String) { Automatica("Automática"), Abajo("Abajo"), Arriba("Arriba") }

/** Velocidad del puntero con la palanca derecha, en píxeles por segundo con la palanca a fondo. */
enum class VelocidadPuntero(val titulo: String, val pxPorSegundo: Float) {
    Lenta("Lenta", 450f),
    Media("Media", 850f),
    Rapida("Rápida", 1300f),
    MuyRapida("Muy rápida", 1900f),
}

/** Cuánto hay que inclinar la palanca derecha para que el puntero se mueva. */
enum class ZonaMuertaPuntero(val titulo: String, val fraccion: Float) {
    Pequena("Pequeña (10 %)", 0.10f),
    Media("Media (18 %)", 0.18f),
    Grande("Grande (28 %)", 0.28f),
    MuyGrande("Muy grande (38 %)", 0.38f),
}

/** Cada cuánto baja o sube una muesca el desplazamiento con LT y RT. */
enum class VelocidadDesplazamiento(val titulo: String, val cadaMs: Int) {
    Lento("Lento", 130),
    Medio("Medio", 75),
    Rapido("Rápido", 40),
}

/**
 * Configuración › General › Controles, Teclado en pantalla y Puntero con el stick (se guardan en aio.properties).
 * Todo lo que está aquí lo usa de verdad el lector de controles, el teclado o el puntero.
 */
class AjustesControles {
    /** El control que eligió el usuario como activo (null: el último que se usó). */
    var controlElegido by mutableStateOf<String?>(null)
    var estiloBotones by mutableStateOf(EstiloBotones.Automatico)
    var vibracion by mutableStateOf(NivelVibracion.Suave)
    var zonaMuertaNav by mutableStateOf(ZonaMuertaNav.Media)
    /** Botón físico (en lenguaje de Xbox) → botón que AIO entiende, solo para A, B, X e Y. Vacío: los de siempre. */
    var remapeo by mutableStateOf<Map<Boton, Boton>>(emptyMap())
    /** La combinación del control que abre el menú rápido. */
    var menuRapido by mutableStateOf(CombinacionMenuRapido.VistaMenu)

    // teclado en pantalla
    var tecladoAbrirSolo by mutableStateOf(true)
    var tecladoPosicion by mutableStateOf(PosicionTeclado.Automatica)

    // puntero con la palanca
    var punteroActivo by mutableStateOf(true)
    var punteroVelocidad by mutableStateOf(VelocidadPuntero.Media)
    var punteroZona by mutableStateOf(ZonaMuertaPuntero.Media)
    var punteroDesplazamiento by mutableStateOf(VelocidadDesplazamiento.Medio)

    fun leer(p: Properties) {
        controlElegido = p.getProperty("controles.elegido")?.takeIf { it.isNotBlank() }
        estiloBotones = EstiloBotones.entries.find { it.name == p.getProperty("controles.estilo") } ?: EstiloBotones.Automatico
        vibracion = NivelVibracion.entries.find { it.name == p.getProperty("controles.vibracion") } ?: NivelVibracion.Suave
        zonaMuertaNav = ZonaMuertaNav.entries.find { it.name == p.getProperty("controles.zona") } ?: ZonaMuertaNav.Media
        remapeo = leerRemapeo(p.getProperty("controles.remapeo").orEmpty())
        menuRapido = CombinacionMenuRapido.entries.find { it.name == p.getProperty("controles.menuRapido") } ?: CombinacionMenuRapido.VistaMenu
        tecladoAbrirSolo = p.getProperty("teclado.abrirSolo")?.toBooleanStrictOrNull() ?: true
        tecladoPosicion = PosicionTeclado.entries.find { it.name == p.getProperty("teclado.posicion") } ?: PosicionTeclado.Automatica
        punteroActivo = p.getProperty("puntero.activo")?.toBooleanStrictOrNull() ?: true
        punteroVelocidad = VelocidadPuntero.entries.find { it.name == p.getProperty("puntero.velocidad") } ?: VelocidadPuntero.Media
        punteroZona = ZonaMuertaPuntero.entries.find { it.name == p.getProperty("puntero.zona") } ?: ZonaMuertaPuntero.Media
        punteroDesplazamiento = VelocidadDesplazamiento.entries.find { it.name == p.getProperty("puntero.desplazamiento") } ?: VelocidadDesplazamiento.Medio
    }

    fun escribir(p: Properties) {
        controlElegido?.let { p.setProperty("controles.elegido", it) }
        p.setProperty("controles.estilo", estiloBotones.name)
        p.setProperty("controles.vibracion", vibracion.name)
        p.setProperty("controles.zona", zonaMuertaNav.name)
        p.setProperty("controles.remapeo", escribirRemapeo(remapeo))
        p.setProperty("controles.menuRapido", menuRapido.name)
        p.setProperty("teclado.abrirSolo", tecladoAbrirSolo.toString())
        p.setProperty("teclado.posicion", tecladoPosicion.name)
        p.setProperty("puntero.activo", punteroActivo.toString())
        p.setProperty("puntero.velocidad", punteroVelocidad.name)
        p.setProperty("puntero.zona", punteroZona.name)
        p.setProperty("puntero.desplazamiento", punteroDesplazamiento.name)
    }

    companion object {
        /** Los botones que se pueden cambiar de lugar. */
        val Reasignables = listOf(Boton.A, Boton.B, Boton.X, Boton.Y)

        /**
         * Pasa el botón de AIO [logico] al botón físico [fisico] (los dos entre A, B, X e Y, con nombres de Xbox): el que
         * lo tenía se queda con el que tenía [fisico], así ningún botón se pierde. Devuelve solo lo que cambió de lugar.
         */
        fun asignar(actual: Map<Boton, Boton>, logico: Boton, fisico: Boton): Map<Boton, Boton> {
            if (logico !in Reasignables || fisico !in Reasignables) return actual
            val perm = Reasignables.associateWith { actual[it] ?: it }.toMutableMap()
            val fisicoDeLogico = perm.entries.first { it.value == logico }.key
            if (fisicoDeLogico == fisico) return actual
            val loQueHacia = perm.getValue(fisico)
            perm[fisico] = logico
            perm[fisicoDeLogico] = loQueHacia
            return perm.filter { it.key != it.value }
        }

        fun escribirRemapeo(m: Map<Boton, Boton>) = m.entries.joinToString(",") { "${it.key.name}=${it.value.name}" }

        /** «A=B,B=A» → mapa; lo que no sea un cambio válido entre A, B, X e Y se ignora. */
        fun leerRemapeo(t: String): Map<Boton, Boton> = t.split(',').mapNotNull { par ->
            val (a, b) = par.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
            val de = Reasignables.find { it.name == a } ?: return@mapNotNull null
            val para = Reasignables.find { it.name == b } ?: return@mapNotNull null
            if (de == para) null else de to para
        }.toMap()
    }
}
