@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.app

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Density
import com.aio.cine.EstadoCine
import com.aio.cine.PaginaCine
import com.aio.cine.PantallaCine
import com.aio.cine.PestanaCine
import com.aio.configuracion.GrupoAjustes
import com.aio.configuracion.PaginaAjustes
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MotorMusicaMuestra
import com.aio.datos.MuestraCine
import com.aio.entrada.Despachador
import com.aio.inicio.ZonaCarrusel
import com.aio.juegos.EdicionAgregar
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.OrigenFicha
import com.aio.juegos.PestanaJuegos
import com.aio.musica.DestinoMusica
import com.aio.musica.EstadoMusica
import com.aio.musica.EstiloMusica
import com.aio.prueba.enHiloUi
import com.aio.shell.CentroLeyendas
import com.aio.shell.MarcaLeyendas
import com.aio.shell.MargenLeyendas
import com.aio.shell.Seccion
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import androidx.compose.runtime.CompositionLocalProvider
import com.aio.ui.SonidosNavegacion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Toda AIO sin control, pantalla por pantalla: las flechas mueven el enfoque y con Esc siempre se sale, aunque el foco de
 * Compose se haya perdido (lo que se tocó con el mouse ya no está) o lo tenga otra cosa. Falla si una pantalla nueva no
 * recibe teclas o no tiene salida.
 */
class TecladoEnTodaLaAppTest {
    private companion object {
        /** La ventana a la mitad (AIO se escala sola): lo mismo, con la cuarta parte de lo que hay que dibujar. */
        const val Escala = 0.5f
    }

    private class Prueba(
        val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val juegos: EstadoJuegos, val cine: EstadoCine, val motorCine: MotorCineMuestra,
        val musica: MotorMusicaMuestra, val estadoMusica: EstadoMusica, val motores: MotoresJuegos, val registro: RegistroMedidas, val focos: () -> FocusManager,
    ) {
        var t = 0L
        val vistas = mutableListOf<String>()

        fun cuadros(n: Int = 3) = repeat(n) { t += 16_666_667L; e.render(t).close() }
        fun tecla(k: Key) {
            e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown)); e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp)); cuadros()
        }
        /** Un clic en ([xd], [yd]) del diseño (1440 × 810). */
        fun clic(xd: Float, yd: Float) {
            val x = xd * Escala; val y = yd * Escala
            e.sendPointerEvent(PointerEventType.Move, Offset(x, y)); cuadros(1)
            e.sendPointerEvent(PointerEventType.Press, Offset(x, y), button = PointerButton.Primary)
            e.sendPointerEvent(PointerEventType.Release, Offset(x, y), button = PointerButton.Primary)
            cuadros()
        }

        /** Cuántas veces se movió el enfoque con las cuatro flechas (cada movimiento pide su sonido). */
        fun movimientos(): Int {
            var n = 0
            for (k in listOf(Key.DirectionDown, Key.DirectionRight, Key.DirectionUp, Key.DirectionLeft, Key.DirectionDown)) {
                val antes = SonidosNavegacion.pedidos
                tecla(k)
                if (SonidosNavegacion.pedidos > antes) n++
                if (estado.deslizando) cuadros(40)
            }
            return n
        }

        /** Esc hasta salir a la raíz (donde abre el menú lateral). */
        fun salirConEsc(pantalla: String) {
            repeat(14) { if (!estado.menuPrincipal) tecla(Key.Escape) }
            assertTrue(estado.menuPrincipal, "$pantalla: con Esc no se llega al menú lateral (sección ${estado.seccion}, encima ${estado.encima}, Cine ${cine.arriba})")
            tecla(Key.Escape)
            assertFalse(estado.menuPrincipal, "$pantalla: Esc cierra el menú lateral")
        }

        /** Todo de vuelta al Inicio. */
        fun limpiar() {
            estado.menuPrincipal = false; estado.encima = Encima.Nada; estado.asistente = false
            estado.carrusel.panelAbierto = false; estado.carrusel.zona = ZonaCarrusel.Juegos; estado.ajustes.cerrarBusqueda()
            juegos.ficha = null; juegos.descarga = null; juegos.fuentesDe = null; juegos.descubrir.volverAPrincipal(); juegos.descubrir.deslizando = false; juegos.agregar = null; juegos.lossless = false; juegos.biblioteca.panelAbierto = false
            while (cine.volver()) Unit
            estadoMusica.irA(DestinoMusica.Inicio); while (estadoMusica.volver()) Unit; estadoMusica.cerrarMini()
            estado.seccion = Seccion.Inicio
            cuadros()
        }

        /**
         * Las indicaciones de botones, en el mismo lugar en todas las pantallas: abajo a la derecha. También las de lo que quede
         * detrás (un panel, el menú lateral): así ninguna se asoma en otra parte. Y siempre está la del menú de inicio.
         */
        fun leyendasEnSuLugar(pantalla: String) {
            val l = registro.todas().filter { it.tipo == "caja" && it.valor == MarcaLeyendas && it.ancho > 1f }
            assertTrue(l.isNotEmpty(), "$pantalla: sin indicaciones de botones")
            for (m in l) {
                assertEquals((1440 - MargenLeyendas.value) * Escala, m.x + m.ancho, 1.5f, "$pantalla: dónde terminan")
                assertEquals((810 - CentroLeyendas.value) * Escala, m.y + m.alto / 2, 1.5f, "$pantalla: a qué altura van")
                assertTrue(m.x >= 0, "$pantalla: se salen por la izquierda")
            }
            val textos = registro.todas().filter { it.tipo == "txt" && kotlin.math.abs(it.y + it.alto / 2 - (810 - CentroLeyendas.value) * Escala) < 8 && it.x > 1440 * Escala * 0.3f }.map { it.valor }
            // el teclado en pantalla tapa todo: ahí el menú no abre
            assertTrue(d.escribiendo || textos.any { it.contains("Menú inicio") || it == "Cerrar menú" }, "$pantalla: falta el menú de inicio en $textos")
            vistas += pantalla
        }

        fun revisar(pantalla: String, conMovimiento: Boolean = true, abrir: Prueba.() -> Unit) {
            limpiar(); abrir(); cuadros(6)
            leyendasEnSuLugar(pantalla)
            // 1: se llegó con el teclado. 2: nadie tiene el foco (lo tocado con el mouse se quitó). 3: lo tiene otro control
            for (como in listOf("tal cual", "sin foco", "con el foco en otro control")) {
                limpiar()
                abrir()
                cuadros(4)
                when (como) {
                    "sin foco" -> focos().clearFocus(force = true)
                    "con el foco en otro control" -> if (!d.escribiendo) { focos().moveFocus(FocusDirection.Next); if (d.escribiendo) focos().clearFocus(force = true) }
                }
                cuadros(2)
                if (conMovimiento) assertTrue(movimientos() > 0, "$pantalla ($como): las flechas no mueven nada")
                salirConEsc("$pantalla ($como)")
            }
        }
    }

    private fun probar(estilo: EstiloMusica = EstiloMusica.Tarjetas, conJuegos: Boolean = false, cuerpo: Prueba.() -> Unit): Unit = enHiloUi {
        val motores = MotoresJuegos.crear(false)
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores }
        val juegos = EstadoJuegos(); val cine = EstadoCine(); val motorCine = MotorCineMuestra()
        val musica = MotorMusicaMuestra().apply { cambiarAjustes { it.copy(estilo = estilo) } }
        val estadoMusica = EstadoMusica(); val d = Despachador()
        var focos: FocusManager? = null
        val registro = RegistroMedidas()
        val e = ImageComposeScene((1440 * Escala).toInt(), (810 * Escala).toInt(), Density(1f)) {
            focos = LocalFocusManager.current
            CompositionLocalProvider(LocalRegistroMedidas provides registro) { AppAio(
                cine = motorCine, abrirEnlace = {}, estado = estado, juegos = juegos, estadoCine = cine, musica = musica, estadoMusica = estadoMusica, despachador = d,
            ) }
        }
        try {
            Prueba(e, d, estado, juegos, cine, motorCine, musica, estadoMusica, motores, registro) { focos!! }.run {
                cuadros()
                if (conJuegos) {
                    var i = 0
                    while (!motores.biblioteca.cargado && i++ < 200) { Thread.sleep(10); cuadros(1) }
                    for (n in 1..12) motores.biblioteca.agregar("Juego de prueba $n", java.nio.file.Path.of("/tmp/aio-juego-$n.exe"), esJuego = true)
                    cuadros(4)
                }
                cuerpo()
            }
            Unit
        } finally { e.close(); System.gc() }
    }

    // ───────────── Pantalla por pantalla

    @Test fun inicioYMenus() = probar(conJuegos = true) {
        revisar("Inicio") {}
        revisar("Inicio, botones del juego") { tecla(Key.DirectionDown) }
        revisar("Inicio, panel de filtros") { tecla(Key.F) }
        revisar("Menú lateral") { estado.abrirMenuLateral() }
        revisar("Mini reproductor") { estadoMusica.abrirMini(true) }
        revisar("Mini reproductor, cola") { estadoMusica.abrirMini(true); estadoMusica.miniCola = true }
        revisar("Animación al iniciar un juego") { estado.encima = Encima.AnimacionInicio }
    }

    @Test fun juegos() = probar(conJuegos = true) {
        for (p in listOf(PestanaJuegos.Biblioteca, PestanaJuegos.Descubrir, PestanaJuegos.Descargas, PestanaJuegos.Estadisticas))
            revisar("Juegos › $p") { estado.seccion = Seccion.Juegos; juegos.pestana = p }
        revisar("Juegos › Biblioteca, filtros") { estado.seccion = Seccion.Juegos; juegos.pestana = PestanaJuegos.Biblioteca; cuadros(); tecla(Key.F) }
        revisar("Juegos › Biblioteca, buscando") { estado.seccion = Seccion.Juegos; juegos.pestana = PestanaJuegos.Biblioteca; juegos.pedirBusqueda = true; cuadros(); tecla(Key.Enter) }
        // Y: «Ver más», ya escribiendo (después de su animación)
        revisar("Juegos › Descubrir, Ver más") { estado.seccion = Seccion.Juegos; juegos.pestana = PestanaJuegos.Descubrir; cuadros(); tecla(Key.F); cuadros(40) }
        revisar("Juegos › Descargas, buscando") { estado.seccion = Seccion.Juegos; juegos.pestana = PestanaJuegos.Descargas; cuadros(); tecla(Key.F) }
        revisar("Juegos › Agregar") { estado.seccion = Seccion.Juegos; juegos.agregar = EdicionAgregar({ "" }, enLinea = false); juegos.pestana = PestanaJuegos.Agregar }
        val ids = motores.biblioteca.juegos.map { it.id }
        revisar("Página de un juego") { estado.seccion = Seccion.Juegos; juegos.abrirFicha(ids[1], ids, OrigenFicha.Biblioteca) }
        fun ficha() { estado.seccion = Seccion.Juegos; juegos.abrirFicha(ids[1], ids, OrigenFicha.Biblioteca); cuadros(6) }
        fun boton(n: Int) { ficha(); repeat(n) { tecla(Key.DirectionRight) }; tecla(Key.Enter); cuadros(4) }
        fun opcion(n: Int) { ficha(); tecla(Key.X); repeat(n) { tecla(Key.DirectionDown) }; tecla(Key.Enter); cuadros(4) }
        revisar("Página de un juego › Banda sonora", conMovimiento = false) { boton(1); assertTrue(d.aparato == com.aio.entrada.Aparato.Teclado) }
        revisar("Página de un juego › Archivos locales") { boton(2) }
        revisar("Página de un juego › Cambiar portada", conMovimiento = false) { boton(3) }
        revisar("Página de un juego › Opciones") { boton(4) }
        revisar("Página de un juego › Similares", conMovimiento = false) { opcion(2) }
        revisar("Página de un juego › Partidas") { opcion(3) }
        revisar("Página de un juego › Editar datos") { opcion(4) }
        revisar("Página de un juego › Editar datos, escribiendo") { opcion(4); tecla(Key.Enter); tecla(Key.Escape) }
        revisar("Página de un juego desde el Inicio") { juegos.abrirFicha(ids[0], ids, OrigenFicha.Carrusel) }
    }

    @Test fun cine() = probar {
        for (p in PestanaCine.entries) revisar("Cine › $p") { estado.seccion = Seccion.Cine; cine.pestana = p }
        val pantallas = listOf(
            PantallaCine.Ficha("series", MuestraCine.tlou.id, MuestraCine.tlou), PantallaCine.Ficha("movie", MuestraCine.dune.id, MuestraCine.dune),
            PantallaCine.Persona(MuestraCine.ficha.reparto.first()), PantallaCine.Compania(MuestraCine.ficha.productoras.first()),
            PantallaCine.Sugerencias, PantallaCine.Colecciones, PantallaCine.Descargas, PantallaCine.Complementos, PantallaCine.Fuentes(1),
        )
        // (el motor de muestra no trae sugerencias: esa página solo tiene su mensaje)
        for (x in pantallas) revisar("Cine › $x", conMovimiento = x != PantallaCine.Sugerencias) { estado.seccion = Seccion.Cine; cine.abrir(x) }
        revisar("Cine › menú de un título") { estado.seccion = Seccion.Cine; cine.pestana = PestanaCine.Inicio; cuadros(); tecla(Key.DirectionDown); tecla(Key.X) }
        revisar("Cine › Buscar, escribiendo") { estado.seccion = Seccion.Cine; cine.pestana = PestanaCine.Buscar; cuadros(); tecla(Key.F) }
    }

    @Test fun musicaTarjetas() = probar(EstiloMusica.Tarjetas) { musica(EstiloMusica.Tarjetas) }
    @Test fun musicaBarra() = probar(EstiloMusica.Barra) { musica(EstiloMusica.Barra) }

    private fun Prueba.musica(estilo: EstiloMusica) {
        for (x in DestinoMusica.entries) revisar("Música $estilo › $x") { estado.seccion = Seccion.Musica; estadoMusica.irA(x) }
        revisar("Música $estilo › Buscar, escribiendo") { estado.seccion = Seccion.Musica; cuadros(); tecla(Key.F) }
        revisar("Música $estilo › Reproduciendo") { estado.seccion = Seccion.Musica; estadoMusica.abrirReproduciendo() }
        revisar("Música $estilo › Cola") { estado.seccion = Seccion.Musica; estadoMusica.abrirReproduciendo(conCola = true) }
        revisar("Música $estilo › Crear") { estado.seccion = Seccion.Musica; estadoMusica.menuCrear = true }
        revisar("Música $estilo › Importar") { estado.seccion = Seccion.Musica; estadoMusica.importar = "" }
    }

    @Test fun configuracion() = probar(conJuegos = true) {
        // llegando a cada sección, a cada apartado y con el panel de lo que abre uno
        for (g in GrupoAjustes.entries) revisar("Configuración › ${g.nombre}") { estado.abrirConfiguracion(g) }
        for (p in PaginaAjustes.entries) revisar("Configuración › ${p.nombre}") { estado.abrirConfiguracion(p) }
        for (p in PaginaCine.entries) revisar("Configuración › Cine › ${p.nombre}") { estado.abrirConfiguracionCine(p) }
        revisar("Configuración, panel de una lista") { estado.abrirConfiguracion(PaginaAjustes.Aspecto, ajuste = "color"); cuadros(); tecla(Key.Enter); assertTrue(estado.ajustes.paneles.isNotEmpty()) }
        revisar("Configuración, panel de una clave") { estado.abrirConfiguracion(PaginaAjustes.Claves, ajuste = "clave:TorBox"); estado.ajustes.abrirPanel() }
        revisar("Configuración, escribiendo en un panel") { estado.abrirConfiguracion(PaginaAjustes.Claves, ajuste = "clave:TorBox"); estado.ajustes.abrirPanel(); cuadros(); tecla(Key.Enter); tecla(Key.Escape) }
        revisar("Configuración, buscador") { estado.abrirConfiguracion(PaginaAjustes.Aspecto); cuadros(); tecla(Key.F); estado.ajustes.consulta = "volumen" }
    }

    // ───────────── Lo que se rompía

    @Test fun abrirUnaPeliculaConElMouseNoTrabaElTeclado() = probar {
        estado.seccion = Seccion.Cine
        cine.pestana = PestanaCine.Biblioteca
        cuadros(6)
        // un clic enfoca el título y otro lo abre: la portada tocada (que tenía el foco) desaparece
        cine.enfoque(PestanaCine.Biblioteca).let { f -> f.enfocar("biblioteca", 0) }
        cuadros(6)
        val punto = (200..760 step 40).firstNotNullOfOrNull { y -> clic(180f, y.toFloat()); if (cine.arriba is PantallaCine.Ficha) y else null }
        assertNotNull(punto, "no se abrió ninguna ficha con el mouse")
        assertTrue(movimientos() > 0, "en la ficha abierta con el mouse las flechas se mueven")
        tecla(Key.Escape)
        repeat(3) { if (cine.arriba != null) tecla(Key.Escape) }
        assertNull(cine.arriba, "y Esc regresa")
    }

    @Test fun enterEligeLoEnfocadoYNoLoQueSeTocoConElMouse() = probar {
        // un clic en «≡ Menú inicio» le da el foco de Compose a ese texto; Enter no debe volver a tocarlo
        val menu = registro.todas().first { it.tipo == "txt" && it.valor == "Menú inicio" }
        clic((menu.x + menu.ancho / 2) / Escala, (menu.y + menu.alto / 2) / Escala)
        assertTrue(estado.menuPrincipal)
        tecla(Key.Escape)
        assertFalse(estado.menuPrincipal)
        tecla(Key.DirectionDown); tecla(Key.DirectionLeft)
        assertEquals(ZonaCarrusel.Acciones, estado.carrusel.zona)
        tecla(Key.Enter)
        assertFalse(estado.menuPrincipal, "Enter no vuelve a tocar «Menú»")
        assertTrue(estado.carrusel.panelAbierto, "usa el botón enfocado (el filtro)")
    }

    @Test fun deUnaCajaDeTextoSeSaleConEscYConFlechasYLaTeclaQueLaAbrioSirveOtraVez() = probar {
        estado.seccion = Seccion.Musica
        cuadros()
        repeat(2) { vez ->
            tecla(Key.F)
            assertTrue(d.escribiendo, "F abre Buscar para escribir (vez ${vez + 1})")
            tecla(Key.Escape)
            assertFalse(d.escribiendo, "Esc suelta la caja")
            assertEquals(DestinoMusica.Buscar, estadoMusica.destino, "sin salir de Buscar")
        }
        tecla(Key.F)
        tecla(Key.DirectionDown)
        assertFalse(d.escribiendo, "↓ suelta la caja y baja")
        tecla(Key.X)
        assertEquals("", estadoMusica.busqueda, "las letras ya no se escriben")
    }

    @Test fun vHaceDeVista() = probar {
        estado.seccion = Seccion.Musica
        cuadros()
        val antes = musica.ahora.sonando
        tecla(Key.V)
        assertEquals(!antes, musica.ahora.sonando, "V pausa o sigue la música, como Vista")
    }

    // ───────────── Inicio ↔ Biblioteca

    @Test fun deLosBotonesDelInicioSeBajaALaBibliotecaYSeVuelve() = probar(conJuegos = true) {
        tecla(Key.DirectionDown)
        assertEquals(ZonaCarrusel.Acciones, estado.carrusel.zona)
        e.sendKeyEvent(KeyEvent(Key.DirectionDown, KeyEventType.KeyDown)); cuadros(4)
        assertEquals(Seccion.Juegos, estado.seccion)
        assertTrue(estado.deslizando, "se deslizan")
        // mientras tanto los botones no hacen nada
        tecla(Key.Enter)
        assertNull(juegos.ficha)
        cuadros(40)
        e.sendKeyEvent(KeyEvent(Key.DirectionDown, KeyEventType.KeyUp))
        assertFalse(estado.deslizando, "y terminan")
        assertEquals(PestanaJuegos.Biblioteca, juegos.pestana)
        cuadros(6)
        tecla(Key.Enter)
        assertNotNull(juegos.ficha, "el enfoque quedó en el primer juego")
        tecla(Key.Escape)
        // ↑ hasta arriba: vuelve el Inicio como se dejó
        repeat(6) { if (estado.seccion == Seccion.Juegos) tecla(Key.DirectionUp) }
        assertEquals(Seccion.Inicio, estado.seccion)
        cuadros(40)
        assertFalse(estado.deslizando)
        assertEquals(ZonaCarrusel.Acciones, estado.carrusel.zona, "en los botones, donde se quedó")
        tecla(Key.DirectionUp)
        assertEquals(ZonaCarrusel.Juegos, estado.carrusel.zona)
    }
}
