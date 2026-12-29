package com.aio.cine

import com.aio.cine.calendario.FuentesFalsas
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MuestraCine
import com.aio.entrada.Boton
import com.aio.ui.SonidosNavegacion
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Cada pantalla de Cine con los botones del control, de la primera fila a la última y de regreso. */
class PantallasCineTest {
    /** Aprieta [b] hasta que el enfoque llega a la fila [fila]. */
    private fun EscenaCine.hasta(fila: String, b: Boton, max: Int = 30) {
        repeat(max) { if (foco.fila == fila) return; boton(b) }
        error("no se llegó a $fila: $donde (${foco.filas.map { it.clave }})")
    }

    // ───────────── Pestañas ─────────────

    @Test fun ltYRtRecorrenLasCuatroPestanasYLbRbNoSacanDeNinguna() = conCine {
        val vistas = PestanaCine.entries.map { p ->
            assertEquals(p, estado.pestana)
            boton(Boton.LB, Boton.RB, Boton.RB)
            assertEquals(p, estado.pestana, "LB y RB no cambian de pestaña")
            boton(Boton.RT)
            p
        }
        assertEquals(listOf("Inicio", "Buscar", "Biblioteca", "Calendario"), vistas.map { it.titulo })
        assertEquals(PestanaCine.Inicio, estado.pestana, "RT en la última da la vuelta")
        boton(Boton.LT)
        assertEquals(PestanaCine.Calendario, estado.pestana)
        assertEquals(0, salidas, "ninguno de los cuatro sale de Cine")
    }

    @Test fun lasPestanasSeRecorrenConLaCrucetaYConfiguracionEsLaUltima() = conCine {
        hasta(FilaPestanas, Boton.Arriba)
        assertEquals(0, foco.indice(FilaPestanas), "se entra a la elegida")
        boton(Boton.Derecha); cuadros(3)
        assertEquals(PestanaCine.Buscar, estado.pestana, "pasar por ella la muestra")
        assertEquals("$FilaPestanas:1", donde, "y el enfoque sigue en las pestañas")
        boton(Boton.Derecha); cuadros(3); boton(Boton.Derecha); cuadros(3); boton(Boton.Derecha); cuadros(3)
        assertEquals(PestanaCine.Calendario, estado.pestana)
        assertEquals("$FilaPestanas:4", donde)
        boton(Boton.A)
        assertEquals(1, ajustes, "Configuración abre la de Cine de AIO")
        boton(Boton.Izquierda); cuadros(3)
        boton(Boton.A)
        assertFalse(foco.fila == FilaPestanas, "A en una pestaña baja a lo suyo")
    }

    @Test fun bEnLaRaizDeCadaPestanaAbreElMenuLateral() {
        for (p in PestanaCine.entries) conCine(preparar = { it.pestana = p }) {
            repeat(3) { if (salidas == 0) boton(Boton.B) }
            assertEquals(1, salidas, "$p")
            assertEquals(p, estado.pestana)
        }
    }

    // ───────────── Inicio ─────────────

    @Test fun elInicioSeRecorreHastaLaUltimaFilaYBSubeALaPrimera() = conCine {
        assertEquals("$FilaSeguir:0", donde)
        val filas = MuestraCine.inicio.filas.map { it.clave }
        filas.forEach { f -> boton(Boton.Abajo); assertEquals(f, foco.fila) }
        boton(Boton.Abajo)
        assertEquals(filas.last(), foco.fila, "abajo de la última no hay nada")
        boton(Boton.B)
        assertEquals(FilaSeguir, foco.fila, "B regresa arriba")
        assertEquals(0, salidas)
        boton(Boton.B)
        assertEquals(1, salidas)
    }

    @Test fun cadaFilaRecuerdaDondeTeQuedaste() = conCine {
        boton(Boton.Abajo, Boton.Derecha, Boton.Derecha, Boton.Derecha)
        assertEquals("cinemeta:movie:top:3", donde)
        boton(Boton.Abajo, Boton.Derecha, Boton.Arriba)
        assertEquals("cinemeta:movie:top:3", donde)
        // LB y RB saltan dentro de la fila
        boton(Boton.RB)
        assertEquals("cinemeta:movie:top:8", donde)
        boton(Boton.LB, Boton.LB)
        assertEquals("cinemeta:movie:top:0", donde)
        assertEquals(PestanaCine.Inicio, estado.pestana)
    }

    @Test fun aAbreLaFichaYAlRegresarSigueEnElMismoTitulo() = conCine {
        boton(Boton.Abajo, Boton.Derecha, Boton.Derecha, Boton.A)
        assertEquals("Deadpool y Wolverine", (estado.arriba as? PantallaCine.Ficha)?.titulo?.nombre)
        boton(Boton.B)
        assertNull(estado.arriba)
        assertEquals("cinemeta:movie:top:2", donde)
    }

    @Test fun unaCarpetaDeUnaColeccionSeAbreConSusCatalogos() = conCine {
        hasta("coleccion:plataformas", Boton.Abajo)
        boton(Boton.Derecha, Boton.A)
        assertEquals(PantallaCine.Carpeta("plataformas", "max"), estado.arriba)
        boton(Boton.Abajo, Boton.A)
        assertTrue(estado.arriba is PantallaCine.Ficha)
        boton(Boton.B, Boton.B)
        assertEquals("coleccion:plataformas:1", donde)
    }

    @Test fun xAbreMasOpcionesYQuitaDeContinuarViendo() = conCine {
        boton(Boton.X)
        boton(Boton.B)
        assertEquals(0, salidas, "B cierra el menú")
        boton(Boton.X)
        repeat(9) { boton(Boton.Abajo) }
        boton(Boton.A)
        assertTrue("quitarSeguir:tt3581920:2:3" in motor.pedidos, "la última opción lo quita de la fila: ${motor.pedidos}")
        assertEquals("$FilaSeguir:0", donde, "y el enfoque pasa al siguiente")
    }

    @Test fun alLlegarAlFinalDeUnaFilaSePidenMas() = conCine {
        boton(Boton.Abajo, Boton.RB); cuadros(3)
        assertTrue("mas:cinemeta:movie:top" in motor.pedidos, "${motor.pedidos}")
    }

    @Test fun sinComplementosElInicioOfreceCinemeta() = conCine(MotorCineMuestra().apply { inicio = VistaInicioCine(EstadoCarga.Vacio, ofrecerCinemeta = true) }) {
        boton(Boton.A)
        assertTrue("cinemeta" in motor.pedidos, "$donde ${motor.pedidos}")
        assertFalse(foco.fila == FilaPestanas)
        boton(Boton.Derecha, Boton.A)
        assertEquals(PantallaCine.Complementos, estado.arriba, "o abrir los complementos: $donde")
    }

    @Test fun siLosCatalogosTardanElEnfoqueLosEsperaPeroNoTeMueveSiYaTeMoviste() {
        val listo = MuestraCine.inicio
        conCine(MotorCineMuestra().apply { inicio = VistaInicioCine(EstadoCarga.Cargando) }) {
            assertEquals(FilaPestanas, foco.fila, "todavía no hay otra cosa")
            motor.inicio = listo; cuadros(3)
            assertEquals("$FilaSeguir:0", donde, "al llegar, a la primera fila")
            // y si después llega más arriba, no te mueve
            boton(Boton.Abajo)
            motor.inicio = listo.copy(filas = listo.filas.reversed()); cuadros(3)
            assertEquals("cinemeta:movie:top", foco.fila)
        }
        conCine(MotorCineMuestra().apply { inicio = VistaInicioCine(EstadoCarga.Cargando) }) {
            boton(Boton.Derecha, Boton.Izquierda); cuadros(3)
            motor.inicio = listo; cuadros(3)
            assertEquals(FilaPestanas, foco.fila, "te estabas moviendo por las pestañas")
        }
    }

    // ───────────── Ficha ─────────────

    @Test fun laFichaDeUnaSerieSeRecorreEnteraConLaCruceta() = conCine(preparar = { it.abrirFicha(MuestraCine.tlou) }) {
        assertEquals("${FilasFicha.Acciones}:0", donde, "empieza en Reproducir")
        val orden = foco.filas.map { it.clave }
        for (f in listOf(FilasFicha.Temporadas, FilasFicha.Episodios, FilasFicha.Guia, FilasFicha.Reparto, FilasFicha.Mas, FilasFicha.Cadenas, FilasFicha.Productoras)) assertTrue(f in orden, "$f en $orden")
        orden.drop(1).forEach { f -> boton(Boton.Abajo); assertEquals(f, foco.fila) }
        orden.reversed().drop(1).forEach { f -> boton(Boton.Arriba); assertEquals(f, foco.fila) }
        boton(Boton.B)
        assertNull(estado.arriba, "B la cierra")
    }

    @Test fun enLaFichaLbYRbCambianDeTemporadaXMarcaYYAbreElTrailer() = conCine(preparar = { it.abrirFicha(MuestraCine.tlou) }) {
        boton(Boton.LT, Boton.RT)
        assertEquals(PestanaCine.Inicio, estado.pestana, "LT y RT no hacen nada aquí")
        assertTrue(estado.arriba is PantallaCine.Ficha)
        boton(Boton.Y)
        assertTrue(motor.pedidos.any { it.startsWith("trailer:") })
        hasta(FilasFicha.Episodios, Boton.Abajo)
        assertEquals("${FilasFicha.Episodios}:2", donde, "en el episodio que toca")
        boton(Boton.RB)
        assertEquals(2, estado.temporadas.values.single())
        boton(Boton.RB, Boton.LB)
        assertEquals(1, estado.temporadas.values.single())
        assertEquals("${FilasFicha.Episodios}:0", donde, "la otra temporada, desde el principio")
        boton(Boton.Derecha, Boton.Derecha)
        boton(Boton.X)
        boton(Boton.B)
        assertTrue(estado.arriba is PantallaCine.Ficha, "B cierra el menú del episodio y no la ficha")
        boton(Boton.A)
        assertTrue(estado.arriba is PantallaCine.Fuentes)
        assertTrue("fuentes:${MuestraCine.tlou.id}:1x3" in motor.pedidos, "${motor.pedidos}")
    }

    @Test fun elBotonDelCalendarioDeLaFichaLoAgregaYLoQuita() = conCine(preparar = { it.abrirFicha(MuestraCine.dune) }) {
        assertFalse(calendario.sigue("movie", MuestraCine.dune.id))
        boton(Boton.Derecha, Boton.Derecha, Boton.A)
        assertTrue(calendario.sigue("movie", MuestraCine.dune.id), "quedó en el calendario")
        assertEquals("«Dune: Parte Dos» está en tu calendario", estado.aviso)
        boton(Boton.A)
        assertFalse(calendario.sigue("movie", MuestraCine.dune.id), "otra vez, lo quita")
    }

    @Test fun deLaFichaSeLlegaALaPersonaYALaCadena() = conCine(preparar = { it.abrirFicha(MuestraCine.tlou) }) {
        hasta(FilasFicha.Reparto, Boton.Abajo)
        boton(Boton.A)
        val p = estado.arriba as? PantallaCine.Persona
        assertNotNull(p)
        boton(Boton.Abajo)
        boton(Boton.A)
        assertTrue(estado.arriba is PantallaCine.Ficha, "de la persona a uno de sus títulos")
        boton(Boton.B, Boton.B)
        assertEquals(FilasFicha.Reparto, foco.fila)
        hasta(FilasFicha.Cadenas, Boton.Abajo)
        boton(Boton.A)
        assertEquals("HBO", (estado.arriba as? PantallaCine.Compania)?.compania?.nombre)
    }

    @Test fun losBotonesDeCalidadEIdiomaDeUnaPelicula() = conCine(preparar = { it.abrirFicha(MuestraCine.dune) }) {
        boton(Boton.Abajo)
        assertEquals("${FilasFicha.Rapidos}:0", donde, "debajo de Reproducir")
        boton(Boton.A)
        assertEquals("fuentes:${MuestraCine.dune.id}:4K Latino", motor.pedidos.last())
        assertTrue(estado.arriba is PantallaCine.Fuentes)
        boton(Boton.B, Boton.Derecha)
        assertEquals("${FilasFicha.Rapidos}:1", donde, "al regresar sigue donde estaba")
        boton(Boton.A)
        assertEquals("fuentes:${MuestraCine.dune.id}:1080p Latino", motor.pedidos.last())
        // dicen lo que está en Configuración
        boton(Boton.B)
        motor.elegir(motor.eleccion.conCalidad(0, com.aio.cine.reproductor.CalidadFuente.Hd).copy(audio = "en")); cuadros(2)
        boton(Boton.Izquierda, Boton.A)
        assertEquals("fuentes:${MuestraCine.dune.id}:720p Inglés", motor.pedidos.last())
        // Reproducir sigue siendo el de siempre, y X da a elegir la fuente
        boton(Boton.B, Boton.Arriba, Boton.A)
        assertEquals("fuentes:${MuestraCine.dune.id}", motor.pedidos.last())
        boton(Boton.B, Boton.Abajo, Boton.B)
        assertNull(estado.arriba, "B en los botones cierra la ficha")
    }

    @Test fun losBotonesDeCalidadEIdiomaDeUnEpisodio() = conCine(preparar = { it.abrirFicha(MuestraCine.tlou) }) {
        boton(Boton.Abajo, Boton.A)
        assertEquals("fuentes:${MuestraCine.tlou.id}:1x3:4K Latino", motor.pedidos.last(), "arriba, el que sigue")
        boton(Boton.B)
        hasta(FilasFicha.Episodios, Boton.Abajo)
        boton(Boton.Izquierda, Boton.Abajo)
        assertEquals("${FilasFicha.RapidosEpisodio}:0", donde)
        boton(Boton.Derecha, Boton.A)
        assertEquals("fuentes:${MuestraCine.tlou.id}:1x2:1080p Latino", motor.pedidos.last(), "el episodio en el que estabas")
        boton(Boton.B, Boton.Arriba)
        assertEquals("${FilasFicha.Episodios}:1", donde)
        boton(Boton.X, Boton.A)
        assertEquals("fuentes:${MuestraCine.tlou.id}:1x2:4K Latino", motor.pedidos.last(), "también en Más opciones")
    }

    // ───────────── Buscar ─────────────

    private val q = "${FilasBuscar.Letras}:1:0"
    private fun enBuscar(busqueda: String = "", cuerpo: EscenaCine.() -> Unit) = conCine(preparar = { it.pestana = PestanaCine.Buscar; it.busqueda = busqueda }) { cuadros(3); cuerpo() }

    @Test fun seEscribeConElTecladoDeLaIzquierda() = enBuscar {
        assertEquals(q, donde, "empieza en la «q»")
        boton(Boton.A, Boton.Derecha, Boton.A)
        assertEquals("qw", estado.busqueda)
        // ↑↓ van a la tecla que queda más cerca: de la «w» al 2 y, bajando, de la «s» a la «x»
        boton(Boton.Arriba, Boton.A)
        assertEquals("qw2", estado.busqueda)
        boton(Boton.Abajo, Boton.Abajo, Boton.Abajo, Boton.A)
        assertEquals("qw2x", estado.busqueda)
        boton(Boton.Abajo, Boton.A)
        assertEquals("qw2x ", estado.busqueda, "debajo, el espacio")
        boton(Boton.Derecha, Boton.A, Boton.A)
        assertEquals("qw2", estado.busqueda, "y borrar")
        boton(Boton.B)
        assertEquals("", estado.busqueda, "B limpia")
        assertEquals(0, salidas)
        boton(Boton.B)
        assertEquals(1, salidas, "B sin nada escrito abre el menú lateral")
        // la «ñ» está al final de su renglón
        assertEquals("ñ", TeclasBuscar[2].last())
    }

    @Test fun buscarLlevaALosResultadosAunqueTarden() = enBuscar {
        listOf(2 to 2, 1 to 6, 3 to 5, 1 to 2).forEach { (r, i) -> foco.enfocar("${FilasBuscar.Letras}:$r", i); boton(Boton.A) }
        assertEquals("dune", estado.busqueda)
        foco.enfocar("${FilasBuscar.Letras}:4", 2); boton(Boton.A); esperar(100)
        assertEquals("${FilasBuscar.Mejor}:0", donde)
        assertTrue("guardar:dune" in motor.pedidos)
    }

    @Test fun loEscritoSeBuscaAlDejarDeEscribir() = enBuscar {
        MedidorCine.reiniciar()
        "dune".forEach { estado.busqueda += it; cuadros(2) }
        assertEquals(0, MedidorCine.tarjetas, "escribir no vuelve a componer los pósteres")
        assertTrue(foco.filas.any { it.clave == FilasBuscar.Descubrir }, "mientras tanto sigue Descubrir")
        esperar(500)
        assertTrue(foco.filas.any { it.clave == FilasBuscar.Mejor }, "${foco.filas.map { it.clave }}")
    }

    @Test fun xYLasOrillasPasanDeUnaColumnaALaOtra() = enBuscar("dune") {
        boton(Boton.X)
        assertEquals("${FilasBuscar.Mejor}:0", donde, "a lo primero que se puede abrir")
        boton(Boton.X)
        assertEquals(q, donde, "y de regreso a la tecla en la que estabas")
        // → desde la orilla del teclado; ← desde la orilla de los resultados
        foco.enfocar("${FilasBuscar.Letras}:2", 8)
        boton(Boton.Derecha); assertEquals("${FilasBuscar.Letras}:2:9", donde)
        boton(Boton.Derecha); assertEquals("${FilasBuscar.Mejor}:0", donde)
        boton(Boton.Abajo, Boton.Derecha); assertEquals("${FilasBuscar.Peliculas}:1", donde)
        boton(Boton.Izquierda, Boton.Izquierda); assertEquals("${FilasBuscar.Letras}:2:9", donde)
        boton(Boton.X); assertEquals("${FilasBuscar.Peliculas}:0", donde, "y a los resultados, a la fila en la que estabas")
        // B de los resultados al teclado, sin borrar
        boton(Boton.B); assertEquals("${FilasBuscar.Letras}:2:9", donde); assertEquals("dune", estado.busqueda)
        // manteniendo → no se cruza sin querer
        d.enviar(com.aio.entrada.EventoEntrada(Boton.Derecha, com.aio.entrada.TipoEvento.Repetir, com.aio.entrada.Aparato.Control)); cuadros(2)
        assertEquals("${FilasBuscar.Letras}:2:9", donde)
        // ↑↓ no se salen de su columna
        repeat(12) { boton(Boton.Abajo) }
        assertEquals(FilasBuscar.Filtros, FilasBuscar.de(foco.fila))
        repeat(12) { boton(Boton.Arriba) }
        assertEquals(FilaPestanas, foco.fila)
    }

    @Test fun elMejorResultadoLasPersonasYLasFilas() = enBuscar("dune") {
        boton(Boton.X, Boton.Derecha)
        assertEquals("${FilasBuscar.Mejor}:1", donde)
        val antes = motor.pedidos.size
        boton(Boton.A)
        assertTrue(motor.pedidos.drop(antes).single().startsWith("biblioteca:"), "+ Biblioteca")
        boton(Boton.Derecha); assertEquals("${FilasBuscar.Personas}:0", donde, "las personas van al lado")
        boton(Boton.A)
        assertEquals("Denis Villeneuve", (estado.arriba as? PantallaCine.Persona)?.persona?.nombre)
        assertTrue("guardar:dune" in motor.pedidos, "lo buscado queda en las recientes")
        boton(Boton.B, Boton.Izquierda); assertEquals("${FilasBuscar.Mejor}:1", donde)
        boton(Boton.Izquierda, Boton.A)
        assertEquals("Dune", (estado.arriba as? PantallaCine.Ficha)?.titulo?.nombre, "Ver ahora abre la ficha")
        boton(Boton.B, Boton.Abajo); assertEquals("${FilasBuscar.Peliculas}:0", donde)
        boton(Boton.A)
        assertEquals("Dune: Parte Dos", (estado.arriba as? PantallaCine.Ficha)?.titulo?.nombre, "el mejor no se repite en la fila")
        boton(Boton.B, Boton.Abajo); assertEquals("${FilasBuscar.Series}:0", donde)
        boton(Boton.Vista, Boton.B); assertNull(estado.arriba, "Vista abre las opciones del título")
        boton(Boton.Arriba, Boton.Arriba); assertEquals(FilasBuscar.Mejor, foco.fila, "se sube al mejor resultado, no a las personas")
        // las pestañas de lo encontrado
        boton(Boton.Arriba); assertEquals("${FilasBuscar.Tipos}:0", donde)
        boton(Boton.Derecha, Boton.A, Boton.Abajo)
        assertEquals(FilasBuscar.Resultados, foco.fila); assertEquals(5, foco.filas.single { it.clave == FilasBuscar.Resultados }.cantidad)
        hasta(FilasBuscar.Tipos, Boton.Arriba)
        boton(Boton.Derecha, Boton.Derecha, Boton.A, Boton.Abajo)
        assertEquals(FilasBuscar.Personas, foco.fila)
    }

    @Test fun losFiltrosDeLosResultados() = enBuscar("dune") {
        assertTrue(motor.pedidos.none { it.startsWith("datos:") }, "los datos de cada título no se leen hasta que hacen falta")
        boton(Boton.Y)
        assertEquals("${FilasBuscar.Filtros}:0:0", donde)
        assertTrue(motor.pedidos.any { it.startsWith("datos:") })
        // el año: el segundo de la lista (el primero es «Todos»)
        boton(Boton.A, Boton.Abajo, Boton.A)
        assertEquals(2024, estado.buscar.anio)
        estado.buscar.quitar(); cuadros(2)
        foco.enfocar("${FilasBuscar.Filtros}:0", 1)
        boton(Boton.A, Boton.Abajo, Boton.Abajo, Boton.A)
        assertEquals("Ciencia ficción", estado.buscar.genero)
        val c = foco.filas.last { it.clave.startsWith(FilasBuscar.Filtros) }
        assertEquals(1, foco.filas.single { it.clave == FilasBuscar.Series }.cantidad.coerceAtMost(1))
        // «Quitar filtros» es el último
        foco.enfocar(c.clave, c.cantidad - 1); boton(Boton.A)
        assertFalse(estado.buscar.hayFiltros)
        // ninguno pasa: se dice, y se puede volver a los filtros
        estado.buscar.minimo = 9; estado.buscar.tipo = FiltroBuscar.Peliculas; cuadros(3)
        assertFalse(foco.filas.any { it.clave == FilasBuscar.Resultados })
        boton(Boton.X, Boton.Y); assertEquals(FilasBuscar.Filtros, FilasBuscar.de(foco.fila))
        // se quedan al abrir una ficha y volver
        estado.abrirFicha(MuestraCine.dune); cuadros(2); boton(Boton.B)
        assertEquals(9, estado.buscar.minimo)
    }

    @Test fun loQueFiltraCadaFiltro() {
        fun t(n: String, anio: String?, nota: String?, vararg g: String) = TituloCine(n, "movie", n, anio = anio, calificacion = nota, generos = g.toList())
        val l = listOf(t("a", "2021", "8.0", "Drama"), t("b", "2019–2023", "6,9", "Drama", "Terror"), t("c", null, null))
        val f = FiltrosBuscar()
        fun quedan() = f.aplicar(l).joinToString("") { it.id }
        assertEquals("abc", quedan())
        f.anio = 2019; assertEquals("b", quedan(), "la serie, por el año en que empezó")
        f.quitar(); f.minimo = 7; assertEquals("a", quedan(), "sin calificación no pasa")
        f.minimo = 6; f.genero = "Terror"; assertEquals("b", quedan())
        f.quitar(); assertEquals("abc", quedan())
        // el mejor: el que se llama igual, aunque su catálogo no lo ponga primero
        fun m(n: String, tipo: String, anio: String) = TituloCine("$n$anio", tipo, n, anio = anio)
        assertEquals("Arcane2021", mejorResultado("arcane", listOf(m("Arcane Sorcerer", "movie", "1996"), m("Arcane", "movie", "2010"), m("Arcane", "series", "2021")))?.id)
        assertEquals("Shōgun2024", mejorResultado("shogun", listOf(m("Shōgun", "series", "2024"), m("Shogun Assassin", "movie", "1980")))?.id, "sin acentos")
        assertNull(mejorResultado("x", emptyList()))
    }

    @Test fun lasRecientesYDescubrir() = enBuscar {
        hasta(FilasBuscar.renglon(FilasBuscar.Recientes, 0), Boton.Abajo)
        hasta(FilasBuscar.renglon(FilasBuscar.Filtros, 0), Boton.Abajo)
        // sin nada escrito, los filtros son los del catálogo
        foco.enfocar(foco.fila!!, 2); boton(Boton.A)
        boton(Boton.Abajo, Boton.A)
        assertTrue("descubrirGenero:Acción" in motor.pedidos, "el chip abre su menú: ${motor.pedidos}")
        boton(Boton.X)
        assertEquals(FilasBuscar.Descubrir, foco.fila)
        boton(Boton.Abajo, Boton.Abajo); cuadros(3)
        assertTrue("masDescubrir" in motor.pedidos || !MuestraCine.descubrir.hayMas)
        boton(Boton.A)
        assertTrue(estado.arriba is PantallaCine.Ficha)
        boton(Boton.B, Boton.B)
        assertEquals(FilasBuscar.Letras, FilasBuscar.de(foco.fila), "B: al teclado")
        hasta(FilasBuscar.renglon(FilasBuscar.Recientes, 0), Boton.Abajo)
        val ultimo = foco.filas.last { it.clave.startsWith(FilasBuscar.Recientes) }
        foco.enfocar(ultimo.clave, ultimo.cantidad - 1); boton(Boton.A)
        assertTrue("borrarBusquedas" in motor.pedidos)
        assertFalse(foco.filas.any { it.clave.startsWith(FilasBuscar.Recientes) })
    }

    // ───────────── Biblioteca ─────────────

    @Test fun laBibliotecaSeOrdenaSeFiltraYAbreSusPaginas() = conCine(preparar = { it.pestana = PestanaCine.Biblioteca }) {
        val rejilla = foco.filas.last().clave
        assertEquals(rejilla, foco.fila, "empieza en los títulos: $donde")
        boton(Boton.Abajo, Boton.Derecha, Boton.A)
        assertEquals(MuestraCine.biblioteca.titulos[8].nombre, (estado.arriba as? PantallaCine.Ficha)?.titulo?.nombre, "la rejilla tiene 7 columnas")
        boton(Boton.B)
        // X: en qué va
        boton(Boton.X)
        repeat(12) { boton(Boton.Abajo) }
        boton(Boton.A)
        assertTrue(motor.pedidos.any { it.startsWith("estado:") && it.endsWith(":${EstadoBiblioteca.Abandonado}") }, "${motor.pedidos}")
        // de la rejilla a los chips de filtros y a los de arriba
        val filas = foco.filas.map { it.clave }
        assertEquals(4, filas.size, "pestañas, páginas, filtros y títulos: $filas")
        hasta(filas[2], Boton.Arriba)
        foco.enfocar(filas[2], 0)
        boton(Boton.A, Boton.Abajo, Boton.A)
        assertEquals(OrdenBibliotecaCine.Nombre, estado.biblioteca.orden)
        hasta(filas[1], Boton.Arriba)
        repeat(4) { boton(Boton.Derecha) }
        boton(Boton.A)
        assertEquals(PantallaCine.Descargas, estado.arriba, "el último chip: las descargas")
        boton(Boton.B)
        assertNull(estado.arriba)
        boton(Boton.Izquierda, Boton.A)
        assertEquals(PantallaCine.Colecciones, estado.arriba)
    }

    // ───────────── Calendario ─────────────

    private fun conCalendario(ahora: String = "2026-12-21T18:00:00Z", cuerpo: EscenaCine.() -> Unit) =
        conCine(calendario = calendarioDe(FuentesFalsas.ejemplo(), ahora), preparar = { it.pestana = PestanaCine.Calendario }, cuerpo = cuerpo)

    private val EscenaCine.dia get() = "${estado.calendario.dia ?: calendario.hoy}"
    private val EscenaCine.mesVisto get() = "${estado.calendario.mes ?: java.time.YearMonth.from(calendario.hoy)}"
    private val mes = com.aio.cine.calendario.FilasCalendario.Mes
    private val panel = com.aio.cine.calendario.FilasCalendario.Panel
    private val cabecera = com.aio.cine.calendario.FilasCalendario.Cabecera

    @Test fun elCalendarioSeRecorrePorDiasSemanasYMeses() = conCalendario {
        assertEquals("$mes:20", donde, "empieza en hoy, lunes 21")
        boton(Boton.Derecha); assertEquals("2026-12-22", dia)
        boton(Boton.Abajo); assertEquals("2026-12-29", dia)
        boton(Boton.Abajo); assertEquals("2026-12-29", dia, "abajo de la última semana no hay nada")
        boton(Boton.Arriba, Boton.Arriba, Boton.Arriba, Boton.Arriba); assertEquals("2026-12-01", dia)
        boton(Boton.Arriba); assertEquals(cabecera, foco.fila, "arriba de la primera semana, los botones")
        boton(Boton.Abajo); assertEquals("$mes:0", donde, "y abajo se regresa al mismo día")
        boton(Boton.RB); assertEquals("2027-01", mesVisto, "RB: el mes que sigue")
        assertEquals(PestanaCine.Calendario, estado.pestana)
        repeat(9) { boton(Boton.LB) }
        assertEquals("2026-11", mesVisto, "hasta un mes atrás")
        boton(Boton.Y); assertEquals("2026-12-21", dia, "Y regresa a hoy")
    }

    @Test fun delDiaALaListaDeProximosYDeRegreso() = conCalendario {
        boton(Boton.A)
        assertEquals(panel, foco.fila)
        val x = calendario.datos.estrenos[foco.indice(panel)]
        assertEquals("2026-12-21", "${x.dia}", "A va a los estrenos de ese día")
        boton(Boton.Abajo); cuadros(3)
        val y = calendario.datos.estrenos[foco.indice(panel)]
        assertEquals("${y.dia}", dia, "el mes acompaña a la lista")
        boton(Boton.B)
        assertEquals(mes, foco.fila, "B regresa al día del estreno")
        assertEquals("${y.dia}", dia)
        assertEquals(0, salidas)
        // a la derecha del sábado, la lista
        while (java.time.LocalDate.parse(dia).dayOfWeek != java.time.DayOfWeek.SATURDAY) boton(Boton.Derecha)
        boton(Boton.Derecha)
        assertEquals(panel, foco.fila)
        boton(Boton.Izquierda)
        assertEquals(mes, foco.fila)
    }

    @Test fun cadaEstrenoAbreSuFichaEnSuEpisodio() = conCalendario {
        boton(Boton.A)
        val x = calendario.datos.estrenos[foco.indice(panel)]
        boton(Boton.A)
        val f = estado.arriba as? PantallaCine.Ficha
        assertEquals(x.id, f?.id)
        assertEquals(x.temporada to x.episodio, f?.temporada to f?.episodio)
        boton(Boton.B)
        assertEquals(panel, foco.fila, "y al regresar sigue en él")
    }

    @Test fun losFiltrosDelCalendario() = conCalendario {
        val todos = foco.filas.last().cantidad
        boton(Boton.X)
        assertEquals(FiltroCalendario.Series, estado.calendario.filtro)
        val series = foco.filas.last().cantidad
        boton(Boton.X)
        assertEquals(FiltroCalendario.Peliculas, estado.calendario.filtro)
        assertEquals(todos, series + foco.filas.last().cantidad)
        boton(Boton.X)
        assertEquals(FiltroCalendario.Todo, estado.calendario.filtro)
        // con el botón de arriba
        hasta(cabecera, Boton.Arriba)
        assertEquals("$cabecera:2", donde)
        boton(Boton.A, Boton.Abajo, Boton.A)
        assertEquals(FiltroCalendario.Series, estado.calendario.filtro)
        boton(Boton.Derecha, Boton.A)
        assertEquals(PantallaCine.Sugerencias, estado.arriba, "el de agregar abre lo que está por estrenarse")
    }

    @Test fun elCalendarioVacioNoAtoraElEnfoque() = conCine(preparar = { it.pestana = PestanaCine.Calendario }) {
        assertEquals(mes, foco.fila)
        boton(Boton.A, Boton.X, Boton.Y)
        repeat(7) { boton(Boton.Derecha) }
        assertEquals(mes, foco.fila)
        hasta(FilaPestanas, Boton.Arriba)
    }

    // ───────────── Fuentes, colecciones, descargas y complementos ─────────────

    @Test fun lasFuentes() = conCine(preparar = { it.abrir(PantallaCine.Fuentes(1)) }) {
        assertEquals("$FilaFuentes:0", donde)
        boton(Boton.RT)
        assertTrue("filtrar:torrentio" in motor.pedidos, "${motor.pedidos}")
        boton(Boton.Arriba)
        assertEquals(FilaGrupos, foco.fila)
        boton(Boton.Abajo, Boton.Abajo)
        assertEquals("$FilaFuentes:1", donde)
        boton(Boton.A)
        assertTrue(estado.arriba is PantallaCine.Reproductor)
        assertTrue("elegir:1" in motor.pedidos)
    }

    @Test fun laFuenteSugeridaDicePorQue() = conCine(preparar = { it.abrir(PantallaCine.Fuentes(1)) }) {
        val f = motor.fuentes
        motor.fuentes = f.copy(motivoSugerida = "No hay 4K en español latino. La mejor: 1080p en español latino.", fuentes = f.fuentes.mapIndexed { i, x -> if (i == 0) x.copy(destacadas = listOf("Sugerida") + x.destacadas) else x })
        esperar(900)
        assertEquals("$FilaFuentes:0", donde, "el enfoque está en la sugerida")
        guardar(File("build/aio-capturas/CineFuentesSugerida.png"))
        motor.fuentes = f.copy(preparando = true, mensajePreparando = "Buscando la mejor fuente…", motivoSugerida = null)
        esperar(500)
        guardar(File("build/aio-capturas/CineBuscandoFuente.png"))
    }

    @Test fun siNoHayLoPedidoSeDiceYSeOfreceOtraCosa() = conCine(preparar = { it.abrirFicha(MuestraCine.dune); it.abrir(PantallaCine.Fuentes(1)) }) {
        val f = motor.fuentes
        motor.fuentes = f.copy(preparando = true, mensajePreparando = "Buscando 4K Latino…", grupos = f.grupos.mapIndexed { i, g -> g.copy(cargando = i > 2) }); esperar(400)
        guardar(java.io.File("build/aio-capturas/CineBuscandoObjetivo.png"))
        var pedida: String? = null
        fun a(t: String) = AlternativaCine(t, "3 fuentes") { pedida = t }
        motor.fuentes = f.copy(sinCoincidencia = SinCoincidenciaCine("No hay 4K en Latino", "Esto es lo más parecido que encontraron tus complementos:", listOf(a("4K Inglés"), a("1080p Latino")))); esperar(400)
        assertEquals("alternativas:0", donde)
        guardar(java.io.File("build/aio-capturas/CineSinCoincidencia.png"))
        assertNull(pedida, "nada se reproduce sin preguntar")
        boton(Boton.Abajo, Boton.A)
        assertEquals("1080p Latino", pedida)
        boton(Boton.Abajo, Boton.A); cuadros(3)
        assertEquals("$FilaFuentes:0", donde, "«Elegir la fuente» enseña la lista")
        boton(Boton.A)
        assertTrue(motor.pedidos.last().startsWith("elegir:"))
        estado.volver(); cuadros(2)
        boton(Boton.B)
        assertTrue(estado.arriba is PantallaCine.Ficha)
    }

    @Test fun mientrasBuscaBCancela() = conCine(MotorCineMuestra().apply { fuentes = fuentes.copy(preparando = true, mensajePreparando = "Buscando 4K Latino…") }, preparar = { it.abrirFicha(MuestraCine.dune) }) {
        boton(Boton.Abajo, Boton.A)
        assertTrue(estado.arriba is PantallaCine.Fuentes)
        boton(Boton.A); assertTrue(estado.arriba is PantallaCine.Fuentes, "A no hace nada mientras busca")
        boton(Boton.B)
        assertTrue(estado.arriba is PantallaCine.Ficha)
        assertEquals("${FilasFicha.Rapidos}:0", donde)
    }

    @Test fun lasFuentesNuevasDeArribaEsperanAQueSubas() = conCine(preparar = { it.abrir(PantallaCine.Fuentes(1)) }) {
        boton(Boton.Abajo)
        assertEquals("$FilaFuentes:1", donde)
        val antes = motor.fuentes.fuentes
        val nuevas = (0..2).map { com.aio.cine.FuenteCine(it, "MediaFusion", "Nueva $it", clave = "n$it") } + antes.map { it.copy(id = it.id + 3, clave = it.clave) }
        motor.fuentes = motor.fuentes.copy(fuentes = nuevas)
        cuadros(3)
        assertEquals("$FilaFuentes:1", donde, "la lista no se mueve bajo el enfoque")
        boton(Boton.A)
        assertTrue("elegir:4" in motor.pedidos, "A reproduce la que se ve (ya cambió de lugar): ${motor.pedidos}")
        boton(Boton.B); while (estado.arriba is PantallaCine.Reproductor) estado.volver()
        cuadros(3)
        boton(Boton.Arriba, Boton.Arriba)
        assertEquals(FilaGrupos, foco.fila)
        boton(Boton.Abajo, Boton.A)
        assertEquals("elegir:0", motor.pedidos.last { it.startsWith("elegir:") }, "al subir entran las nuevas: ${motor.pedidos}")
    }

    @Test fun elCirculoVuelveABuscarLasFuentes() = conCine(preparar = { it.abrir(PantallaCine.Fuentes(1)) }) {
        boton(Boton.Arriba)
        assertEquals("$FilaGrupos:1", donde, "se entra a la píldora elegida")
        boton(Boton.Izquierda, Boton.A)
        assertTrue("recargar" in motor.pedidos, "${motor.pedidos}")
        boton(Boton.Derecha, Boton.Derecha, Boton.A)
        assertTrue("filtrar:torrentio" in motor.pedidos, "${motor.pedidos}")
    }

    @Test fun complementosASostenidaYElMouseLosMueven() = conCine(preparar = { it.abrir(PantallaCine.Complementos) }) {
        fun evento(b: Boton, t: com.aio.entrada.TipoEvento) { d.enviar(com.aio.entrada.EventoEntrada(b, t, com.aio.entrada.Aparato.Control)); cuadros(2) }
        repeat(12) { if (estado.moviendo == null) { boton(Boton.Abajo); boton(Boton.X) } }
        boton(Boton.B)
        val primero = motor.urls()[0]
        evento(Boton.A, com.aio.entrada.TipoEvento.Pulsar); evento(Boton.Abajo, com.aio.entrada.TipoEvento.Pulsar)
        assertEquals(true, estado.moviendo?.sostenido)
        evento(Boton.A, com.aio.entrada.TipoEvento.Soltar)
        assertNull(estado.moviendo)
        assertEquals(primero, motor.urls()[1], "${motor.pedidos}")
        // con el mouse: el segundo, hasta arriba
        fun raton(t: androidx.compose.ui.input.pointer.PointerEventType, y: Float, abajo: Boolean) {
            escena.sendPointerEvent(t, androidx.compose.ui.geometry.Offset(300f, y), buttons = androidx.compose.ui.input.pointer.PointerButtons(isPrimaryPressed = abajo), button = androidx.compose.ui.input.pointer.PointerButton.Primary)
            cuadros(2)
        }
        // la fila que se ve en y=480: se lleva 70 más arriba, un lugar
        val antes = motor.urls()
        raton(androidx.compose.ui.input.pointer.PointerEventType.Press, 480f, true)
        for (k in 1..14) raton(androidx.compose.ui.input.pointer.PointerEventType.Move, 480f - k * 5f, true)
        guardar(java.io.File("build/aio-capturas/CineComplementosArrastrando.png"))
        val m = assertNotNull(estado.moviendo)
        assertEquals(m.desde - 1, m.hasta)
        raton(androidx.compose.ui.input.pointer.PointerEventType.Release, 410f, false)
        assertEquals(antes[m.desde], motor.urls()[m.desde - 1])
        assertNull(estado.moviendo)
    }

    @Test fun complementosXMueveConLaCrucetaYLaSueltaOLaCancela() = conCine(preparar = { it.abrir(PantallaCine.Complementos) }) {
        repeat(12) { if (estado.moviendo == null) { boton(Boton.Abajo); boton(Boton.X) } }
        val m = assertNotNull(estado.moviendo, "se llega a un complemento con la cruceta")
        boton(Boton.Abajo)
        assertEquals(m.desde + 1, estado.moviendo?.hasta)
        boton(Boton.B)
        assertNull(estado.moviendo, "B solo cancela")
        assertTrue(motor.pedidos.none { it.startsWith("mover:") })
        assertEquals(PantallaCine.Complementos, estado.arriba)
        boton(Boton.X, Boton.Abajo, Boton.A)
        assertTrue("mover:${m.desde}:${m.desde + 1}" in motor.pedidos, "${motor.pedidos}")
        repeat(3) { boton(Boton.B) }
        assertNull(estado.arriba)
    }

    @Test fun descargasXPideConfirmarYEliminaYAbreLaFicha() = conCine(preparar = { it.abrir(PantallaCine.Descargas) }) {
        repeat(6) { if (motor.pedidos.isEmpty()) { boton(Boton.Abajo); boton(Boton.A) } }
        assertTrue(motor.pedidos.isNotEmpty(), "A en una descarga la pausa, la reanuda o la reproduce")
        while (estado.arriba is PantallaCine.Reproductor) estado.volver()
        cuadros(2)
        boton(Boton.X)
        assertTrue(motor.pedidos.none { it.startsWith("eliminar:") })
        assertNotNull(estado.aviso)
        boton(Boton.X)
        assertTrue(motor.pedidos.any { it.startsWith("eliminar:") })
        boton(Boton.Y)
        assertTrue(estado.arriba is PantallaCine.Ficha)
    }

    @Test fun coleccionesYAbreLaVentanaYBLaCierra() = conCine(preparar = { it.abrir(PantallaCine.Colecciones) }) {
        boton(Boton.Y)
        assertEquals("", estado.importarColecciones)
        boton(Boton.B)
        assertNull(estado.importarColecciones)
        assertEquals(PantallaCine.Colecciones, estado.arriba)
    }

    // ───────────── Sonidos ─────────────

    @Test fun cadaMovimientoSuenaYElegirYVolverSuenanMasSuave() = conCine {
        fun suenan(vararg b: Boton): Pair<Int, SonidosNavegacion.Momento?> { val antes = SonidosNavegacion.pedidos; boton(*b); return SonidosNavegacion.pedidos - antes to SonidosNavegacion.ultimo }
        assertEquals(2 to SonidosNavegacion.Momento.Mover, suenan(Boton.Abajo, Boton.Derecha))
        assertEquals(1 to SonidosNavegacion.Momento.Elegir, suenan(Boton.A))
        assertEquals(1 to SonidosNavegacion.Momento.Atras, suenan(Boton.B))
        assertEquals(1 to SonidosNavegacion.Momento.Mover, suenan(Boton.RT), "cambiar de pestaña")
        boton(Boton.LT)
        assertEquals(1, suenan(*Array(30) { Boton.Izquierda }).first, "contra el borde ya no suena")
    }
}
