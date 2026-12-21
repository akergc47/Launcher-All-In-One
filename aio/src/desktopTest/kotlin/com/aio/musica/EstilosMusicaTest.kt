package com.aio.musica

import androidx.compose.ui.input.key.Key
import com.aio.entrada.Boton
import com.aio.entrada.TipoEvento
import com.aio.shell.Seccion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Los dos estilos de Música y el mini reproductor, dentro de AIO y solo con los botones del control (y lo del teclado y el mouse). */
class EstilosMusicaTest {
    private val album = RefColeccion(TipoColeccion.Album, "OLAKruta57", "Ruta 57")

    // ───────────── Todo se alcanza con la cruceta

    @Test fun cadaControlDeCadaPantallaSeAlcanzaConLaCruceta() = PruebaMusica.enCadaEstilo { es ->
        fun revisar(que: String) {
            cuadros(10)
            if (foco == null) boton(Boton.Abajo)
            assertNotNull(foco, "$es $que: hay algo enfocado")
            assertEquals(emptyList(), sinAlcanzar(), "$es · $que: controles que la cruceta no alcanza")
        }
        for (d in DestinoMusica.entries) { m.irA(d); revisar(d.name) }
        m.irA(DestinoMusica.Buscar); m.busqueda = "luces apagadas"
        repeat(4) { Thread.sleep(150); cuadros(3) }
        assertTrue(mapa.tiene("principal"), "$es: hay resultados")
        revisar("Buscar con resultados")
        m.irA(DestinoMusica.Inicio); m.abrirColeccion(album); revisar("Álbum")
        m.irAColeccion(RefColeccion(TipoColeccion.Playlist, "importada", "Mi playlist importada")); revisar("Playlist")
        m.abrirArtista("UCsatelites", "Los Satélites"); revisar("Artista")
        m.abrirReproduciendo(); revisar("Reproduciendo")
        m.alternarCola(es); revisar("Cola")
        m.alternarCola(es)
        m.alternarLetras(es); revisar("Letras")
    }

    // ───────────── Navegar

    @Test fun seAbreUnaListaSeReproduceYSeRegresaDondeEstabas() = PruebaMusica.enCadaEstilo { es ->
        val tarjeta = if (es == EstiloMusica.Barra) "reciente:1:OLAKruta57" else "sigue:2:OLAKruta57"
        elegir(tarjeta)
        assertEquals(album, (m.arriba as PantallaMusica.Coleccion).ref, "$es: A abre el álbum")
        assertEquals("col:reproducir", foco, "$es: el enfoque llega a Reproducir")
        elegir("c:OLAKruta57:2")
        assertEquals("Kilómetro cero", motor.ahora.actual?.titulo, "$es: A sobre una canción la pone")
        // el artista del álbum, desde las opciones de la canción
        boton(Boton.RB)
        assertNotNull(m.menu, "$es: RB abre las opciones")
        val ops = opcionesMenu(m.menu!!.objetivo, false)
        repeat(ops.indexOf(OpcionMenuMusica.IrAlArtista)) { boton(Boton.Abajo) }
        boton(Boton.A)
        assertTrue(m.arriba is PantallaMusica.Artista, "$es: Ir al artista")
        elegir("art:reproducir")
        assertEquals("Luces de neón", motor.ahora.actual?.titulo)
        boton(Boton.B)
        assertTrue(m.arriba is PantallaMusica.Coleccion, "$es: B regresa al álbum")
        boton(Boton.B)
        assertNull(m.arriba)
        assertEquals(tarjeta, foco, "$es: y el enfoque queda en la tarjeta de donde saliste")
        // B en el contenido va a la barra lateral; ahí, al menú lateral de AIO
        boton(Boton.B)
        assertEquals("lado:Inicio", foco, "$es")
        assertFalse(aio.menuPrincipal)
        boton(Boton.B)
        assertTrue(aio.menuPrincipal, "$es: B en la barra lateral abre el menú lateral de AIO")
    }

    @Test fun yBuscaConElTecladoEnPantalla() = PruebaMusica.enCadaEstilo { es ->
        boton(Boton.Y)
        assertEquals(DestinoMusica.Buscar, m.destino)
        assertEquals(ClaveCampoMusica, foco, "$es: la caja queda enfocada")
        assertTrue(d.escribiendo, "$es: lista para escribir")
        // el teclado en pantalla se quedó con el control: la cruceta va a una tecla (empieza en «Mover teclado»; abajo y a la izquierda está el 0) y A la escribe
        for (b in listOf(Boton.Abajo, Boton.Abajo, Boton.Izquierda, Boton.A)) boton(b)
        assertEquals(1, m.busqueda.length, "$es: A escribió una letra («${m.busqueda}»)")
        boton(Boton.B)
        assertFalse(d.escribiendo, "$es: B cierra el teclado")
        assertEquals(DestinoMusica.Buscar, m.destino, "$es: sin salir de Buscar")
        m.busqueda = "luces apagadas"
        repeat(4) { Thread.sleep(150); cuadros(3) }
        elegir("res:1:yt:apagadas")
        assertEquals("Apagadas", motor.ahora.actual?.titulo, "$es: se reproduce un resultado")
        assertTrue("buscar luces apagadas" in motor.registro)
    }

    @Test fun losBotonesDirectosDeLaMusica() = PruebaMusica.enCadaEstilo { es ->
        boton(Boton.RT)
        assertEquals("Ruta 57", motor.ahora.actual?.titulo, "$es: RT")
        boton(Boton.LT)
        assertEquals("Luces de neón", motor.ahora.actual?.titulo, "$es: LT")
        val sonaba = motor.ahora.sonando
        boton(Boton.Vista)
        assertNotEquals(sonaba, motor.ahora.sonando, "$es: Vista pausa")
        // X: Me gusta de la que suena y de la enfocada
        val c = motor.ahora.actual!!
        val antes = motor.esMeGusta(c.id)
        boton(Boton.X)
        assertNotEquals(antes, motor.esMeGusta(c.id), "$es: X sin una canción enfocada: la que suena")
        m.abrirColeccion(album); cuadros()
        irA("c:OLAKruta57:3")
        boton(Boton.X)
        assertTrue(motor.esMeGusta("yt:ruta57-4"), "$es: X sobre una canción")
        assertEquals("Luces de neón", motor.ahora.actual?.titulo, "$es: sin ponerla a sonar")
        assertEquals(Seccion.Musica, aio.seccion)
    }

    @Test fun descargarImportarYCrearConElControl() = PruebaMusica.enCadaEstilo { es ->
        m.irAColeccion(RefColeccion(TipoColeccion.Playlist, "importada", "Mi playlist importada")); cuadros()
        elegir("col:descargar")
        assertTrue("descargar importada" in motor.registro, "$es: descargar la lista")
        elegir("lado:crear")
        assertTrue(m.menuCrear)
        boton(Boton.Abajo); boton(Boton.A)
        assertEquals("", m.importar, "$es: se abre Importar")
        assertFalse(m.menuCrear)
        irA("imp:carpeta")
        boton(Boton.B)
        assertNull(m.importar)
        elegir("lado:crear"); boton(Boton.A)
        assertNotNull(m.nombrar, "$es: nueva playlist")
        elegir("nombrar:ok")
        assertNull(m.nombrar)
        assertTrue(m.arriba is PantallaMusica.Coleccion, "$es: se abre la playlist nueva")
    }

    // ───────────── Volumen y avance con ←/→

    @Test fun elVolumenSeCambiaConIzquierdaYDerechaDespuesDeEntrarConA() = PruebaMusica.enCadaEstilo { es ->
        irA("rep:volumen")
        val v = motor.ahora.volumen
        boton(Boton.A)
        assertEquals("rep:volumen", m.ajustando, "$es: A entra")
        boton(Boton.Derecha); boton(Boton.Derecha)
        assertEquals(v + 10, motor.ahora.volumen, "$es: → sube de 5 en 5")
        baja(Boton.Izquierda); repeat(3) { baja(Boton.Izquierda, TipoEvento.Repetir) }
        assertEquals(v - 10, motor.ahora.volumen, "$es: ← mantenida baja")
        boton(Boton.Arriba)
        assertEquals("rep:volumen", foco, "$es: ↑ no se sale del ajuste")
        boton(Boton.B)
        assertNull(m.ajustando, "$es: B sale del ajuste")
        assertFalse(aio.menuPrincipal)
        boton(Boton.Izquierda)
        assertEquals(v - 10, motor.ahora.volumen, "$es: fuera del ajuste ← mueve el enfoque")
        assertNotEquals<Any?>("rep:volumen", foco)
    }

    @Test fun enLaPantallaDeReproduccionSeAdelantaSubeElVolumenYSeVenLetrasYCola() = PruebaMusica.enCadaEstilo { es ->
        boton(Boton.LB)
        assertTrue(m.reproduciendo, "$es: LB abre la pantalla de reproducción")
        assertEquals("rp:pausa", foco)
        val pos = motor.ahora.posicionMs
        elegir("rp:avance"); boton(Boton.Derecha); boton(Boton.Derecha); boton(Boton.Izquierda); boton(Boton.A)
        assertEquals(pos + 10_000, motor.ahora.posicionMs, "$es: ←/→ atrasan y adelantan 10 s")
        val v = motor.ahora.volumen
        elegir("rp:volumen"); boton(Boton.Izquierda); boton(Boton.B)
        assertEquals(v - 5, motor.ahora.volumen, "$es: ← baja el volumen")
        assertTrue(m.reproduciendo, "$es: B solo salió del ajuste")
        boton(Boton.Y)
        assertTrue(m.letras, "$es: Y, letras")
        assertEquals(es == EstiloMusica.Tarjetas, m.reproduciendo, "$es: junto a la portada en Tarjetas; en el contenido en Barra")
        if (es == EstiloMusica.Barra) { boton(Boton.B); assertFalse(m.letras); boton(Boton.LB) }
        boton(Boton.LB)
        assertTrue(m.cola, "$es: LB, cola")
        elegir("cola:3")
        assertEquals("Marea alta", motor.ahora.actual?.titulo, "$es: A pone una de la cola")
        if (es == EstiloMusica.Tarjetas) { boton(Boton.B); assertFalse(m.reproduciendo) }
        else { irA("cola:4"); boton(Boton.B); assertFalse(m.cola, "Barra: B dentro de la cola la cierra") }
        assertFalse(aio.menuPrincipal)
    }

    // ───────────── Filtrar y ordenar

    @Test fun filtrarYOrdenarEsUnSoloBotonYCambiaLaListaYLoQueSuena() = PruebaMusica.enCadaEstilo { es ->
        m.abrirColeccion(album); cuadros()
        elegir("col:filtrar")
        assertEquals(PanelFiltrar("c:Album:OLAKruta57", true), m.filtrar)
        assertEquals("orden:Lista", foco, "$es: empieza en el orden elegido")
        assertEquals(emptyList(), sinAlcanzar())
        elegir("orden:Duracion"); elegir("sentido:desc")
        assertEquals(8, m.totalFiltrado)
        elegir("solo:MeGusta")
        assertEquals(1, m.totalFiltrado, "$es: solo la que te gusta")
        elegir("solo:MeGusta")
        boton(Boton.B)
        assertNull(m.filtrar)
        elegir("c:OLAKruta57:0")
        assertEquals("Marea alta", motor.ahora.actual?.titulo, "$es: la más larga primero, y así suena")
        assertEquals("Antes del amanecer", motor.ahora.siguientes.first().titulo)
        elegir("col:filtrar"); elegir("quitarFiltros")
        assertFalse(m.filtroCanciones("c:Album:OLAKruta57").activo)
    }

    @Test fun lasListasSeFiltranYOrdenan() {
        val cs = com.aio.datos.MuestraMusica.album + com.aio.datos.MuestraMusica.busqueda.canciones.drop(1)
        assertEquals(cs, filtrarCanciones(cs, FiltroCanciones()) { false })
        assertEquals(listOf("Ciudad apagada (en vivo)"), filtrarCanciones(cs, FiltroCanciones(solo = setOf(SoloCanciones.MiPc))) { false }.map { it.titulo })
        assertEquals(emptyList(), filtrarCanciones(cs, FiltroCanciones(solo = setOf(SoloCanciones.MiPc, SoloCanciones.Descargadas))) { false })
        assertEquals("Antes del amanecer", filtrarCanciones(cs, FiltroCanciones(OrdenCanciones.Titulo)) { false }.first().titulo)
        assertEquals("Volver a casa", filtrarCanciones(cs, FiltroCanciones(OrdenCanciones.Titulo, descendente = true)) { false }.first().titulo)
        val ts = com.aio.datos.MuestraMusica.biblioteca
        assertEquals(listOf("Mar Azul", "Nova Ríos", "Ruta 57"), filtrarTarjetas(ts, FiltroTarjetas(OrdenTarjetas.Alfabetico, setOf(FiltroBiblioteca.Artistas, FiltroBiblioteca.Albumes))).map { it.titulo })
    }

    // ───────────── El mini reproductor

    @Test fun elMiniSeQuedaConElControlYSeCierraConBOConL3() = PruebaMusica.enCadaEstilo { es ->
        aio.seccion = Seccion.Juegos; cuadros()
        mantener(Boton.L3, 200)
        assertFalse(m.miniAbierto, "$es: un toque corto de L3 no hace nada")
        mantener(Boton.L3)
        assertTrue(m.miniAbierto, "$es: L3 mantenido lo abre")
        assertEquals("mini:pausa", foco)
        assertEquals(emptyList(), sinAlcanzar(), "$es: todos sus botones se alcanzan")
        elegir("mini:siguiente")
        assertEquals("Ruta 57", motor.ahora.actual?.titulo)
        elegir("mini:adelantar"); assertEquals(10_000, motor.ahora.posicionMs)
        elegir("mini:atrasar"); assertEquals(0, motor.ahora.posicionMs)
        elegir("mini:anterior"); assertEquals("Luces de neón", motor.ahora.actual?.titulo)
        val v = motor.ahora.volumen
        elegir("mini:subir"); assertEquals(v + 10, motor.ahora.volumen)
        elegir("mini:bajar"); boton(Boton.A); assertEquals(v - 10, motor.ahora.volumen)
        elegir("mini:silencio"); assertTrue(motor.ahora.silencio)
        // los demás botones no llegan a la pantalla de atrás
        for (b in listOf(Boton.Y, Boton.LB, Boton.RB, Boton.X)) boton(b)
        assertEquals(Seccion.Juegos, aio.seccion); assertEquals(com.aio.app.Encima.Nada, aio.encima)
        assertTrue(m.miniAbierto)
        // la cola se despliega y B la cierra antes que al mini
        elegir("mini:cola")
        assertTrue(m.miniCola); assertEquals("mini:cola:1", foco, "$es: el enfoque entra a la cola")
        boton(Boton.B)
        assertFalse(m.miniCola); assertTrue(m.miniAbierto)
        elegir("mini:cola"); elegir("mini:cola:3")
        assertEquals("Marea alta", motor.ahora.actual?.titulo)
        boton(Boton.B)
        assertFalse(m.miniAbierto, "$es: B lo cierra")
        assertFalse(aio.menuPrincipal, "$es: sin hacer nada en la pantalla de atrás")
        assertNotNull(motor.ahora.actual, "$es: la música sigue")
        mantener(Boton.L3); assertTrue(m.miniAbierto)
        mantener(Boton.L3); assertFalse(m.miniAbierto, "$es: L3 mantenido otra vez lo cierra")
    }

    @Test fun conElMiniAbiertoMusicaDeAtrasNoRecibeNadaAunqueCambieDePantalla() = PruebaMusica.enCadaEstilo { es ->
        mantener(Boton.L3)
        m.abrirColeccion(album); cuadros() // la pantalla de atrás se registra después que el mini
        boton(Boton.B)
        assertFalse(m.miniAbierto)
        assertNotNull(m.arriba, "$es: B cerró el mini, no el álbum")
    }

    @Test fun elMiniSeCierraAlAbrirElMenuLateralYConUnClicFuera() = PruebaMusica.probar(EstiloMusica.Tarjetas, seccion = Seccion.Inicio) {
        mantener(Boton.L3)
        boton(Boton.Guia)
        assertTrue(aio.menuPrincipal); assertFalse(m.miniAbierto)
        boton(Boton.B)
        mantener(Boton.L3)
        clic(1200f, 60f)
        assertTrue(m.miniAbierto, "un clic en el mini no lo cierra")
        clic(400f, 500f)
        assertFalse(m.miniAbierto, "un clic fuera sí")
    }

    @Test fun elMiniSeAbreDesdeElMenuRapido() = PruebaMusica.probar(EstiloMusica.Tarjetas, seccion = Seccion.Inicio) {
        aio.menuRapido = com.aio.app.AperturaMenuRapido(edicion = false, previa = null, conControl = true)
        cuadros()
        // el botón del mini está en la fila de Música, arriba a la derecha de «siguiente»: se llega subiendo desde los accesos
        repeat(12) { boton(Boton.Arriba) }
        repeat(4) { boton(Boton.Derecha) }
        boton(Boton.A)
        assertNull(aio.menuRapido, "el menú rápido se cierra")
        assertTrue(m.miniAbierto, "y sale el mini reproductor")
    }

    // ───────────── Teclado, mouse y el cambio de estilo

    @Test fun conElTecladoTambien() = PruebaMusica.enCadaEstilo { es ->
        tecla(Key.PageDown)
        assertEquals("Ruta 57", motor.ahora.actual?.titulo, "$es: Av Pág")
        tecla(Key.Q)
        assertTrue(m.reproduciendo, "$es: Q")
        tecla(Key.Escape)
        assertFalse(m.reproduciendo)
        tecla(Key.F)
        assertTrue(d.escribiendo, "$es: F busca")
        tecla(Key.Escape)
        assertFalse(d.escribiendo)
        tecla(Key.Escape)
        assertTrue(aio.menuPrincipal || m.destino == DestinoMusica.Buscar)
    }

    @Test fun elEstiloSeCambiaAlMomentoSinPerderLoQueSuena() = PruebaMusica.probar(EstiloMusica.Barra) {
        val suena = motor.ahora.actual
        motor.cambiarAjustes { it.copy(estilo = EstiloMusica.Tarjetas) }
        cuadros()
        assertTrue(mapa.tiene("lado:Descubrir"), "sale la barra lateral de Tarjetas")
        assertEquals(suena, motor.ahora.actual)
    }

    @Test fun niLosEstilosNiSusTextosNombranMarcas() {
        val textos = EstiloMusica.entries.flatMap { listOf(it.titulo, it.descripcion) } + DestinoMusica.entries.flatMap { d -> EstiloMusica.entries.map { tituloDestino(d, it) } }
        for (t in textos) for (marca in listOf("Apple", "Spotify", "Premium", "Connect")) assertFalse(marca in t, t)
    }

    @Test fun elFondoDesenfocadoSeCalculaUnaVezYChico() = kotlinx.coroutines.runBlocking {
        val f = java.io.File(com.aio.capturas.Portadas.de("prueba-blur")).absolutePath
        val a = assertNotNull(portadaDesenfocada(f))
        assertEquals(LadoDesenfoque, a.width)
        assertTrue(a === portadaDesenfocada(f), "la segunda vez sale de la caché")
        assertNull(portadaDesenfocada("/no/existe.png"))
    }
}
