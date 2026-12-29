package com.aio.cine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aio.entrada.Boton
import com.aio.entrada.EventoEntrada
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.ui.SonidosNavegacion

/**
 * Una fila de la pantalla: su [clave] y cuántos elementos se enfocan. Con [columnas], es una rejilla que se recorre también
 * hacia arriba y hacia abajo. [entrada]: a cuál se llega la primera vez; con [siempreEntrada], cada vez que se llega de otra
 * fila (las pestañas y las temporadas: se entra a la elegida).
 *
 * Para una pantalla con dos columnas (Buscar): [zona] es la columna de la fila (0: es de todas, como las pestañas) y ↑↓ no salen de
 * ella; las filas con el mismo [par] van una al lado de la otra (de izquierda a derecha) y ←→ pasan entre ellas; [centros], dónde está
 * cada elemento a lo ancho (0 a 1): entre dos filas que los tienen, ↑↓ van al que queda más cerca, como en un teclado.
 */
data class FilaFoco(
    val clave: String, val cantidad: Int, val columnas: Int = 0, val entrada: Int = 0, val siempreEntrada: Boolean = false,
    val zona: Int = 0, val par: String? = null, val centros: List<Float>? = null,
)

/**
 * El enfoque de las pantallas de Cine, como en la app de Apple TV: filas una debajo de otra, cada una recuerda en qué
 * elemento te quedaste; ↑↓ cambian de fila y ←→ de elemento. No depende de lo que está dibujado (las filas y las rejillas
 * solo componen lo que se ve), así que se puede ir a cualquier elemento aunque aún no esté en pantalla.
 */
class EnfoqueFilas {
    var filas: List<FilaFoco> = emptyList()
        private set
    var fila by mutableStateOf<String?>(null)
        private set
    private val indices = mutableStateMapOf<String, Int>()

    /** Lo último lo enfocó el ratón al pasar encima: la pantalla no se desplaza (si no, se movería debajo del puntero). */
    var porRaton by mutableStateOf(false)
        private set

    /** La columna en la que se está (la última, si el enfoque está en una fila que es de todas) y la última fila de cada una. */
    private var zona = 0
    private val filaDeZona = HashMap<Int, String>()

    /** Ya se movió el enfoque (con el control, el ratón o desde otra pantalla): lo que cargue después no lo quita de ahí. */
    private var tocado = false

    fun indice(clave: String): Int = indices[clave] ?: filas.firstOrNull { it.clave == clave }?.entrada ?: 0

    fun esta(clave: String, i: Int): Boolean = fila == clave && indice(clave) == i

    /**
     * Las filas que hay ahora. Se empieza en [inicial] (aunque tarde en cargar, mientras no te muevas). Si la enfocada ya no
     * está, el enfoque va a la que quedó en su lugar.
     */
    fun poner(nuevas: List<FilaFoco>, inicial: String? = null) {
        val utiles = nuevas.filter { it.cantidad > 0 }
        if (utiles == filas && fila != null) return
        val antes = filas
        filas = utiles
        utiles.forEach { f -> indices[f.clave]?.let { i -> if (i >= f.cantidad) indices[f.clave] = f.cantidad - 1 } }
        if (!tocado && utiles.any { it.clave == inicial }) { fila = inicial; return }
        val actual = fila
        if (actual != null && utiles.any { it.clave == actual }) return
        if (utiles.isEmpty()) { fila = null; return }
        // en su misma columna, si la hay
        val z = antes.firstOrNull { it.clave == actual }?.zona ?: 0
        val hermanas = utiles.filter { it.zona == z }.ifEmpty { utiles }
        val lugar = if (actual == null) -1 else (if (hermanas === utiles) antes else antes.filter { it.zona == z }).indexOfFirst { it.clave == actual }
        fila = when {
            lugar >= 0 -> hermanas[lugar.coerceAtMost(hermanas.lastIndex)].clave
            else -> utiles.firstOrNull { it.clave == inicial }?.clave ?: utiles.first().clave
        }
    }

    fun enfocar(clave: String, i: Int, raton: Boolean = false) {
        tocado = true
        fila = clave
        indices[clave] = i
        porRaton = raton
        filas.firstOrNull { it.clave == clave }?.zona?.takeIf { it > 0 }?.let { zona = it; filaDeZona[it] = clave }
    }

    /** En qué columna está el enfoque (0: en una fila que es de todas, como las pestañas). */
    val zonaDeAhora: Int get() = filas.firstOrNull { it.clave == fila }?.zona ?: 0

    /** Pasa a la columna [z], a donde te quedaste en ella (o a [preferida], o a su primera fila); false si no tiene nada. */
    fun cruzar(z: Int, preferida: String? = null): Boolean {
        val suyas = filas.filter { it.zona == z }
        val f = suyas.firstOrNull { it.clave == filaDeZona[z] } ?: suyas.firstOrNull { it.clave == preferida } ?: suyas.firstOrNull() ?: return false
        enfocar(f.clave, (if (f.siempreEntrada) f.entrada else indice(f.clave)).coerceIn(0, f.cantidad - 1))
        return true
    }

    /** La columna [z] cambió por completo (otra búsqueda): se vuelve a entrar por su principio. [claves]: sus filas, que empiezan de cero. */
    fun olvidarZona(z: Int, claves: List<String>) { if (zonaDeAhora != z) { filaDeZona.remove(z); claves.forEach { indices.remove(it) } } }

    /** La fila que sigue de la [n] hacia [d] (1 abajo, −1 arriba) en su columna; de las que van una al lado de la otra, la primera. */
    private fun vecina(n: Int, d: Int): FilaFoco? {
        val f = filas[n]
        val z = if (f.zona > 0) f.zona else zona
        fun sirve(g: FilaFoco) = (f.par == null || g.par != f.par) && (g.zona == 0 || z == 0 || g.zona == z)
        val lado = if (d > 0) filas.subList(n + 1, filas.size) else filas.subList(0, n).asReversed()
        val g = lado.firstOrNull(::sirve) ?: return null
        return if (g.par == null) g else filas.first { it.par == g.par }
    }

    /** La fila de al lado de [f] (las del mismo par). */
    private fun alLado(f: FilaFoco, d: Int): FilaFoco? = f.par?.let { p -> filas.filter { it.par == p }.let { l -> l.getOrNull(l.indexOf(f) + d) } }

    /**
     * El dedo dejó la fila [clave] en el elemento [i]: si era la enfocada, el enfoque va con ella; si no, solo se recuerda. La página
     * no se mueve: el dedo ya la dejó donde quería.
     */
    fun llevar(clave: String, i: Int) { if (fila == clave) enfocar(clave, i, raton = true) else recordar(clave, i) }

    /** La página se movió con el dedo: se queda ahí hasta que el control o el teclado muevan el enfoque. */
    fun soltarVista() { porRaton = true }

    /** Pone en qué elemento queda una fila sin llevar el enfoque a ella. */
    fun recordar(clave: String, i: Int) { indices[clave] = i }

    /** ¿Es la primera fila? (sin contar las de arriba que se digan, como las pestañas). */
    fun enPrimera(excepto: String? = null): Boolean = filas.firstOrNull { it.clave != excepto }?.clave == fila

    /** Mueve el enfoque; false si en esa dirección no hay nada. */
    fun mover(b: Boton): Boolean {
        val n = filas.indexOfFirst { it.clave == fila }
        if (n < 0) { val p = filas.firstOrNull() ?: return false; enfocar(p.clave, p.entrada); return true }
        val f = filas[n]
        val i = indice(f.clave).coerceIn(0, f.cantidad - 1)
        val c = f.columnas
        when (b) {
            Boton.Izquierda -> {
                if (if (c > 0) i % c == 0 else i == 0) { val g = alLado(f, -1) ?: return false; enfocar(g.clave, indice(g.clave).coerceIn(0, g.cantidad - 1)) }
                else enfocar(f.clave, i - 1)
            }
            Boton.Derecha -> {
                if (i + 1 >= f.cantidad || (c > 0 && (i + 1) % c == 0)) { val g = alLado(f, 1) ?: return false; enfocar(g.clave, indice(g.clave).coerceIn(0, g.cantidad - 1)) }
                else enfocar(f.clave, i + 1)
            }
            Boton.Abajo -> {
                // en la rejilla: la fila de abajo (la última puede tener menos: al último)
                if (c > 0 && i / c < (f.cantidad - 1) / c) enfocar(f.clave, (i + c).coerceAtMost(f.cantidad - 1))
                else { val g = vecina(n, 1) ?: return false; entrar(g, desdeArriba = true, f.centros?.getOrNull(i)) }
            }
            Boton.Arriba -> {
                if (c > 0 && i >= c) enfocar(f.clave, i - c)
                else { val g = vecina(n, -1) ?: return false; entrar(g, desdeArriba = false, f.centros?.getOrNull(i)) }
            }
            else -> return false
        }
        return true
    }

    private fun entrar(g: FilaFoco, desdeArriba: Boolean, centro: Float?) {
        if (centro != null && g.centros != null) { enfocar(g.clave, g.centros.indices.minBy { kotlin.math.abs(g.centros[it] - centro) }.coerceIn(0, g.cantidad - 1)); return }
        val guardado = if (g.siempreEntrada) g.entrada else indices[g.clave] ?: g.entrada
        val i = guardado.coerceIn(0, g.cantidad - 1)
        // a una rejilla se entra por la orilla de donde se viene, en la columna donde te quedaste
        enfocar(g.clave, if (g.columnas <= 0) i else if (desdeArriba) (i % g.columnas).coerceAtMost(g.cantidad - 1) else {
            val primera = (g.cantidad - 1) / g.columnas * g.columnas
            (primera + i % g.columnas).coerceAtMost(g.cantidad - 1)
        })
    }

    /** Salta [n] elementos dentro de la fila (LB y RB: una «página»). */
    fun saltar(n: Int): Boolean {
        val f = filas.firstOrNull { it.clave == fila } ?: return false
        val i = indice(f.clave)
        val paso = if (f.columnas > 0) n / kotlin.math.abs(n) * f.columnas * 2 else n
        val j = (i + paso).coerceIn(0, f.cantidad - 1)
        if (j == i) return false
        enfocar(f.clave, j)
        return true
    }
}

/** Deja en [foco] las filas de la pantalla (después de componerla). */
@Composable
internal fun PonerFilas(foco: EnfoqueFilas, filas: List<FilaFoco>, inicial: String? = null) = SideEffect { foco.poner(filas, inicial) }

/**
 * La pantalla se maneja con [foco]: la cruceta mueve (con su sonido y, mantenida, a un ritmo parejo) y A elige. [extra]
 * recibe lo demás y lo que la cruceta no pudo mover.
 */
@Composable
internal fun ManejarFilas(foco: EnfoqueFilas, activa: Boolean = true, alElegir: (String, Int) -> Unit, extra: (EventoEntrada) -> Boolean = { false }) {
    var ultimo by remember { mutableLongStateOf(0L) }
    ManejarEntrada(activa) { e ->
        if (!e.baja) return@ManejarEntrada false
        when (e.boton) {
            Boton.Arriba, Boton.Abajo, Boton.Izquierda, Boton.Derecha -> {
                val ahora = relojCineMs()
                if (e.tipo == TipoEvento.Repetir && ahora - ultimo < MovimientoCine.PasoMinimoMs) return@ManejarEntrada true
                ultimo = ahora
                if (foco.mover(e.boton)) { SonidosNavegacion.mover(); true } else extra(e)
            }
            Boton.A -> {
                if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada true
                val f = foco.fila ?: return@ManejarEntrada extra(e)
                SonidosNavegacion.elegir()
                alElegir(f, foco.indice(f))
                true
            }
            Boton.LB, Boton.RB -> extra(e) || (foco.saltar(if (e.boton == Boton.LB) -5 else 5).also { if (it) SonidosNavegacion.mover() })
            else -> extra(e).also { if (it && e.boton == Boton.B && e.tipo == TipoEvento.Pulsar) SonidosNavegacion.atras() }
        }
    }
}
