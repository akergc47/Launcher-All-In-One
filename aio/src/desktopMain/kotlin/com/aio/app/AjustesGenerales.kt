package com.aio.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.ui.AioColores
import java.util.Properties

/** Cómo se escribe la hora del menú lateral (Configuración › Pantalla y sonido › Inicio, color y hora). */
enum class FormatoHora(val titulo: String) {
    Sistema("Como en Windows"),
    Doce("12 horas"),
    Veinticuatro("24 horas"),
}

/**
 * «Tamaño de la interfaz» (Configuración › Pantalla y sonido › Inicio, color y hora). [factor]: por cuánto se multiplica la escala de
 * AIO (null: lo decide el escalado de Windows, ver [factorDeInterfaz]).
 */
enum class TamanoInterfaz(val titulo: String, val detalle: String, val factor: Float?) {
    Automatico("Automático", "Según el escalado de Windows de esta pantalla", null),
    Normal("Normal", "El más grande, para pantallas chicas como la de la Legion Go", 1f),
    Compacto("Compacto", "Todo un 15 % más chico", 0.85f),
    MuyCompacto("Muy compacto", "Todo un 28 % más chico, para monitores y TV grandes", 0.72f),
}

/**
 * Los ajustes de Configuración que son de AIO entero (no de Juegos, Música ni Cine) y el aviso de que ya se
 * hizo el primer inicio. Se guardan en aio.properties junto al resto del estado de AIO.
 */
class AjustesGenerales {
    /** El asistente de primer inicio ya terminó (o se cerró con «Entrar a AIO»). */
    var primerInicioHecho by mutableStateOf(false)
    /** La carpeta principal que se eligió en el asistente (null: AIO usa sus carpetas de siempre). */
    var carpetaPrincipal by mutableStateOf<String?>(null)
    /** «Fondo» del primer inicio: false = Oscuro (de fábrica), true = Negro puro. */
    var negroPuro: Boolean
        get() = AioColores.negroPuro
        set(v) { AioColores.negroPuro = v }
    /** «Texto grande»: las letras de toda AIO un 15 % más grandes. */
    var textoGrande by mutableStateOf(false)
    var tamanoInterfaz by mutableStateOf(TamanoInterfaz.Automatico)
    var formatoHora by mutableStateOf(FormatoHora.Sistema)
    /** Configuración › Cine › Tráileres y avisos: el póster enfocado se abre en su fondo a los 3 s (de fábrica, sí). */
    var cineVistaPrevia by mutableStateOf(true)
    /** Configuración › Cine › Tráileres y avisos: el aviso de la serie que se estrena, abajo a la izquierda del Inicio (de fábrica, sí). */
    var cineAvisoEstreno by mutableStateOf(true)
    /** Mientras hay un juego abierto, AIO pide al sistema menos prioridad para dejarle el procesador al juego. */
    var prioridadBajaEnJuego by mutableStateOf(false)

    /** Configuración › Sistema › Actualizaciones: buscar y descargar solas las versiones nuevas de AIO. */
    var actualizarSola by mutableStateOf(true)

    /** Las novedades que ya vio y las guías de primera vez que ya pasó. */
    var novedades by mutableStateOf(com.aio.novedades.NovedadesVistas())
    var guiasVistas by mutableStateOf(emptySet<String>())

    // ── Inicio
    /** Configuración › Pantalla y sonido › Inicio: cómo se ve. */
    var temaInicio by mutableStateOf(com.aio.inicio.TemaInicio.Orbita)
    /** «Mostrar» y «Ocultos» del panel de filtros: lo último que se eligió. De fábrica, solo los instalados. */
    var inicioMostrar by mutableStateOf(com.aio.inicio.MostrarCarrusel.Instalados)
    var inicioOcultos by mutableStateOf(false)

    // ── Video de inicio
    var videoActivo by mutableStateOf(false)
    var videoAleatorio by mutableStateOf(false)
    /** 0 a 100. */
    var videoVolumen by mutableIntStateOf(60)
    var videoMensaje by mutableStateOf(true)
    /** El nombre del archivo elegido dentro de la carpeta de videos de inicio. */
    var videoElegido by mutableStateOf<String?>(null)

    // ── Salvapantallas
    var salvaActivo by mutableStateOf(true)
    /** Minutos sin usar AIO: 1, 2, 5 o 10. */
    var salvaMinutos by mutableIntStateOf(1)
    var salvaPeliculas by mutableStateOf(true)
    var salvaSeries by mutableStateOf(true)
    var salvaJuegos by mutableStateOf(true)
    var salvaMusica by mutableStateOf(true)
    /** Cuántos segundos se ve cada cosa: 5, 10, 15 o 20. */
    var salvaSegundos by mutableIntStateOf(SegundosSalvaDeFabrica)
    /** Además de lo tuyo, lo que podría interesarte (de fábrica, no). */
    var salvaInteresJuegos by mutableStateOf(false)
    var salvaInteresCine by mutableStateOf(false)
    var salvaInteresMusica by mutableStateOf(false)

    fun leer(p: Properties) {
        primerInicioHecho = p.getProperty("primerInicioHecho")?.toBooleanStrictOrNull() ?: false
        carpetaPrincipal = p.getProperty("carpetaPrincipal")?.takeIf { it.isNotBlank() }
        negroPuro = p.getProperty("negroPuro")?.toBooleanStrictOrNull() ?: false
        textoGrande = p.getProperty("textoGrande")?.toBooleanStrictOrNull() ?: false
        tamanoInterfaz = TamanoInterfaz.entries.find { it.name == p.getProperty("tamanoInterfaz") } ?: TamanoInterfaz.Automatico
        formatoHora = FormatoHora.entries.find { it.name == p.getProperty("formatoHora") } ?: FormatoHora.Sistema
        cineVistaPrevia = p.getProperty("cine.vistaPrevia")?.toBooleanStrictOrNull() ?: true
        cineAvisoEstreno = p.getProperty("cine.avisoEstreno")?.toBooleanStrictOrNull() ?: true
        prioridadBajaEnJuego = p.getProperty("prioridadBajaEnJuego")?.toBooleanStrictOrNull() ?: false
        actualizarSola = p.getProperty("actualizarSola")?.toBooleanStrictOrNull() ?: true
        novedades = com.aio.novedades.NovedadesVistas(
            p.getProperty("novedades.leida")?.takeIf { it.isNotBlank() }, p.getProperty("novedades.compilacion")?.toIntOrNull() ?: 0,
            p.getProperty("novedades.desde")?.toIntOrNull() ?: 0, p.getProperty("novedades.ventana")?.takeIf { it.isNotBlank() },
        )
        guiasVistas = p.getProperty("guias.vistas").orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        temaInicio = com.aio.inicio.TemaInicio.entries.find { it.name == p.getProperty("inicio.tema") } ?: com.aio.inicio.TemaInicio.Orbita
        inicioMostrar = com.aio.inicio.MostrarCarrusel.entries.find { it.name == p.getProperty("inicio.mostrar") } ?: com.aio.inicio.MostrarCarrusel.Instalados
        inicioOcultos = p.getProperty("inicio.ocultos")?.toBooleanStrictOrNull() ?: false
        videoActivo = p.getProperty("video.activo")?.toBooleanStrictOrNull() ?: false
        videoAleatorio = p.getProperty("video.aleatorio")?.toBooleanStrictOrNull() ?: false
        videoVolumen = (p.getProperty("video.volumen")?.toIntOrNull() ?: 60).coerceIn(0, 100)
        videoMensaje = p.getProperty("video.mensaje")?.toBooleanStrictOrNull() ?: true
        salvaActivo = p.getProperty("salva.activo")?.toBooleanStrictOrNull() ?: true
        salvaMinutos = p.getProperty("salva.minutos")?.toIntOrNull()?.takeIf { it in MinutosSalva } ?: 1
        salvaPeliculas = p.getProperty("salva.peliculas")?.toBooleanStrictOrNull() ?: true
        salvaSeries = p.getProperty("salva.series")?.toBooleanStrictOrNull() ?: true
        salvaJuegos = p.getProperty("salva.juegos")?.toBooleanStrictOrNull() ?: true
        salvaMusica = p.getProperty("salva.musica")?.toBooleanStrictOrNull() ?: true
        // apagadas las cuatro no hay nada que mostrar: es lo mismo que todas
        if (!salvaPeliculas && !salvaSeries && !salvaJuegos && !salvaMusica) { salvaPeliculas = true; salvaSeries = true; salvaJuegos = true; salvaMusica = true }
        salvaSegundos = p.getProperty("salva.segundos")?.toIntOrNull()?.takeIf { it in SegundosSalva } ?: SegundosSalvaDeFabrica
        salvaInteresJuegos = p.getProperty("salva.interes.juegos")?.toBooleanStrictOrNull() ?: false
        salvaInteresCine = p.getProperty("salva.interes.cine")?.toBooleanStrictOrNull() ?: false
        salvaInteresMusica = p.getProperty("salva.interes.musica")?.toBooleanStrictOrNull() ?: false
        videoElegido = p.getProperty("video.elegido")?.takeIf { it.isNotBlank() }
    }

    fun escribir(p: Properties) {
        p.setProperty("primerInicioHecho", primerInicioHecho.toString())
        carpetaPrincipal?.let { p.setProperty("carpetaPrincipal", it) }
        p.setProperty("negroPuro", negroPuro.toString())
        p.setProperty("textoGrande", textoGrande.toString())
        p.setProperty("tamanoInterfaz", tamanoInterfaz.name)
        p.setProperty("formatoHora", formatoHora.name)
        p.setProperty("cine.vistaPrevia", cineVistaPrevia.toString())
        p.setProperty("cine.avisoEstreno", cineAvisoEstreno.toString())
        p.setProperty("prioridadBajaEnJuego", prioridadBajaEnJuego.toString())
        p.setProperty("actualizarSola", actualizarSola.toString())
        novedades.let { n ->
            n.leida?.let { p.setProperty("novedades.leida", it) }
            n.ventana?.let { p.setProperty("novedades.ventana", it) }
            p.setProperty("novedades.compilacion", n.compilacion.toString())
            p.setProperty("novedades.desde", n.desde.toString())
        }
        if (guiasVistas.isNotEmpty()) p.setProperty("guias.vistas", guiasVistas.sorted().joinToString(","))
        p.setProperty("inicio.tema", temaInicio.name)
        p.setProperty("inicio.mostrar", inicioMostrar.name)
        p.setProperty("inicio.ocultos", inicioOcultos.toString())
        p.setProperty("video.activo", videoActivo.toString())
        p.setProperty("video.aleatorio", videoAleatorio.toString())
        p.setProperty("video.volumen", videoVolumen.toString())
        p.setProperty("video.mensaje", videoMensaje.toString())
        videoElegido?.let { p.setProperty("video.elegido", it) }
        p.setProperty("salva.activo", salvaActivo.toString())
        p.setProperty("salva.minutos", salvaMinutos.toString())
        p.setProperty("salva.peliculas", salvaPeliculas.toString())
        p.setProperty("salva.series", salvaSeries.toString())
        p.setProperty("salva.juegos", salvaJuegos.toString())
        p.setProperty("salva.musica", salvaMusica.toString())
        p.setProperty("salva.segundos", salvaSegundos.toString())
        p.setProperty("salva.interes.juegos", salvaInteresJuegos.toString())
        p.setProperty("salva.interes.cine", salvaInteresCine.toString())
        p.setProperty("salva.interes.musica", salvaInteresMusica.toString())
    }

    companion object { val MinutosSalva = listOf(1, 2, 5, 10); val SegundosSalva = listOf(5, 10, 15, 20); const val SegundosSalvaDeFabrica = 10 }
}
