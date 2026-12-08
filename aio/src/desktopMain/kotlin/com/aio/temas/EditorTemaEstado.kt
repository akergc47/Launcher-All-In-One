package com.aio.temas

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/*
 * Lógica del editor de temas, igual que la de diseno/ilustraciones/EditorTema.dc.html: las tablas de opciones, los
 * elementos de la vista previa (que se mueven, cambian de tamaño, se quitan y se regresan), deshacer y rehacer,
 * guardar, cancelar y restablecer, y el orden en que se recorre todo con el control o el teclado.
 */

/** Tablas del editor (mismos valores y nombres que la ilustración). */
object OpcionesEditor {
    val Pestanas = listOf("Portadas", "Fondo", "Animación", "Texto", "Sonido", "Colores", "Elementos")
    val Formas = listOf("Vertical", "Horizontal", "Cuadrada")
    val TiposPortada = listOf("Estática", "GIF animado")
    val TiposFondo = listOf("Estático", "GIF animado")
    val MovimientosPortada = listOf("Ninguna", "Reflejo espejo", "Latido", "Flotar", "Inclinar 3D")
    val Espacios = listOf("Juntas", "Normal", "Amplio")
    val EspaciosPx = listOf(8, 16, 26)
    val Sombras = listOf("Ninguna", "Suave", "Fuerte")
    val Grosores = listOf("Fino", "Normal", "Grueso")
    val GrosoresPx = listOf(2, 3, 5)
    val Oscuridades = listOf("Ligera", "Media", "Intensa")
    val OscuridadAlfa = listOf(0f, 0.25f, 0.5f)
    val Velocidades = listOf("Lenta", "Normal", "Rápida")
    val VelocidadMul = listOf(1.6f, 1f, 0.6f)
    val TamanosTexto = listOf("Chico", "Normal", "Grande")
    val TextoPortada = listOf(11, 13, 16)
    val TextoTitulo = listOf(22, 30, 40)
    val Nombres = listOf("Mostrar", "Ocultar")
    val Fondos = listOf("Arte del juego", "Difuminado", "Color sólido")
    /** [nombre, ancho, alto] de las portadas verticales. */
    val Tamanos = listOf(Triple("Chica", 92, 130), Triple("Mediana", 116, 164), Triple("Grande", 140, 198), Triple("Enorme", 168, 238))
    val Redondeos = listOf("Recto" to 0, "Suave" to 6, "Redondo" to 14, "Muy redondo" to 26)
    val AnimacionesJugar = listOf("Despegue", "Destello", "Zoom", "Ninguna")
    val SonidosNavegar = listOf("Cristal", "Clic", "Burbuja", "Retro 8-bit", "Campanita", "Ninguno")
    val ColoresEnfoque = listOf(Color(0xFFFFFFFF), Color(0xFF7C5CFF), Color(0xFF2EC5E8), Color(0xFF3FCF8E), Color(0xFFF5A524), Color(0xFFFF4D6D))
    val ColoresBoton = listOf(Color(0xFF7C5CFF), Color(0xFF2F7BFF), Color(0xFF3FCF8E), Color(0xFFF5A524), Color(0xFFE5484D), Color(0xFFF2F4F8))
    /** Barra de navegación; la última es transparente (se pinta como cuadros grises en su muestra). */
    val ColoresBarra = listOf(Color(0x8C0B0D12), Color(0x1FFFFFFF), Color(0xFF0E2A5C), Color(0xFF1B2838), Color(0xFF13207A), Color.Transparent)
    val NombresBarra = listOf("Oscura", "Cristal", "Azul", "Gris azulado", "Índigo", "Transparente")
    /** Tamaño de la vista previa. */
    const val AnchoVista = 860
    const val AltoVista = 520
    val ColoresPortadas = listOf(Color(0xFF2E4A7A), Color(0xFF2E6B5A), Color(0xFF2F6E3B), Color(0xFF7A2E2E), Color(0xFF6B2E5A), Color(0xFF7A5A2E))
    val TitulosPortadas = listOf("HELLDIVERS 2", "Bodycam", "Forza 5", "Hades II", "Celeste", "Rally X")
    /** Lo que se puede agregar a la vista previa (pestaña Elementos). */
    val Agregables = listOf(
        TipoElemento.Portada to "Portada", TipoElemento.Texto to "Texto", TipoElemento.Boton to "Botón",
        TipoElemento.Deseos to "Lista de deseos", TipoElemento.Amigos to "Amigos conectados", TipoElemento.Reloj to "Fecha y hora",
        TipoElemento.Calendario to "Calendario de estrenos", TipoElemento.Recientes to "Jugados hace poco",
        TipoElemento.SeguirViendo to "Seguir viendo", TipoElemento.UltimaCancion to "Última canción",
    )
    /** Franja de «Jugados hace poco»: 8 colores en partes iguales. */
    val Franja = listOf(Color(0xFF5A6B2E), Color(0xFF7A3D2E), Color(0xFF2E5F7A), Color(0xFF4A4F5C), Color(0xFF6B4F2E), Color(0xFF2E4A7A), Color(0xFF3D2E7A), Color(0xFF6B2E5A))
}

/** Tipos de elemento de la vista previa, con su tamaño de fábrica (los que no lo traen en el elemento). */
enum class TipoElemento(val nombre: String, val ancho: Int, val alto: Int) {
    Portada("Portada", 0, 0),
    Texto("Texto", 220, 40),
    Boton("Botón", 120, 44),
    Deseos("Lista de deseos", 64, 64),
    Amigos("Amigos conectados", 230, 84),
    Reloj("Fecha y hora", 190, 64),
    Calendario("Calendario de estrenos", 280, 160),
    Recientes("Jugados hace poco", 480, 56),
    SeguirViendo("Seguir viendo", 300, 72),
    UltimaCancion("Última canción", 300, 72),
}

/** Un elemento de la vista previa. [escala]: lo que se agrandó o achicó con el botón de tamaño. */
@Immutable
data class ElementoVista(
    val id: String,
    val tipo: TipoElemento,
    val x: Int,
    val y: Int,
    /** Portadas: cuál de las 6 de ejemplo (la 0 es la principal, 12 % más grande). */
    val n: Int = 0,
    /** Texto o botón: lo que dice. */
    val texto: String = "",
    /** El título grande (su tamaño sale de «Tamaño del texto»). */
    val grande: Boolean = false,
    val tamanoLetra: Int = 0,
    val ancho: Int = 0,
    val alto: Int = 0,
    val escala: Float = 1f,
    /** Botón que prueba el sonido (los demás prueban la animación). */
    val sonido: Boolean = false,
)

/** Todo lo que el editor ajusta de un tema (lo que se guarda). */
@Immutable
data class PersonalizacionTema(
    val tamano: Int = 1,
    val redondeo: Int = 2,
    val forma: Int = 0,
    val tipoPortada: Int = 0,
    val espacio: Int = 1,
    val sombra: Int = 1,
    val grosor: Int = 1,
    val movimiento: Int = 0,
    val fondo: Int = 0,
    val tipoFondo: Int = 0,
    val oscuridad: Int = 0,
    val animacion: Int = 0,
    val velocidad: Int = 1,
    val tamanoTexto: Int = 1,
    val nombres: Int = 0,
    val sonido: Int = 0,
    val colorEnfoque: Int = 0,
    val colorBoton: Int = 0,
    val colorBarra: Int = 0,
    val elementos: List<ElementoVista> = elementosDeFabrica(),
    val eliminados: List<ElementoVista> = emptyList(),
)

/** Los elementos con que empieza la vista previa (como en la ilustración). */
fun elementosDeFabrica(): List<ElementoVista> = buildList {
    for (i in 0 until 6) add(ElementoVista("c$i", TipoElemento.Portada, 24 + i * 132, 96, n = i))
    add(ElementoVista("t1", TipoElemento.Texto, 24, 290, texto = "HELLDIVERS 2", grande = true, ancho = 440, alto = 44))
    add(ElementoVista("t2", TipoElemento.Texto, 24, 342, texto = "315 h · Steam", tamanoLetra = 13, ancho = 300, alto = 24))
    add(ElementoVista("b1", TipoElemento.Boton, 24, 378, texto = "Jugar", ancho = 120))
    add(ElementoVista("b2", TipoElemento.Boton, 156, 378, texto = "Probar animación", ancho = 170))
    add(ElementoVista("b3", TipoElemento.Boton, 338, 378, texto = "Probar sonido", ancho = 150, sonido = true))
    add(ElementoVista("r1", TipoElemento.Recientes, 24, 440))
    add(ElementoVista("w1", TipoElemento.SeguirViendo, 536, 290))
    add(ElementoVista("s1", TipoElemento.UltimaCancion, 536, 372))
}

/** Math.round de JavaScript (la mitad sube, también en negativos). */
internal fun redondearJs(v: Float): Int = kotlin.math.floor(v + 0.5f).toInt()

/** Ancho y alto de las portadas según tamaño y forma. */
fun medidaPortada(p: PersonalizacionTema): Pair<Int, Int> {
    val (_, w, h) = OpcionesEditor.Tamanos[p.tamano]
    return when (p.forma) {
        0 -> w to h
        1 -> redondearJs(h * 1.15f) to redondearJs(w * 0.75f)
        else -> redondearJs(w * 1.1f).let { it to it }
    }
}

/** Tamaño de un elemento en la vista previa. */
fun medidaElemento(e: ElementoVista, p: PersonalizacionTema): Pair<Int, Int> {
    val s = e.escala
    if (e.tipo == TipoElemento.Portada) {
        val (w, h) = medidaPortada(p)
        val principal = if (e.n == 0) 1.12f else 1f
        return redondearJs(w * principal * s) to redondearJs(h * principal * s)
    }
    val w = if (e.ancho > 0) e.ancho else e.tipo.ancho
    val h = if (e.ancho > 0) (if (e.alto > 0) e.alto else e.tipo.alto) else e.tipo.alto
    return redondearJs(w * s) to redondearJs(h * s)
}

/** Color de texto legible sobre [fondo] (WCAG: luminancia > 0.179 → texto oscuro). */
fun textoSobre(fondo: Color): Color {
    if (fondo.alpha < 1f) return Color.White
    fun lin(v: Float) = if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()
    val l = 0.2126f * lin(fondo.red) + 0.7152f * lin(fondo.green) + 0.0722f * lin(fondo.blue)
    return if (l > 0.179f) Color(0xFF0B0D12) else Color.White
}

/**
 * Estado del editor. Lo que se ve es [actual]; [guardada] es lo último guardado (Cancelar regresa a ella).
 * [historial] y [rehacer] guardan los elementos (deshacer/rehacer solo cubren la vista previa, como en la ilustración).
 */
class EstadoEditorTema(inicial: PersonalizacionTema = PersonalizacionTema()) {
    var actual by mutableStateOf(inicial)
    var guardada by mutableStateOf(inicial)
        private set
    var pestana by mutableIntStateOf(0)
    /** Qué control tiene el enfoque del control o del teclado (índice en el orden de recorrido). */
    var enfoque by mutableIntStateOf(0)
    var editando by mutableStateOf(false)
    /** El elemento tomado para moverlo con la cruceta (en modo edición). */
    var tomado by mutableStateOf("")
    /** Vista previa: 0 = Juegos, 1 = Inicio. */
    var vista by mutableIntStateOf(0)
    /** Último aparato usado: con control se muestran sus botones; con teclado, sus teclas. */
    var conControl by mutableStateOf(true)
    /** Elemento que se está quitando (se encoge y desaparece en 320 ms) y el que acaba de regresar (crece). */
    var quitando by mutableStateOf("")
    var regresando by mutableStateOf("")
    /** «Probar sonido»: cambia en cada prueba para volver a animar el aviso. */
    var aviso by mutableIntStateOf(0)
    /** «Probar animación»: cuenta las pruebas (cada una lanza la animación al pulsar Jugar). */
    var lanzamiento by mutableIntStateOf(0)
    private val historial = ArrayDeque<Pair<List<ElementoVista>, List<ElementoVista>>>()
    private val porRehacer = ArrayDeque<Pair<List<ElementoVista>, List<ElementoVista>>>()
    /** Cambia cada vez que cambian el historial o lo guardado (para que la vista lo vuelva a leer). */
    var version by mutableIntStateOf(0)
        private set
    private var antesDeTomar: Pair<List<ElementoVista>, List<ElementoVista>>? = null
    private var seMovio = false

    val puedeDeshacer get() = version >= 0 && historial.isNotEmpty()
    val puedeRehacer get() = version >= 0 && porRehacer.isNotEmpty()

    private fun foto() = actual.elementos to actual.eliminados

    private fun anotarHistorial(f: Pair<List<ElementoVista>, List<ElementoVista>>) {
        historial.addLast(f)
        if (historial.size > 80) historial.removeFirst()
        porRehacer.clear()
        version++
    }

    private fun confirmar(nueva: PersonalizacionTema) {
        anotarHistorial(foto())
        actual = nueva
    }

    fun cambiar(f: (PersonalizacionTema) -> PersonalizacionTema) { actual = f(actual) }

    fun elegirPestana(i: Int) { pestana = i; enfoque = 0 }

    fun deshacer() {
        if (historial.isEmpty()) return
        soltarSinHistorial()
        porRehacer.addLast(foto())
        val (e, q) = historial.removeLast()
        actual = actual.copy(elementos = e, eliminados = q)
        version++
    }

    fun rehacerCambio() {
        if (porRehacer.isEmpty()) return
        soltarSinHistorial()
        historial.addLast(foto())
        val (e, q) = porRehacer.removeLast()
        actual = actual.copy(elementos = e, eliminados = q)
        version++
    }

    private fun soltarSinHistorial() { seMovio = false; antesDeTomar = null; tomado = "" }

    private var siguienteId = 0

    fun agregar(tipo: TipoElemento) {
        val id = "n${System.currentTimeMillis().toString(36)}${siguienteId++}"
        var e = ElementoVista(id, tipo, 60, 120)
        when (tipo) {
            TipoElemento.Portada -> e = e.copy(n = actual.elementos.count { it.tipo == TipoElemento.Portada } % 6)
            TipoElemento.Texto -> e = e.copy(texto = "Mi texto", tamanoLetra = 16, ancho = 220, alto = 40)
            TipoElemento.Boton -> e = e.copy(texto = "Botón", ancho = 120)
            else -> {}
        }
        confirmar(actual.copy(elementos = actual.elementos + e))
    }

    /** Empieza a quitar un elemento; la vista llama a [terminarDeQuitar] al acabar la animación (320 ms). */
    fun quitar(id: String) {
        if (quitando.isNotEmpty() || actual.elementos.none { it.id == id }) return
        quitando = id
    }

    fun terminarDeQuitar(id: String) {
        quitando = ""
        val e = actual.elementos.find { it.id == id } ?: return
        if (tomado == id) { seMovio = false; antesDeTomar = null }
        confirmar(actual.copy(elementos = actual.elementos.filter { it.id != id }, eliminados = actual.eliminados + e))
        if (tomado == id) tomado = ""
    }

    fun regresar(id: String) {
        val e = actual.eliminados.find { it.id == id } ?: return
        confirmar(actual.copy(elementos = actual.elementos + e, eliminados = actual.eliminados.filter { it.id != id }))
        regresando = id
    }

    /** «Espacio entre portadas»: reacomoda las portadas en fila (de izquierda a derecha) con ese espacio. */
    fun elegirEspacio(i: Int) {
        val gap = OpcionesEditor.EspaciosPx[i]
        val p = actual.copy(espacio = i)
        val portadas = p.elementos.filter { it.tipo == TipoElemento.Portada }.sortedBy { it.x }
        val pos = HashMap<String, Int>()
        var x = 24
        for (o in portadas) { pos[o.id] = x; x += medidaElemento(o, p).first + gap }
        confirmar(p.copy(elementos = p.elementos.map { o ->
            pos[o.id]?.let { o.copy(x = min(OpcionesEditor.AnchoVista - medidaElemento(o, p).first, it)) } ?: o
        }))
    }

    /** Dentro de la vista previa y debajo de su barra (52). */
    fun acotar(e: ElementoVista, x: Int, y: Int, p: PersonalizacionTema = actual): Pair<Int, Int> {
        val (w, h) = medidaElemento(e, p)
        return max(0, min(OpcionesEditor.AnchoVista - w, x)) to max(52, min(OpcionesEditor.AltoVista - h, y))
    }

    /** Mueve el elemento tomado con la cruceta (10 px por pulsación). */
    fun empujar(id: String, dx: Int, dy: Int) {
        seMovio = true
        actual = actual.copy(elementos = actual.elementos.map {
            if (it.id == id) acotar(it, it.x + dx, it.y + dy).let { (x, y) -> it.copy(x = x, y = y) } else it
        })
    }

    /** Arrastre con el ratón: la posición se ajusta a una cuadrícula de 10 px. */
    fun arrastrar(id: String, x0: Int, y0: Int, dx: Float, dy: Float) {
        actual = actual.copy(elementos = actual.elementos.map {
            if (it.id == id) acotar(it, redondearJs((x0 + dx) / 10f) * 10, redondearJs((y0 + dy) / 10f) * 10).let { (x, y) -> it.copy(x = x, y = y) } else it
        })
    }

    /** Cambio de tamaño con el botón de las flechas: de 0.6 a 1.5 (portadas) o 1.8 (lo demás), en pasos de 0.05. */
    fun escalar(id: String, escala0: Float, proporcion: Float) {
        actual = actual.copy(elementos = actual.elementos.map {
            if (it.id != id) return@map it
            val (lo, hi) = if (it.tipo == TipoElemento.Portada) 0.6f to 1.5f else 0.6f to 1.8f
            val s = max(lo, min(hi, redondearJs(escala0 * proporcion * 20f) / 20f))
            val e = it.copy(escala = s)
            acotar(e, it.x, it.y).let { (x, y) -> e.copy(x = x, y = y) }
        })
    }

    /** Guarda en el historial lo que había antes de un arrastre con el ratón. */
    fun anotarArrastre(antes: Pair<List<ElementoVista>, List<ElementoVista>>) = anotarHistorial(antes)

    fun fotoActual() = foto()

    /** Elegir un elemento: en edición lo toma (o lo suelta); fuera de edición, un botón hace su prueba. */
    fun actuarSobre(id: String) {
        if (editando) return alternarTomado(id)
        val e = actual.elementos.find { it.id == id } ?: return
        if (e.tipo == TipoElemento.Boton) probarBoton(e)
    }

    fun probarBoton(e: ElementoVista) {
        if (editando) return
        if (e.sonido) aviso++ else lanzamiento++
    }

    private fun alternarTomado(id: String) {
        if (tomado == id) return soltar()
        if (tomado.isNotEmpty()) soltar()
        antesDeTomar = foto(); seMovio = false
        tomado = id
    }

    fun soltar() {
        val f = antesDeTomar
        if (seMovio && f != null) anotarHistorial(f)
        seMovio = false; antesDeTomar = null
        tomado = ""
    }

    fun salirDeEdicion() { if (tomado.isNotEmpty()) soltar(); editando = false }

    fun cancelar() {
        soltarSinHistorial(); historial.clear(); porRehacer.clear()
        actual = guardada
        enfoque = 0; editando = false; version++
    }

    fun guardar() {
        guardada = actual
        historial.clear(); porRehacer.clear(); seMovio = false; antesDeTomar = null
        editando = false; tomado = ""; version++
    }

    fun restablecer() {
        historial.clear(); porRehacer.clear(); seMovio = false; antesDeTomar = null
        actual = PersonalizacionTema()
        enfoque = 0; editando = false; tomado = ""; version++
    }

    /** Texto de ayuda de arriba a la derecha de la vista previa. */
    val ayuda: String
        get() = if (editando) (if (tomado.isNotEmpty()) "Mueve el elemento · suelta para dejarlo" else "Arrastra para mover · toca el fondo para salir")
        else "Mantén presionado un elemento para editar"

    /** Nombre de un elemento en la lista de eliminados. */
    fun nombreDe(e: ElementoVista): String = when (e.tipo) {
        TipoElemento.Texto -> "Texto: " + e.texto
        TipoElemento.Boton -> "Botón: " + e.texto
        TipoElemento.Portada -> "Portada ${e.n + 1}"
        else -> e.tipo.nombre
    }

    /** Color del texto de un elemento según lo que tenga debajo (portada, fondo o el color de los botones). */
    fun colorTextoDe(e: ElementoVista): Color {
        val p = actual
        return when (e.tipo) {
            TipoElemento.Portada -> textoSobre(OpcionesEditor.ColoresPortadas[e.n])
            TipoElemento.Boton -> textoSobre(OpcionesEditor.ColoresBoton[p.colorBoton])
            else -> {
                val (w, h) = medidaElemento(e, p)
                val cx = e.x + w / 2f
                val cy = e.y + h / 2f
                for (o in p.elementos) {
                    if (o.tipo != TipoElemento.Portada) continue
                    val (ow, oh) = medidaElemento(o, p)
                    if (cx >= o.x && cx <= o.x + ow && cy >= o.y && cy <= o.y + oh) return textoSobre(OpcionesEditor.ColoresPortadas[o.n])
                }
                textoSobre(if (p.fondo == 2) Color(0xFF10131A) else Color(0xFF1D3A7A))
            }
        }
    }
}

/** Un lugar del recorrido con el control o el teclado: su clave y qué hace al elegirlo. */
class Parada(val clave: String, val elegir: () -> Unit)

/** Grupos de opciones de cada pestaña, en orden (para el recorrido y para dibujarlas). */
fun EstadoEditorTema.gruposDePestana(p: Int): List<String> = when (p) {
    0 -> listOf("tamano", "redondeo", "forma", "tipoPortada", "espacio", "sombra", "grosor")
    1 -> listOf("fondo", "tipoFondo", "oscuridad")
    2 -> listOf("animacion", "movimiento", "velocidad")
    3 -> listOf("tamanoTexto", "nombres")
    4 -> listOf("sonido")
    5 -> listOf("colorEnfoque", "colorBoton", "colorBarra")
    else -> listOf("agregar", "eliminados")
}

/** Cuántas opciones tiene cada grupo y qué pasa al elegir la i-ésima. */
fun EstadoEditorTema.opcionesDe(grupo: String): Int = when (grupo) {
    "tamano" -> 4; "redondeo" -> 4; "forma" -> 3; "tipoPortada" -> 2; "espacio" -> 3; "sombra" -> 3; "grosor" -> 3
    "fondo" -> 3; "tipoFondo" -> 2; "oscuridad" -> 3
    "animacion" -> 4; "movimiento" -> 5; "velocidad" -> 3
    "tamanoTexto" -> 3; "nombres" -> 2; "sonido" -> 6
    "colorEnfoque", "colorBoton", "colorBarra" -> 6
    "agregar" -> OpcionesEditor.Agregables.size
    "eliminados" -> actual.eliminados.size
    else -> 0
}

fun EstadoEditorTema.elegirOpcion(grupo: String, i: Int) {
    when (grupo) {
        "tamano" -> cambiar { it.copy(tamano = i) }
        "redondeo" -> cambiar { it.copy(redondeo = i) }
        "forma" -> cambiar { it.copy(forma = i) }
        "tipoPortada" -> cambiar { it.copy(tipoPortada = i) }
        "espacio" -> elegirEspacio(i)
        "sombra" -> cambiar { it.copy(sombra = i) }
        "grosor" -> cambiar { it.copy(grosor = i) }
        "fondo" -> cambiar { it.copy(fondo = i) }
        "tipoFondo" -> cambiar { it.copy(tipoFondo = i) }
        "oscuridad" -> cambiar { it.copy(oscuridad = i) }
        "animacion" -> cambiar { it.copy(animacion = i) }
        "movimiento" -> cambiar { it.copy(movimiento = i) }
        "velocidad" -> cambiar { it.copy(velocidad = i) }
        "tamanoTexto" -> cambiar { it.copy(tamanoTexto = i) }
        "nombres" -> cambiar { it.copy(nombres = i) }
        "sonido" -> cambiar { it.copy(sonido = i) }
        "colorEnfoque" -> cambiar { it.copy(colorEnfoque = i) }
        "colorBoton" -> cambiar { it.copy(colorBoton = i) }
        "colorBarra" -> cambiar { it.copy(colorBarra = i) }
        "agregar" -> agregar(OpcionesEditor.Agregables[i].first)
        "eliminados" -> actual.eliminados.getOrNull(i)?.let { regresar(it.id) }
    }
}

/** La opción elegida de un grupo (-1 si el grupo no marca ninguna, como Agregar y Eliminados). */
fun PersonalizacionTema.elegidaDe(grupo: String): Int = when (grupo) {
    "tamano" -> tamano; "redondeo" -> redondeo; "forma" -> forma; "tipoPortada" -> tipoPortada; "espacio" -> espacio
    "sombra" -> sombra; "grosor" -> grosor; "fondo" -> fondo; "tipoFondo" -> tipoFondo; "oscuridad" -> oscuridad
    "animacion" -> animacion; "movimiento" -> movimiento; "velocidad" -> velocidad; "tamanoTexto" -> tamanoTexto
    "nombres" -> nombres; "sonido" -> sonido; "colorEnfoque" -> colorEnfoque; "colorBoton" -> colorBoton; "colorBarra" -> colorBarra
    else -> -1
}

/**
 * El orden en que se recorre el editor con la cruceta o las flechas (como la ilustración): las pestañas, las opciones
 * de la pestaña abierta, los elementos de la vista previa, deshacer, rehacer, aplicar, y los cuatro botones de abajo.
 */
fun EstadoEditorTema.recorrido(): List<Parada> = buildList {
    OpcionesEditor.Pestanas.indices.forEach { i -> add(Parada("pestana:$i") { elegirPestana(i) }) }
    for (g in gruposDePestana(pestana)) for (i in 0 until opcionesDe(g)) add(Parada("$g:$i") { elegirOpcion(g, i) })
    for (e in actual.elementos) add(Parada("elemento:${e.id}") { actuarSobre(e.id) })
    add(Parada("deshacer") { deshacer() })
    add(Parada("rehacer") { rehacerCambio() })
    add(Parada("aplicar") { guardar() })
    add(Parada("restablecer") { restablecer() })
    add(Parada("nuevo") { })
    add(Parada("cancelar") { cancelar() })
    add(Parada("guardar") { guardar() })
}

/** ¿Tiene el enfoque la parada [clave]? */
fun EstadoEditorTema.enfocado(clave: String): Boolean = recorrido().getOrNull(enfoque)?.clave == clave

/** Cruceta o flechas: arriba e izquierda van al anterior; abajo y derecha al siguiente (con vuelta). */
fun EstadoEditorTema.mover(d: Int) {
    val n = recorrido().size
    if (n > 0) enfoque = ((enfoque + d) % n + n) % n
}

/** A o Enter: elige lo enfocado. */
fun EstadoEditorTema.activar() { recorrido().getOrNull(enfoque)?.elegir?.invoke() }
