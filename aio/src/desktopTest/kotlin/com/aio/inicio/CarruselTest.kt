@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.inicio

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.datos.Tienda
import com.aio.juegos.Categoria
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.JuegoBiblioteca
import com.aio.prueba.enHiloUi
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import com.aio.ui.SonidosNavegacion
import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * El Inicio Carrusel con el teclado (los mismos botones que el control): bajar a los botones del juego y volver, el panel
 * de filtros escondido que sale con el botón de filtro (o Y) y se cierra con B o «Aplicar», el sonido al moverse y la
 * repetición medida al mantener una dirección. Y los filtros y el orden con una biblioteca de prueba.
 */
class CarruselTest {
    private class Prueba(val e: ImageComposeScene, val estado: EstadoAio, val juegos: EstadoJuegos, val registro: RegistroMedidas) {
        fun tecla(k: Key) {
            e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown))
            e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp))
            e.render(0)
        }
        /** Una tecla que se mantiene: el KeyDown repetido de Windows (sin soltar). */
        fun mantener(k: Key) {
            e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown))
            e.render(0)
        }
        fun soltar(k: Key) {
            e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp))
            e.render(0)
        }
        val c get() = estado.carrusel
        fun textos() = registro.json()
    }

    private fun probar(cuerpo: Prueba.() -> Unit) = enHiloUi {
        val estado = EstadoAio(persistir = false)
        val juegos = EstadoJuegos()
        val registro = RegistroMedidas()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                AppAio(cine = com.aio.datos.MotorCineMuestra(), abrirEnlace = {}, estado = estado, juegos = juegos)
            }
        }
        try {
            e.render(0)
            Prueba(e, estado, juegos, registro).cuerpo()
        } finally { e.close() }
    }

    @Test fun arribaYAbajoMuevenElEnfoqueEntreElCarruselYLosBotones() = probar {
        assertEquals(ZonaCarrusel.Juegos, c.zona)
        tecla(Key.DirectionDown)
        assertEquals(ZonaCarrusel.Acciones, c.zona, "↓ baja a los botones del juego")
        assertEquals(AccionCarrusel.Jugar, c.accion, "el enfoque llega a Jugar")
        tecla(Key.DirectionRight)
        assertEquals(AccionCarrusel.Detalles, c.accion)
        tecla(Key.DirectionRight)
        tecla(Key.DirectionRight)
        assertEquals(AccionCarrusel.Favorito, c.accion, "no pasa del último")
        val antes = estado.enfocadoInicio
        repeat(4) { tecla(Key.DirectionLeft) }
        assertEquals(AccionCarrusel.Filtro, c.accion)
        assertEquals(antes, estado.enfocadoInicio, "← → en los botones no mueven el carrusel")
        tecla(Key.DirectionUp)
        assertEquals(ZonaCarrusel.Juegos, c.zona, "↑ regresa al carrusel")
        tecla(Key.DirectionDown)
        tecla(Key.Escape)
        assertEquals(ZonaCarrusel.Juegos, c.zona, "B en los botones regresa al carrusel")
        assertFalse(estado.menuPrincipal, "…sin abrir el menú lateral")
    }

    @Test fun elPanelDeFiltrosEstaEscondidoYSaleConElBotonDeFiltro() = probar {
        assertFalse(c.panelAbierto)
        assertFalse("MOSTRAR" in textos(), "al abrir el Inicio el panel no se ve")
        // ↓, ← (Filtro) y A
        tecla(Key.DirectionDown)
        tecla(Key.DirectionLeft)
        assertEquals(AccionCarrusel.Filtro, c.accion)
        tecla(Key.Enter)
        assertTrue(c.panelAbierto, "A en el botón de filtro abre el panel")
        e.render(500_000_000L)
        assertTrue("MOSTRAR" in textos() && "Aplicar" in textos(), "se ven los grupos y «Aplicar»")
        // con el panel abierto la cruceta es del panel: el carrusel no se mueve
        val antes = estado.enfocadoInicio
        tecla(Key.DirectionRight)
        assertEquals(antes, estado.enfocadoInicio)
        tecla(Key.Escape)
        assertFalse(c.panelAbierto, "B lo cierra")
        assertFalse(estado.menuPrincipal)
        // Y también lo abre; «Aplicar» (abajo a la derecha del panel) lo cierra
        tecla(Key.F)
        assertTrue(c.panelAbierto, "Y abre el panel")
        repeat(12) { tecla(Key.DirectionDown) }
        repeat(3) { tecla(Key.DirectionRight) }
        tecla(Key.Enter)
        assertFalse(c.panelAbierto, "«Aplicar» cierra el panel")
    }

    @Test fun suenaAlMoverseYLaRepeticionEstaMedida() = probar {
        // el sonido se pide (suena si el volumen de Configuración › Juegos no es 0; en las pruebas no hay salida de audio)
        val antes = SonidosNavegacion.pedidos
        tecla(Key.DirectionRight)
        assertEquals(1, estado.enfocadoInicio)
        assertTrue(SonidosNavegacion.pedidos > antes, "moverse en el carrusel pide el sonido de navegación")
        val trasMover = SonidosNavegacion.pedidos
        tecla(Key.DirectionDown)
        assertTrue(SonidosNavegacion.pedidos > trasMover, "bajar a los botones también")
        tecla(Key.DirectionUp)
        // mantener: el primer KeyDown mueve; los repetidos (cada 33 ms, como Windows) solo cada 110 ms
        var ahora = 1_000_000L
        com.aio.app.relojCarruselMs = { ahora }
        try {
            mantener(Key.DirectionRight)
            assertEquals(2, estado.enfocadoInicio)
            repeat(3) { ahora += 33; mantener(Key.DirectionRight) }
            assertEquals(2, estado.enfocadoInicio, "la repetición de Windows (cada 33 ms) no adelanta de golpe")
            ahora += 33
            mantener(Key.DirectionRight)
            assertEquals(3, estado.enfocadoInicio, "a los 132 ms la repetición da otro paso")
            repeat(20) { ahora += 33; mantener(Key.DirectionRight) }
            assertEquals(3 + 5, estado.enfocadoInicio, "660 ms más: 5 pasos (uno cada 4 repeticiones, 132 ms), parejo")
            soltar(Key.DirectionRight)
        } finally { com.aio.app.relojCarruselMs = { System.nanoTime() / 1_000_000L } }
    }

    // ───────────── filtros (con una biblioteca de prueba)

    private fun juego(id: String, nombre: String, tienda: Tienda, minutos: Long, instalado: Boolean = true, favorito: Boolean = false, ultima: Long? = null, cats: Set<Categoria> = emptySet()) =
        JuegoBiblioteca(id, nombre, tienda, Color.Gray, minutos = minutos, instalado = instalado, favorito = favorito, ultimaVez = ultima, categorias = cats)

    private val biblioteca = listOf(
        juego("a", "Forza Horizon 5", Tienda.Xbox, 3000, ultima = 30, cats = setOf(Categoria.Carreras, Categoria.MundoAbierto)),
        juego("b", "Hades II", Tienda.Steam, 120, favorito = true, ultima = 50),
        juego("c", "Cyberpunk 2077", Tienda.Gog, 900, instalado = false, cats = setOf(Categoria.Rpg)),
        juego("d", "Bodycam", Tienda.Steam, 0, ultima = 10, cats = setOf(Categoria.Shooter)),
    )

    @Test fun losFiltrosYElOrdenDelCarrusel() {
        val c = EstadoCarrusel()
        assertEquals(listOf("b", "a", "d", "c"), c.aplicar(biblioteca).map { it.id }, "de fábrica: los más recientes primero")
        c.alternar(GruposCarrusel.Orden, "A–Z")
        assertEquals(listOf("d", "c", "a", "b"), c.aplicar(biblioteca).map { it.id })
        c.alternar(GruposCarrusel.Orden, "Z–A")
        assertEquals(listOf("b", "a", "c", "d"), c.aplicar(biblioteca).map { it.id })
        c.alternar(GruposCarrusel.Orden, "Más jugados")
        assertEquals(listOf("a", "c", "b", "d"), c.aplicar(biblioteca).map { it.id })
        c.alternar(GruposCarrusel.Mostrar, "Instalados")
        assertEquals(listOf("a", "b", "d"), c.aplicar(biblioteca).map { it.id })
        c.alternar(GruposCarrusel.Mostrar, "Favoritos")
        assertEquals(listOf("b"), c.aplicar(biblioteca).map { it.id })
        c.alternar(GruposCarrusel.Mostrar, "Todos")
        c.alternar(GruposCarrusel.Tienda, "Steam")
        assertEquals(setOf("b", "d"), c.aplicar(biblioteca).map { it.id }.toSet())
        c.alternar(GruposCarrusel.Tienda, "GOG")
        assertEquals(setOf("b", "c", "d"), c.aplicar(biblioteca).map { it.id }.toSet(), "varias tiendas suman")
        c.alternar(GruposCarrusel.Tienda, "Steam")
        c.alternar(GruposCarrusel.Tienda, "GOG")
        c.alternar(GruposCarrusel.Genero, "Carreras")
        assertEquals(listOf("a"), c.aplicar(biblioteca).map { it.id })
        c.alternar(GruposCarrusel.Genero, "Carreras")
        c.alternar(GruposCarrusel.Horas, "Más de 50 h")
        assertEquals(listOf("a"), c.aplicar(biblioteca).map { it.id })
        c.alternar(GruposCarrusel.Horas, "Menos de 10 h")
        assertEquals(setOf("a", "b", "d"), c.aplicar(biblioteca).map { it.id }.toSet())
        assertTrue(c.hayFiltros)
        assertEquals("Más de 50 h +1", c.resumenFiltros)
        c.quitarFiltros()
        assertFalse(c.hayFiltros); assertEquals(null, c.resumenFiltros)
        assertEquals(4, c.aplicar(biblioteca).size)
        // el panel solo ofrece las tiendas y los géneros que hay (y no ofrece «Saga» si no le pusiste a ninguno)
        val g = c.grupos(biblioteca).associate { it.titulo to it.opciones }
        assertEquals(listOf("Steam", "Xbox", "GOG"), g[GruposCarrusel.Tienda])
        assertEquals(listOf("Shooter", "Carreras", "RPG", "Mundo abierto"), g[GruposCarrusel.Genero])
        assertFalse(g.keys.any { it.contains("Saga") })
        val conSaga = biblioteca + juego("e", "Forza Motorsport", Tienda.Xbox, 10).copy(saga = "Forza")
        assertEquals(listOf("Forza"), c.grupos(conSaga).first { it.titulo == GruposCarrusel.Saga }.opciones)
        c.alternar(GruposCarrusel.Saga, "Forza")
        assertEquals(listOf("e"), c.aplicar(conSaga).map { it.id })
    }

    @Test fun losOcultosSoloSalenConSuFiltroYSeSumanALoDemas() {
        val lista = biblioteca + juego("o", "Oculto instalado", Tienda.Steam, 5).copy(oculto = true) + juego("p", "Oculto sin instalar", Tienda.Epic, 5, instalado = false).copy(oculto = true)
        val c = EstadoCarrusel(mostrar = MostrarCarrusel.Instalados)
        fun ids() = c.aplicar(lista).map { it.id }.toSet()
        assertEquals(setOf("a", "b", "d"), ids())
        val mostrar = c.grupos(lista).first()
        assertEquals(listOf("Todos", "Instalados", "Favoritos", "Ocultos"), mostrar.opciones); assertEquals(setOf("Instalados"), mostrar.elegidos)
        assertFalse(c.grupos(lista).first { it.titulo == GruposCarrusel.Tienda }.opciones.contains("Epic"), "los ocultos no agregan opciones")
        c.alternar(GruposCarrusel.Mostrar, "Ocultos")
        assertEquals(setOf("a", "b", "d", "o", "p"), ids(), "se suman, también el que no está instalado")
        assertEquals("Instalados +1", c.resumenFiltros)
        c.alternar(GruposCarrusel.Mostrar, "Todos"); assertEquals(6, ids().size)
        c.alternar(GruposCarrusel.Mostrar, "Ocultos"); assertEquals(setOf("a", "b", "c", "d"), ids(), "Todos no incluye los ocultos")
    }

    @Test fun elFiltroEmpiezaEnInstaladosYSeRecuerdaLoQueSeElige() {
        val nuevo = com.aio.app.AjustesGenerales().apply { leer(java.util.Properties()) }
        assertEquals(MostrarCarrusel.Instalados, nuevo.inicioMostrar); assertFalse(nuevo.inicioOcultos); assertEquals(TemaInicio.Orbita, nuevo.temaInicio)
        val estado = EstadoAio(persistir = false)
        assertEquals(MostrarCarrusel.Instalados, estado.carrusel.mostrar)
        estado.carrusel.alternar(GruposCarrusel.Mostrar, "Favoritos"); estado.carrusel.alternar(GruposCarrusel.Mostrar, "Ocultos")
        estado.generales.temaInicio = TemaInicio.Brasa
        val p = java.util.Properties().also(estado.generales::escribir)
        val otra = com.aio.app.AjustesGenerales().apply { leer(p) }
        assertEquals(MostrarCarrusel.Favoritos, otra.inicioMostrar); assertTrue(otra.inicioOcultos); assertEquals(TemaInicio.Brasa, otra.temaInicio)
        estado.carrusel.quitarFiltros()
        assertEquals(MostrarCarrusel.Todos, estado.generales.inicioMostrar, "quitarlos también se recuerda"); assertFalse(estado.generales.inicioOcultos)
    }
}
