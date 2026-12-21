package com.aio.configuracion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.cine.PaginaCine
import com.aio.entrada.Boton
import com.aio.entrada.EventoEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.ui.SonidosNavegacion

/**
 * Dónde está Configuración y cómo se mueve con el control y el teclado (sin dibujar nada, así se prueba sola):
 *
 * - Barra de grupos: ↑↓ cambian de grupo (se ve al momento), A o → entran a la lista, B cierra Configuración.
 * - Lista de páginas: ↑↓ cambian de página, A o → entran a la página, B o ← vuelven a la barra.
 * - Página: la cruceta recorre sus controles, A elige, B (o ← sin nada a la izquierda) vuelve a la lista.
 * - En todas: LT/RT grupo anterior/siguiente; Y abre el buscador. LB/RB no hacen nada (no cambian nada por accidente).
 */
class NavegacionAjustes {
    var grupo by mutableStateOf(GrupoAjustes.PantallaSonido)
        private set
    /** La página abierta (si el grupo no es Cine). */
    var pagina by mutableStateOf(PaginaAjustes.Aspecto)
        private set
    /** La página abierta de Cine. */
    var paginaCine by mutableStateOf(PaginaCine.SesentaFps)
        private set
    var nivel by mutableStateOf(NivelAjustes.Grupos)

    /** Los controles de la página (la cruceta los recorre en el nivel Página). */
    val mapa = MapaEnfoque()

    /** El servicio que sale abierto en «Claves de servicios» (al llegar desde «Conectar» o el buscador). */
    var claveAbierta by mutableStateOf<ServicioClave?>(null)

    // ── Buscador
    var buscando by mutableStateOf(false)
        private set
    var consulta by mutableStateOf("")
    /** El resultado enfocado (-1: la caja de texto). */
    var resultado by mutableIntStateOf(-1)
    /** Se pidió escribir en la caja (la pantalla le da el foco y, con control, abre el teclado). */
    var pedirEscribir by mutableIntStateOf(0)
        private set

    /** El nombre de la página abierta. */
    val nombrePagina: String get() = if (grupo == GrupoAjustes.Cine) paginaCine.nombre else pagina.nombre

    /** Abre [p] en [nivel]; con [ajuste], la página abre con ese control enfocado y resaltado un momento. */
    fun abrir(p: PaginaAjustes, nivel: NivelAjustes = NivelAjustes.Paginas, ajuste: String? = null) {
        grupo = p.grupo
        pagina = p
        cambiarPagina()
        this.nivel = if (ajuste != null) NivelAjustes.Pagina else nivel
        if (ajuste != null) { mapa.enfocado = ajuste; mapa.resaltado = ajuste }
    }

    fun abrirCine(p: PaginaCine = PaginaCine.SesentaFps, nivel: NivelAjustes = NivelAjustes.Paginas) {
        grupo = GrupoAjustes.Cine
        paginaCine = p
        cambiarPagina()
        this.nivel = nivel
    }

    /** Pasa a [g] con su primera página (en Cine, la que estaba). */
    fun elegirGrupo(g: GrupoAjustes) {
        if (g == grupo) return
        grupo = g
        if (g != GrupoAjustes.Cine) pagina = PaginaAjustes.de(g).first()
        cambiarPagina()
    }

    fun elegirPagina(p: PaginaAjustes) { if (p != pagina || grupo != p.grupo) { grupo = p.grupo; pagina = p; cambiarPagina() } }
    fun elegirPaginaCine(p: PaginaCine) { if (p != paginaCine || grupo != GrupoAjustes.Cine) { grupo = GrupoAjustes.Cine; paginaCine = p; cambiarPagina() } }

    private fun cambiarPagina() {
        mapa.enfocado = null
        mapa.resaltado = null
        if (pagina != PaginaAjustes.Claves) claveAbierta = null
    }

    /** Las páginas del grupo abierto, en orden. */
    private fun clavesLista(): List<Any> =
        if (grupo == GrupoAjustes.Cine) PaginaCine.entries else PaginaAjustes.de(grupo)

    private fun moverLista(d: Int): Boolean {
        val l = clavesLista()
        val i = l.indexOf(if (grupo == GrupoAjustes.Cine) paginaCine else pagina)
        val j = (i + d).coerceIn(0, l.lastIndex)
        if (j == i) return false
        when (val p = l[j]) {
            is PaginaCine -> elegirPaginaCine(p)
            is PaginaAjustes -> elegirPagina(p)
        }
        return true
    }

    private fun moverGrupo(d: Int, grupos: List<GrupoAjustes>, vuelta: Boolean): Boolean {
        val i = grupos.indexOf(grupo).coerceAtLeast(0)
        val j = if (vuelta) (i + d + grupos.size) % grupos.size else (i + d).coerceIn(0, grupos.lastIndex)
        if (j == i) return false
        elegirGrupo(grupos[j])
        return true
    }

    /** Entra a la página: enfoca su primer control. false: la página no tiene nada que elegir. */
    fun entrarAPagina(): Boolean {
        if (mapa.enfocado == null && !mapa.enfocarPrimero()) return false
        nivel = NivelAjustes.Pagina
        return true
    }

    // ── Buscador

    fun abrirBusqueda() {
        buscando = true
        resultado = -1
        pedirEscribir++
    }

    fun cerrarBusqueda() {
        buscando = false
        consulta = ""
        resultado = -1
    }

    /** Lleva al resultado: su grupo, su página y, si es un ajuste, el enfoque en él (resaltado un momento). */
    fun ir(r: ResultadoBusqueda) {
        val aj = r.ajuste
        cerrarBusqueda()
        val cine = aj.cine
        val pag = aj.pagina
        when {
            cine != null -> abrirCine(cine)
            pag != null -> {
                abrir(pag, ajuste = aj.clave)
                if (aj.servicio != null) claveAbierta = aj.servicio
            }
        }
    }

    /**
     * Un botón con Configuración abierta. [grupos]: los que se ven; [resultados]: los del buscador; [cerrar]: sale de
     * Configuración. true: se usó.
     */
    fun manejar(e: EventoEntrada, grupos: List<GrupoAjustes>, resultados: List<ResultadoBusqueda>, cerrar: () -> Unit): Boolean {
        if (e.tipo == TipoEvento.Soltar) return false
        val pulsar = e.tipo == TipoEvento.Pulsar
        if (grupo !in grupos && grupos.isNotEmpty()) elegirGrupo(grupos.first())
        if (buscando) return manejarBusqueda(e, resultados)
        when (e.boton) {
            Boton.LT, Boton.RT -> {
                if (pulsar && moverGrupo(if (e.boton == Boton.LT) -1 else 1, grupos, vuelta = true)) {
                    if (nivel == NivelAjustes.Pagina) nivel = NivelAjustes.Paginas
                    SonidosNavegacion.mover()
                }
                return true
            }
            // LB/RB: nada (que un toque por accidente no cambie de grupo ni de página)
            Boton.LB, Boton.RB -> return true
            Boton.Y -> { if (pulsar) abrirBusqueda(); return true }
            else -> {}
        }
        return when (nivel) {
            NivelAjustes.Grupos -> when (e.boton) {
                Boton.Arriba, Boton.Abajo -> { if (moverGrupo(if (e.boton == Boton.Arriba) -1 else 1, grupos, vuelta = false)) SonidosNavegacion.mover(); true }
                Boton.A, Boton.Derecha -> { if (pulsar) { nivel = NivelAjustes.Paginas; SonidosNavegacion.elegir() }; true }
                Boton.B -> { if (pulsar) { SonidosNavegacion.atras(); cerrar() }; true }
                else -> false
            }
            NivelAjustes.Paginas -> when (e.boton) {
                Boton.Arriba, Boton.Abajo -> { if (moverLista(if (e.boton == Boton.Arriba) -1 else 1)) SonidosNavegacion.mover(); true }
                Boton.A, Boton.Derecha -> { if (pulsar && entrarAPagina()) SonidosNavegacion.elegir(); true }
                Boton.B, Boton.Izquierda -> { if (pulsar) { nivel = NivelAjustes.Grupos; SonidosNavegacion.atras() }; true }
                else -> false
            }
            NivelAjustes.Pagina -> when (e.boton) {
                Boton.Arriba, Boton.Abajo, Boton.Izquierda, Boton.Derecha -> {
                    if (mapa.enfocado == null) { if (mapa.enfocarPrimero()) SonidosNavegacion.mover() }
                    else if (mapa.mover(e.boton)) SonidosNavegacion.mover()
                    // ← sin nada a la izquierda: de vuelta a la lista de páginas
                    else if (e.boton == Boton.Izquierda && pulsar) salirDePagina()
                    true
                }
                Boton.A -> { if (pulsar && mapa.elegir()) SonidosNavegacion.elegir(); true }
                Boton.B -> { if (pulsar) salirDePagina(); true }
                else -> false
            }
        }
    }

    private fun salirDePagina() {
        nivel = NivelAjustes.Paginas
        mapa.enfocado = null
        mapa.resaltado = null
        SonidosNavegacion.atras()
    }

    private fun manejarBusqueda(e: EventoEntrada, resultados: List<ResultadoBusqueda>): Boolean {
        val pulsar = e.tipo == TipoEvento.Pulsar
        when (e.boton) {
            Boton.Abajo -> if (resultado < resultados.lastIndex) { resultado++; SonidosNavegacion.mover() }
            Boton.Arriba -> if (resultado >= 0) { resultado--; SonidosNavegacion.mover() }
            Boton.A -> if (pulsar) {
                val r = resultados.getOrNull(resultado)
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
