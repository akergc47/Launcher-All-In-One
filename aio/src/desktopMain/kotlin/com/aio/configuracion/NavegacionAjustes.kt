package com.aio.configuracion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.cine.FilaBarra
import com.aio.cine.FilaBoton
import com.aio.cine.FilaCampo
import com.aio.cine.FilaCineAjuste
import com.aio.cine.FilaDato
import com.aio.cine.FilaElemento
import com.aio.cine.FilaInterruptor
import com.aio.cine.FilaIr
import com.aio.cine.FilaMando
import com.aio.cine.FilaMarca
import com.aio.cine.FilaOpciones
import com.aio.cine.FilaPanel
import com.aio.cine.FilaTexto
import com.aio.cine.FilaVarias
import com.aio.cine.GrupoCineAjustes
import com.aio.cine.PaginaCine
import com.aio.entrada.Boton
import com.aio.entrada.EventoEntrada
import com.aio.entrada.SostenerA
import com.aio.entrada.TipoEvento
import com.aio.ui.SonidosNavegacion

/** Un ajuste por su nombre: el apartado donde vive ([PaginaAjustes] o [PaginaCine]) y su clave (null: el primero que tenga). */
data class ClaveAjuste(val pagina: Any, val clave: String? = null)

/** Una vista previa para el panel de ayuda; recibe la opción que se está mirando (null: la que está puesta). */
typealias VistaAjuste = @Composable (opcion: Int?) -> Unit

/** Lo que tiene un apartado: sus filas por grupos y las vistas previas ([vistas] por clave; [vista]: la de los demás). */
class ContenidoPagina(
    val grupos: List<GrupoCineAjustes>,
    val vistas: Map<String, VistaAjuste> = emptyMap(),
    val vista: VistaAjuste? = null,
)

/** Lo que se dibuja en la lista, de arriba abajo. */
sealed interface ElementoLista {
    val llave: Any
    val pagina: Any

    /** «PANTALLA Y SONIDO · NOTIFICACIONES». */
    data class Titulo(override val pagina: Any, val seccion: GrupoAjustes, val nombre: String, val primera: Boolean) : ElementoLista { override val llave: Any get() = pagina to "titulo" }

    /** El nombre de un grupo dentro del apartado. */
    data class Grupo(override val pagina: Any, val nombre: String, val n: Int) : ElementoLista { override val llave: Any get() = pagina to n }

    class Fila(val clave: ClaveAjuste, val fila: FilaCineAjuste, val nota: String?) : ElementoLista {
        override val llave: Any get() = clave
        override val pagina: Any get() = clave.pagina
    }
}

/** Un panel abierto: la fila que lo abrió ([clave]) y qué tiene enfocado. [borrador]: lo escrito sin guardar. */
class PanelAbierto(val clave: String) {
    var foco by mutableStateOf<String?>(null)
    var borrador by mutableStateOf<String?>(null)
}

/** La sección, el nombre y el orden de un apartado, sea de AIO o de Cine. */
val Any.seccionDeAjustes: GrupoAjustes get() = (this as? PaginaAjustes)?.grupo ?: GrupoAjustes.Cine
val Any.nombreDeApartado: String get() = (this as? PaginaAjustes)?.nombre ?: (this as? PaginaCine)?.nombre.orEmpty()

/** Los apartados de una sección, en orden. */
fun apartadosDe(g: GrupoAjustes): List<Any> = if (g == GrupoAjustes.Cine) PaginaCine.entries else PaginaAjustes.de(g)

/**
 * Configuración: una sola lista con todos los ajustes (sin dibujar nada, así se prueba sola). Cada apartado pone sus filas
 * con [publicar] y aquí se sabe cuál está enfocada, qué paneles hay abiertos y qué hace cada botón:
 *
 * - ↑ ↓ recorren la lista; ← → cambian el valor; A activa o abre; B cierra Configuración.
 * - LB/RB saltan de sección; LT/RT, de apartado; Y abre el buscador; Vista, el índice con todos los apartados.
 * - A sostenido (o Alt con ↑ ↓) sobre una fila que se ordena la levanta: ↑ ↓ la llevan, soltar A la deja y B la regresa.
 * - X abre las demás opciones de una fila que se enciende y se ordena.
 * - Con un panel abierto, todo eso pasa dentro de él y B regresa un paso.
 *
 * Se abre por nombre ([abrir], [abrirCine]): la lista se desplaza hasta el ajuste y lo deja enfocado.
 */
class NavegacionAjustes {
    /** Las secciones que se ven (sin Música o Cine si no están en esta compilación). */
    var grupos by mutableStateOf(GrupoAjustes.entries.toList())

    private val paginas = mutableStateMapOf<Any, ContenidoPagina>()

    /** Los apartados que ya se vieron desde que se abrió Configuración: lo que cuesta calcular (tamaños, miniaturas) espera a eso. */
    private val vistos = mutableStateMapOf<Any, Boolean>()

    private var foco by mutableStateOf(ClaveAjuste(PaginaAjustes.Aspecto))
    private var ultimaPosicion = 0

    /** El ajuste al que se llegó por nombre o con el buscador: se marca un momento. */
    var resaltado by mutableStateOf<ClaveAjuste?>(null)

    /** Sube con cada salto (abrir por nombre, sección, apartado): la lista pone el título del apartado arriba. */
    var saltos by mutableIntStateOf(0)
        private set

    val paneles = mutableStateListOf<PanelAbierto>()

    /** Se pidió escribir en la caja del panel. */
    var pedirCampo by mutableIntStateOf(0)
        private set

    /** «Complementos» de Cine y lo demás que se abre fuera de Configuración (lo pone la pantalla). */
    var alIrFuera: () -> Unit = {}

    // ── La lista

    fun publicar(pagina: Any, contenido: ContenidoPagina) {
        paginas[pagina] = contenido
        acomodando?.let { m -> if (m.clave.pagina == pagina && hermanasDe(m.clave) == m.orden) acomodando = null }
    }
    fun contenido(pagina: Any): ContenidoPagina? = paginas[pagina]
    fun marcarVisto(pagina: Any) { if (vistos[pagina] != true) vistos[pagina] = true }
    fun visto(pagina: Any): Boolean = vistos[pagina] == true
    fun olvidarVistos() = vistos.clear()

    /** La lista como la dieron los apartados. */
    private val publicados: List<ElementoLista> by derivedStateOf {
        buildList {
            for (g in grupos) {
                var primera = true
                for (p in apartadosDe(g)) {
                    val c = paginas[p] ?: continue
                    val claves = HashSet<String>()
                    val conFilas = c.grupos.map { gr -> gr to gr.filas.filter { claves.add(it.clave) } }.filter { it.second.isNotEmpty() }
                    if (conFilas.isEmpty()) continue
                    add(ElementoLista.Titulo(p, g, p.nombreDeApartado, primera))
                    primera = false
                    conFilas.forEachIndexed { n, (gr, filas) ->
                        if (conFilas.size > 1 && gr.titulo.isNotBlank() && normalizar(gr.titulo) != normalizar(p.nombreDeApartado)) add(ElementoLista.Grupo(p, gr.titulo, n))
                        for (f in filas) add(ElementoLista.Fila(ClaveAjuste(p, f.clave), f, gr.nota))
                    }
                }
            }
        }
    }

    /** Lo que se ve: con una fila levantada, ya en el lugar donde caería (y las carpetas de su bloque, cerradas). */
    val elementos: List<ElementoLista> by derivedStateOf { (llevando ?: acomodando)?.let { acomodar(publicados, it) } ?: publicados }

    // ── Mover filas

    /** La fila levantada, de qué lugar salió y en cuál va, entre sus hermanas ([FilaElemento.bloque]). [mouse]: se arrastra. */
    class Llevado(val clave: ClaveAjuste, val hermanas: List<ClaveAjuste>, val mouse: Boolean) {
        val desde = hermanas.indexOf(clave)
        var hasta by mutableIntStateOf(desde)
        val orden: List<ClaveAjuste> get() = hermanas.toMutableList().apply { add(hasta.coerceIn(0, size - 1), removeAt(desde)) }
    }

    var llevando by mutableStateOf<Llevado?>(null)
        private set

    /** Lo que se acaba de soltar, mientras el apartado publica el orden nuevo (si no, la fila regresaría un instante). */
    var acomodando by mutableStateOf<Llevado?>(null)

    val sostenerA = SostenerA()

    private fun hermanasDe(c: ClaveAjuste): List<ClaveAjuste> = publicados.filterIsInstance<ElementoLista.Fila>().let { l ->
        val bloque = (l.firstOrNull { it.clave == c }?.fila as? FilaElemento)?.takeIf { it.movible }?.bloque ?: return emptyList()
        l.filter { it.pagina == c.pagina && (it.fila as? FilaElemento)?.let { f -> f.movible && f.bloque == bloque } == true }.map { it.clave }
    }

    private fun acomodar(l: List<ElementoLista>, m: Llevado): List<ElementoLista>? {
        val lugares = m.hermanas.toSet()
        val porClave = l.filterIsInstance<ElementoLista.Fila>().associateBy { it.clave }
        if (!lugares.all { it in porClave }) return null
        val orden = m.orden.iterator()
        var dentro = -1
        return buildList {
            for (e in l) {
                val f = (e as? ElementoLista.Fila)?.fila as? FilaElemento
                if (e is ElementoLista.Fila && e.clave in lugares) { dentro = f!!.nivel; add(porClave.getValue(orden.next())); continue }
                // lo que hay dentro de las carpetas de este bloque se esconde: se mueven enteras
                if (dentro >= 0 && f != null && f.nivel > dentro) continue
                dentro = -1
                add(e)
            }
        }
    }

    /** Levanta la fila [c]. false: no se puede mover. */
    fun levantar(c: ClaveAjuste, mouse: Boolean = false): Boolean {
        sostenerA.olvidar()
        acomodando = null
        val hermanas = hermanasDe(c)
        if (hermanas.size < 2) return false
        enfocar(c)
        llevando = Llevado(c, hermanas, mouse)
        return true
    }

    /** La fila levantada pasa al lugar [i] entre sus hermanas. true: cambió. */
    fun llevarA(i: Int): Boolean {
        val m = llevando ?: return false
        val h = i.coerceIn(0, m.hermanas.lastIndex)
        if (h == m.hasta) return false
        m.hasta = h
        return true
    }

    /** La deja donde está. */
    fun soltarLlevado() {
        val m = llevando ?: return
        llevando = null
        if (m.hasta == m.desde) return
        acomodando = m
        (publicados.firstOrNull { it.llave == m.clave } as? ElementoLista.Fila)?.let { (it.fila as? FilaElemento)?.alSoltar?.invoke(m.hasta) }
    }

    /** La regresa a su lugar. */
    fun cancelarLlevado() { llevando = null; sostenerA.olvidar() }

    /** ¿La fila enfocada se puede mover? */
    private fun movible(): ClaveAjuste? = enfocada?.takeIf { (it.fila as? FilaElemento)?.movible == true }?.clave

    /** A sostenido, ↑ ↓ con A sostenido o con Alt, y todo mientras hay una fila levantada. null: no es de esto. */
    private fun manejarMover(e: EventoEntrada): Boolean? {
        val dir = when (e.boton) { Boton.Arriba -> -1; Boton.Abajo -> 1; else -> 0 }
        val m = llevando
        if (m != null) {
            when {
                dir != 0 && e.baja -> if (llevarA(m.hasta + dir)) SonidosNavegacion.mover()
                e.boton == Boton.A && e.tipo == TipoEvento.Soltar -> { soltarLlevado(); SonidosNavegacion.elegir() }
                e.boton == Boton.B && e.tipo == TipoEvento.Pulsar -> { cancelarLlevado(); SonidosNavegacion.atras() }
                e.boton == Boton.Menu || e.boton == Boton.Guia -> { cancelarLlevado(); return false }
            }
            return e.tipo != TipoEvento.Soltar || e.boton == Boton.A
        }
        if (e.boton == Boton.A) {
            when (e.tipo) {
                TipoEvento.Pulsar -> sostenerA.pulsar(movible() ?: return null)
                TipoEvento.Repetir -> { if (sostenerA.esperando == null) return null; levantarSiSigue() }
                TipoEvento.Soltar -> {
                    val c = sostenerA.soltar() ?: return null
                    filas.firstOrNull { it.clave == c }?.let { enfocar(it.clave); if (elegir(it.fila)) SonidosNavegacion.elegir() }
                }
            }
            return true
        }
        if (!e.baja) return null
        val sostenida = sostenerA.esperando as? ClaveAjuste
        if (dir != 0 && sostenida != null) {
            if (levantar(sostenida) && llevarA(llevando!!.hasta + dir)) SonidosNavegacion.mover()
            return true
        }
        sostenerA.olvidar()
        if (dir != 0 && e.alt) {
            val c = movible() ?: return null
            if (levantar(c)) { if (llevarA(llevando!!.hasta + dir)) SonidosNavegacion.mover(); soltarLlevado() }
            return true
        }
        return null
    }

    /** Pasó el tiempo de sostener A (lo llama la pantalla). */
    fun levantarSiSigue() {
        val c = sostenerA.esperando as? ClaveAjuste ?: return
        if (sostenerA.cumplido() && levantar(c)) SonidosNavegacion.elegir()
    }

    /** Solo los ajustes, sin los títulos. */
    val filas: List<ElementoLista.Fila> by derivedStateOf { elementos.filterIsInstance<ElementoLista.Fila>() }

    /** Dónde está el enfoque en [filas] (-1: su apartado aún no llega). */
    val indice: Int by derivedStateOf {
        val f = filas
        val exacto = if (foco.clave != null) f.indexOfFirst { it.clave == foco } else -1
        if (exacto >= 0) return@derivedStateOf exacto
        val c = paginas[foco.pagina] ?: return@derivedStateOf -1
        val suyas = f.indices.filter { f[it].pagina == foco.pagina }
        when {
            // el ajuste ya no está (se quitó una carpeta): el que quedó en su lugar
            suyas.isNotEmpty() -> suyas[if (foco.clave == null) 0 else ultimaPosicion.coerceIn(0, suyas.lastIndex)]
            // un apartado sin ajustes propios: el siguiente que tenga
            c.grupos.all { it.filas.isEmpty() } -> {
                val orden = grupos.flatMap(::apartadosDe)
                val desde = orden.indexOf(foco.pagina)
                f.indexOfFirst { orden.indexOf(it.pagina) > desde }
            }
            else -> -1
        }
    }

    // ── Dónde estás

    /** El apartado que se está viendo cuando la lista se mueve con el dedo o la rueda (el enfoque se queda atrás). */
    var paginaALaVista by mutableStateOf<Any?>(null)

    /** El apartado que se marca en el índice y en las migas. */
    val apartado: Any get() = paginaALaVista ?: claveEnfocada.pagina

    /** El nombre del grupo en el que está lo enfocado (null: su apartado no tiene grupos, o se está viendo otro). */
    val grupoDelApartado: String? by derivedStateOf {
        if (paginaALaVista != null && paginaALaVista != claveEnfocada.pagina) return@derivedStateOf null
        val c = claveEnfocada
        var ultimo: String? = null
        for (e in elementos) {
            if (e.pagina != c.pagina) continue
            if (e is ElementoLista.Grupo) ultimo = e.nombre
            if (e is ElementoLista.Fila && e.clave == c) return@derivedStateOf ultimo
        }
        null
    }

    /** «3 de 12»: el lugar de lo enfocado entre los ajustes de su apartado. */
    val lugarEnApartado: Pair<Int, Int> by derivedStateOf {
        val suyas = filas.filter { it.pagina == apartado }
        (if (apartado == claveEnfocada.pagina) suyas.indexOfFirst { it.clave == claveEnfocada } + 1 else 0) to suyas.size
    }

    /** Un lugar del índice: un apartado o uno de sus grupos ([esGrupo]). */
    data class LugarIndice(val nombre: String, val clave: ClaveAjuste, val esGrupo: Boolean, val ajustes: Int)

    /** Lo que se puede saltar de una sección. */
    fun lugaresDe(g: GrupoAjustes): List<LugarIndice> = buildList {
        val suyos = elementos.filter { it.pagina.seccionDeAjustes == g }
        suyos.forEachIndexed { i, e ->
            when (e) {
                is ElementoLista.Titulo -> add(LugarIndice(e.nombre, ClaveAjuste(e.pagina), false, suyos.count { it is ElementoLista.Fila && it.pagina == e.pagina }))
                is ElementoLista.Grupo -> {
                    val dentro = suyos.drop(i + 1).takeWhile { it is ElementoLista.Fila }
                    (dentro.firstOrNull() as? ElementoLista.Fila)?.let { add(LugarIndice(e.nombre, it.clave, true, dentro.size)) }
                }
                is ElementoLista.Fila -> {}
            }
        }
    }

    /** El índice completo, encima de la lista (Vista, V o un clic en las migas). */
    var indiceAbierto by mutableStateOf(false)
        private set
    /** La sección que se está viendo en el índice y el lugar enfocado en ella (-1: el enfoque está en las secciones). */
    var indiceSeccion by mutableStateOf(GrupoAjustes.PantallaSonido)
        private set
    var indiceLugar by mutableIntStateOf(-1)
        private set

    fun abrirIndice() {
        paneles.clear()
        cerrarBusqueda()
        indiceSeccion = apartado.seccionDeAjustes
        // en el lugar donde ya estás: el grupo o, si no tiene, el apartado
        val l = lugaresDe(indiceSeccion)
        val suyos = l.indices.filter { l[it].clave.pagina == apartado }
        indiceLugar = suyos.firstOrNull { l[it].esGrupo && l[it].nombre == grupoDelApartado } ?: suyos.firstOrNull() ?: -1
        indiceAbierto = true
    }

    fun cerrarIndice() { indiceAbierto = false }

    fun verEnIndice(g: GrupoAjustes) { indiceSeccion = g; indiceLugar = -1 }

    /** Salta a [l] y lo resalta un momento. */
    fun irALugar(l: LugarIndice) {
        indiceAbierto = false
        saltar(l.clave)
        if (l.clave.clave != null) resaltado = l.clave
    }

    private fun manejarIndice(e: EventoEntrada): Boolean {
        val pulsar = e.tipo == TipoEvento.Pulsar
        val lugares = lugaresDe(indiceSeccion)
        fun seccion(d: Int) {
            val i = (grupos.indexOf(indiceSeccion) + d).coerceIn(0, grupos.lastIndex.coerceAtLeast(0))
            val g = grupos.getOrNull(i) ?: return
            if (g != indiceSeccion) { indiceSeccion = g; if (indiceLugar >= 0) indiceLugar = 0; SonidosNavegacion.mover() }
        }
        when (e.boton) {
            Boton.Arriba, Boton.Abajo -> {
                val d = if (e.boton == Boton.Arriba) -1 else 1
                if (indiceLugar < 0) seccion(d)
                else (indiceLugar + d).coerceIn(0, lugares.lastIndex.coerceAtLeast(0)).let { if (it != indiceLugar) { indiceLugar = it; SonidosNavegacion.mover() } }
            }
            Boton.Derecha -> if (indiceLugar < 0 && lugares.isNotEmpty()) { indiceLugar = 0; SonidosNavegacion.mover() }
            Boton.Izquierda -> if (indiceLugar >= 0) { indiceLugar = -1; SonidosNavegacion.mover() }
            Boton.LB, Boton.RB -> if (pulsar) seccion(if (e.boton == Boton.LB) -1 else 1)
            Boton.A -> if (pulsar) (lugares.getOrNull(indiceLugar.coerceAtLeast(0)))?.let { SonidosNavegacion.elegir(); irALugar(it) }
            Boton.B, Boton.Vista -> if (pulsar) { SonidosNavegacion.atras(); cerrarIndice() }
            Boton.Menu, Boton.Guia -> return false
            else -> {}
        }
        return true
    }

    /** La fila enfocada de la lista. */
    val enfocada: ElementoLista.Fila? get() = filas.getOrNull(indice)

    /** El ajuste enfocado (el pedido, si su apartado aún no llega). */
    val claveEnfocada: ClaveAjuste get() = enfocada?.clave ?: foco

    val grupo: GrupoAjustes get() = claveEnfocada.pagina.seccionDeAjustes
    /** El apartado enfocado (null si es de Cine). */
    val pagina: PaginaAjustes? get() = claveEnfocada.pagina as? PaginaAjustes
    /** El último apartado de Cine en el que estuvo el enfoque. */
    val paginaCine: PaginaCine get() = (claveEnfocada.pagina as? PaginaCine) ?: ultimaCine
    private var ultimaCine = PaginaCine.Fuentes

    fun enfocar(c: ClaveAjuste) {
        foco = c
        paginaALaVista = null
        (c.pagina as? PaginaCine)?.let { ultimaCine = it }
        val suyas = filas.filter { it.pagina == c.pagina }
        ultimaPosicion = suyas.indexOfFirst { it.clave == c }.coerceAtLeast(0)
        if (resaltado != null && resaltado != c) resaltado = null
    }

    private fun saltar(c: ClaveAjuste) { paneles.clear(); indiceAbierto = false; resaltado = null; enfocar(c); saltos++ }

    /**
     * Lleva a [p]; con [ajuste], a ese ajuste (y lo resalta un momento). [nivel] ya no cambia nada: antes decía si el enfoque
     * iba al grupo, a la página o adentro, y ahora todo está en una lista.
     */
    @Suppress("UNUSED_PARAMETER")
    fun abrir(p: PaginaAjustes, nivel: NivelAjustes = NivelAjustes.Paginas, ajuste: String? = null) {
        saltar(ClaveAjuste(p, ajuste))
        if (ajuste != null) resaltado = foco
    }

    fun abrirCine(p: PaginaCine = PaginaCine.Fuentes, ajuste: String? = null) {
        saltar(ClaveAjuste(p, ajuste))
        if (ajuste != null) resaltado = foco
    }

    /** Al principio de una sección (en Cine, el primer apartado). */
    fun irASeccion(g: GrupoAjustes) = saltar(ClaveAjuste(apartadosDe(g).first()))

    private fun moverSeccion(d: Int) {
        val i = grupos.indexOf(grupo)
        if (grupos.isEmpty()) return
        irASeccion(grupos[(i + d + grupos.size) % grupos.size])
        SonidosNavegacion.mover()
    }

    private fun moverApartado(d: Int) {
        val orden = filas.map { it.pagina }.distinct()
        if (orden.isEmpty()) return
        val i = orden.indexOf(claveEnfocada.pagina)
        // hacia atrás, primero al principio del apartado en el que está
        val alInicio = d < 0 && i >= 0 && filas.first { it.pagina == orden[i] }.clave != claveEnfocada
        saltar(ClaveAjuste(orden[if (alInicio) i else (i + d + orden.size) % orden.size]))
        SonidosNavegacion.mover()
    }

    // ── Lo que hace una fila

    /** ← → sobre [f]. [seguido]: se dejó presionado (al llegar al final no da la vuelta). true: cambió. */
    fun cambiarValor(f: FilaCineAjuste, d: Int, seguido: Boolean = false): Boolean {
        if (!f.activa) return false
        when (f) {
            is FilaInterruptor -> if (f.valor != d > 0) f.cambiar(d > 0) else return false
            is FilaElemento ->
                if (f.abierta != null) { if (f.abierta != d > 0) f.abrir?.invoke(d > 0) else return false }
                else if (f.encendido != d > 0) f.cambiar(d > 0) else return false
            is FilaOpciones -> {
                // su menú se abre con A: ← → no lo cambian sin verlo
                if (f.opciones.isEmpty() || f.desplegable) return false
                val sig = if (f.elegida < 0) 0 else f.elegida + d
                if (seguido && sig !in f.opciones.indices) return false
                val j = (sig + f.opciones.size) % f.opciones.size
                if (j == f.elegida) return false
                f.elegir(j)
            }
            is FilaBarra -> {
                val v = (f.valor + d * f.paso).coerceIn(f.minimo, f.maximo)
                if (v == f.valor) return false
                f.cambiar(v)
            }
            else -> return false
        }
        return true
    }

    /** A (o un clic) sobre [f]. true: hizo algo. */
    fun elegir(f: FilaCineAjuste): Boolean {
        if (!f.activa) return false
        when (f) {
            is FilaInterruptor -> f.cambiar(!f.valor)
            is FilaBarra -> f.cambiar(if (f.valor + f.paso > f.maximo) f.minimo else f.valor + f.paso)
            is FilaBoton -> if (f.confirmar != null) abrirPanel(f.clave) else f.hacer()
            is FilaMarca -> f.alternar()
            is FilaMando -> f.hacer?.invoke() ?: return false
            is FilaCampo -> pedirCampo++
            is FilaIr -> alIrFuera()
            is FilaDato -> return false
            is FilaElemento -> f.cambiar(!f.encendido)
            is FilaOpciones, is FilaVarias, is FilaTexto, is FilaPanel -> abrirPanel(f.clave)
        }
        return true
    }

    // ── Paneles

    /** Abre el panel de la fila [clave] (de la lista o del panel de arriba). Sin [clave], el del ajuste enfocado. */
    fun abrirPanel(clave: String? = null) {
        val c = clave ?: foco.clave ?: enfocada?.clave?.clave ?: return
        paneles += PanelAbierto(c)
    }

    fun cerrarPanel() { if (paneles.isNotEmpty()) paneles.removeAt(paneles.lastIndex) }

    /** Dónde está en la ventana la fila enfocada que abre un menú desplegable. */
    var anclaDesplegable by mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)

    /** El panel de arriba es la lista de una fila «desplegable»: se dibuja junto a ella. Solo desde la lista (no dentro de otro panel). */
    val desplegable: FilaOpciones? get() = if (paneles.size == 1) (filaDePanel(0) as? FilaOpciones)?.takeIf { it.desplegable } else null

    /** La fila del panel número [n] (null: ya no existe) y sus filas. */
    fun filaDePanel(n: Int): FilaCineAjuste? {
        var f: FilaCineAjuste? = null
        for (i in 0..n) {
            val clave = paneles.getOrNull(i)?.clave ?: return null
            f = if (i == 0) filas.firstOrNull { it.clave.pagina == claveEnfocada.pagina && it.clave.clave == clave }?.fila
            else gruposDePanel(f ?: return null, i - 1).firstNotNullOfOrNull { g -> g.filas.firstOrNull { it.clave == clave } }
        }
        return f
    }

    private fun gruposDePanel(f: FilaCineAjuste, n: Int): List<GrupoCineAjustes> = contenidoDePanel(f, this, paneles[n])

    /** Lo que muestra el panel de arriba. Vacío si no hay o si su fila ya no existe. */
    fun gruposDelPanel(): List<GrupoCineAjustes> {
        val n = paneles.lastIndex
        return gruposDePanel(filaDePanel(n) ?: return emptyList(), n)
    }

    /** La fila enfocada del panel de arriba: la elegida de una lista o la primera, mientras no se mueva. */
    fun focoDelPanel(grupos: List<GrupoCineAjustes> = gruposDelPanel()): FilaCineAjuste? {
        val todas = grupos.flatMap { it.filas }
        val k = paneles.lastOrNull()?.foco
        return todas.firstOrNull { it.clave == k } ?: todas.firstOrNull { it is FilaMarca && it.unica && it.marcada } ?: todas.firstOrNull()
    }

    private fun manejarPanel(e: EventoEntrada): Boolean {
        val panel = paneles.last()
        val pulsar = e.tipo == TipoEvento.Pulsar
        val grupos = gruposDelPanel()
        val todas = grupos.flatMap { it.filas }
        val f = focoDelPanel(grupos)
        if (todas.isEmpty()) { if (pulsar && (e.boton == Boton.B || e.boton == Boton.A)) { cerrarPanel(); SonidosNavegacion.atras() }; return e.boton !in setOf(Boton.Menu, Boton.Guia) }
        when (e.boton) {
            Boton.Arriba, Boton.Abajo -> {
                val i = todas.indexOf(f)
                val j = (i + if (e.boton == Boton.Arriba) -1 else 1).coerceIn(0, todas.lastIndex)
                if (j != i) { panel.foco = todas[j].clave; SonidosNavegacion.mover() }
            }
            Boton.Izquierda, Boton.Derecha -> if (f != null) { panel.foco = f.clave; if (cambiarValor(f, if (e.boton == Boton.Izquierda) -1 else 1, !pulsar)) SonidosNavegacion.mover() }
            Boton.A -> if (pulsar && f != null) { panel.foco = f.clave; if (elegir(f)) SonidosNavegacion.elegir() }
            Boton.B -> if (pulsar) { cerrarPanel(); SonidosNavegacion.atras() }
            Boton.Menu, Boton.Guia -> return false
            else -> {}
        }
        return true
    }

    // ── Buscador
    var buscando by mutableStateOf(false)
        private set
    var consulta by mutableStateOf("")
    /** El resultado enfocado (-1: la caja de texto). */
    var resultado by mutableIntStateOf(-1)
    /** Se pidió escribir en la caja (la pantalla le da el foco y, con control, abre el teclado). */
    var pedirEscribir by mutableIntStateOf(0)
        private set

    /** Lo que encuentra el buscador con lo escrito. */
    val resultados: List<ResultadoBusqueda> by derivedStateOf { if (buscando) buscarAjustes(consulta, filas) else emptyList() }

    fun abrirBusqueda() {
        paneles.clear()
        indiceAbierto = false
        buscando = true
        resultado = -1
        pedirEscribir++
    }

    fun escribir() { pedirEscribir++ }

    fun cerrarBusqueda() {
        buscando = false
        consulta = ""
        resultado = -1
    }

    /** Lleva al resultado: la lista se desplaza hasta él y queda enfocado y resaltado un momento. */
    fun ir(r: ResultadoBusqueda) {
        cerrarBusqueda()
        saltar(r.clave)
        if (r.clave.clave != null) resaltado = r.clave
    }

    /** Un botón con Configuración abierta. [cerrar]: sale de Configuración. true: se usó. */
    fun manejar(e: EventoEntrada, cerrar: () -> Unit): Boolean {
        if (!buscando && !indiceAbierto && paneles.isEmpty()) manejarMover(e)?.let { return it }
        if (e.tipo == TipoEvento.Soltar) return false
        if (indiceAbierto) return manejarIndice(e)
        if (buscando) return manejarBusqueda(e)
        if (paneles.isNotEmpty()) return manejarPanel(e)
        val pulsar = e.tipo == TipoEvento.Pulsar
        when (e.boton) {
            Boton.Arriba, Boton.Abajo -> {
                val i = indice
                val j = (i + if (e.boton == Boton.Arriba) -1 else 1).coerceIn(0, filas.lastIndex.coerceAtLeast(0))
                if (i >= 0 && j != i) { enfocar(filas[j].clave); SonidosNavegacion.mover() }
            }
            Boton.Izquierda, Boton.Derecha -> enfocada?.let { if (cambiarValor(it.fila, if (e.boton == Boton.Izquierda) -1 else 1, !pulsar)) SonidosNavegacion.mover() }
            Boton.A -> if (pulsar) enfocada?.let { enfocar(it.clave); if (elegir(it.fila)) SonidosNavegacion.elegir() }
            Boton.B -> if (pulsar) { SonidosNavegacion.atras(); cerrar() }
            Boton.LB, Boton.RB -> if (pulsar) moverSeccion(if (e.boton == Boton.LB) -1 else 1)
            Boton.LT, Boton.RT -> if (pulsar) moverApartado(if (e.boton == Boton.LT) -1 else 1)
            Boton.Y -> if (pulsar) abrirBusqueda()
            Boton.Vista -> if (pulsar) { abrirIndice(); SonidosNavegacion.elegir() }
            Boton.X -> {
                val f = enfocada?.fila as? FilaElemento
                if (f?.conOpciones != true) return false
                if (pulsar) { abrirPanel(f.clave); SonidosNavegacion.elegir() }
            }
            else -> return false
        }
        return true
    }

    private fun manejarBusqueda(e: EventoEntrada): Boolean {
        val pulsar = e.tipo == TipoEvento.Pulsar
        val lista = resultados
        when (e.boton) {
            Boton.Abajo -> if (resultado < lista.lastIndex) { resultado++; SonidosNavegacion.mover() }
            Boton.Arriba -> if (resultado >= 0) { resultado--; SonidosNavegacion.mover() }
            Boton.A -> if (pulsar) {
                val r = lista.getOrNull(resultado)
                if (r != null) { SonidosNavegacion.elegir(); ir(r) } else pedirEscribir++
            }
            Boton.B -> if (pulsar) { SonidosNavegacion.atras(); cerrarBusqueda() }
            Boton.Y -> if (pulsar) pedirEscribir++
            else -> {}
        }
        // con el buscador abierto nada más se mueve (tampoco LT/RT ni LB/RB)
        return true
    }
}
