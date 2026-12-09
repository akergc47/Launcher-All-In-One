package com.aio.juegos

import com.aio.juegos.motor.AlmacenArchivo
import com.aio.juegos.motor.DownloadSource
import com.aio.juegos.motor.InfoSteam
import com.aio.juegos.motor.LecturaCatalogo
import com.aio.juegos.motor.OfertaTienda
import com.aio.juegos.motor.PreciosJuego
import com.aio.juegos.motor.SourceEntry
import com.aio.juegos.motor.SourceTrust
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lo que Descubrir lee de Steam, SteamSpy, CheapShark y Frankfurter, y cómo arma el catálogo (sin red). */
class DescubrirTest {
    @Test fun fechasDeSteam() {
        assertEquals(LocalDate.of(2025, 4, 24), LecturaCatalogo.fechaSteam("24 ABR 2025"))
        assertEquals(LocalDate.of(2025, 4, 24), LecturaCatalogo.fechaSteam("24 abr. 2025"))
        assertEquals(LocalDate.of(2025, 4, 24), LecturaCatalogo.fechaSteam("Apr 24, 2025"))
        assertEquals(LocalDate.of(2020, 12, 4), LecturaCatalogo.fechaSteam("4 DIC 2020"))
        assertEquals(LocalDate.of(2024, 8, 13), LecturaCatalogo.fechaSteam("13 de agosto de 2024"))
        assertNull(LecturaCatalogo.fechaSteam("2025"))
        assertNull(LecturaCatalogo.fechaSteam("Próximamente"))
    }

    @Test fun buscaElJuegoCorrectoEnSteam() {
        val r = JSONObject(
            """{"total":3,"items":[{"type":"app","name":"Hades","id":1145360},{"type":"app","name":"Hades II","id":1145350},
               {"type":"app","name":"Hades II Soundtrack","id":2}]}""",
        )
        assertEquals("1145350", LecturaCatalogo.mejorCoincidencia(r, "Hades II")?.first)
        assertNull(LecturaCatalogo.mejorCoincidencia(r, "Balatro"), "si nada se parece, no se adivina")
    }

    @Test fun leeLosDetallesYElPrecioEnPesos() {
        val r = JSONObject(
            """{"1903340":{"success":true,"data":{"name":"Clair Obscur: Expedition 33","is_free":false,
               "short_description":"Un RPG &amp; <b>más</b>",
               "genres":[{"id":"1","description":"Acción"},{"id":"3","description":"Rol"}],
               "categories":[{"id":2,"description":"Un jugador"},{"id":39,"description":"Cooperativo en pantalla compartida"},{"id":1,"description":"Multijugador"}],
               "release_date":{"coming_soon":false,"date":"24 ABR 2025"},
               "price_overview":{"currency":"MXN","initial":69900,"final":55900,"discount_percent":20}}}}""",
        )
        val i = LecturaCatalogo.detalles(r, "1903340")!!
        assertEquals("Clair Obscur: Expedition 33", i.nombre)
        assertEquals(setOf(1, 3), i.generos)
        assertEquals(55900, i.precioCentavos)
        assertEquals(20, i.descuento)
        assertEquals(LocalDate.of(2025, 4, 24), i.lanzamiento)
        assertEquals("Un RPG & más", i.descripcion)
        assertEquals(setOf(GeneroJuego.Accion, GeneroJuego.RPG), VistaCatalogo.generos(i))
        assertEquals(setOf(TipoJuego.UnJugador, TipoJuego.CoopLocal, TipoJuego.Cooperativo, TipoJuego.Multijugador), VistaCatalogo.tipos(i))
        // otra moneda no se toma como pesos
        val usd = JSONObject(r.toString().replace("\"MXN\"", "\"USD\""))
        assertNull(LecturaCatalogo.detalles(usd, "1903340")!!.precioCentavos)
        // se guarda y se lee igual
        assertEquals(i, InfoSteam.fromJson(i.toJson()))
    }

    @Test fun precioMasBajoEnPesos() {
        val tiendas = LecturaCatalogo.tiendas(
            JSONArray("""[{"storeID":"1","storeName":"Steam"},{"storeID":"7","storeName":"GOG"},{"storeID":"11","storeName":"Humble Store"},{"storeID":"15","storeName":"Fanatical"}]"""),
        )
        assertEquals(mapOf("7" to "GOG", "11" to "Humble", "15" to "Fanatical"), tiendas)
        val ofertas = LecturaCatalogo.ofertas(
            JSONObject("""{"deals":[{"storeID":"1","price":"39.99","retailPrice":"49.99","savings":"20","dealID":"a"},
                {"storeID":"7","price":"29.99","retailPrice":"49.99","savings":"40.008","dealID":"b"},
                {"storeID":"15","price":"34.10","retailPrice":"49.99","savings":"31.8","dealID":"c"}]}"""),
            tiendas,
        )
        assertEquals(listOf("GOG", "Fanatical"), ofertas.map { it.tienda }, "Steam va en pesos exactos, no por CheapShark")
        val cambio = LecturaCatalogo.tipoCambio(JSONObject("""{"amount":1.0,"base":"USD","date":"2026-12-08","rates":{"MXN":18.5}}"""))
        assertEquals(18.5, cambio)
        val info = InfoSteam(appId = "1", nombre = "X", precioCentavos = 69900)
        val p = LecturaCatalogo.masBajo(info, PreciosJuego(ofertas), cambio)!!
        assertEquals("GOG", p.tienda)
        assertEquals("$ 555", LecturaCatalogo.pesos(p.pesos))
        assertTrue(p.enOferta)
        // sin tipo de cambio solo cuenta Steam
        assertEquals("Steam", LecturaCatalogo.masBajo(info, PreciosJuego(ofertas), null)!!.tienda)
        assertEquals("$ 1,299", LecturaCatalogo.pesos(1299.0))
        assertEquals("Gratis", LecturaCatalogo.pesos(0.0))
        assertEquals(PreciosJuego(ofertas, 5L), PreciosJuego.fromJson(PreciosJuego(ofertas, 5L).toJson()))
        assertEquals("https://www.cheapshark.com/redirect?dealID=b", OfertaTienda("GOG", 1.0, 1.0, 0, "b").enlace)
    }

    @Test fun nombresYClavesDeLasFuentes() {
        assertEquals("Hades II", NombresCatalogo.nombre("Hades II (v1.0 + Bonus)"))
        assertEquals("Hollow Knight: Silksong", NombresCatalogo.nombre("Hollow Knight: Silksong v1.0.28324 - FitGirl Repack"))
        assertEquals("Elden Ring", NombresCatalogo.nombre("Elden Ring [DODI Repack]"))
        assertEquals(NombresCatalogo.clave("Hades II [FitGirl Repack]"), NombresCatalogo.clave("Hades II (v1.0) - DODI Repack"))
        assertTrue(NombresCatalogo.clave("Hades") != NombresCatalogo.clave("Hades II"))
        assertEquals(NombresCatalogo.clave("Cyberpunk 2077"), NombresCatalogo.clave("Cyberpunk 2077 Ultimate Edition"))
        assertEquals("rune", NombresCatalogo.clave("Rune"), "un nombre que es igual a un grupo no se borra")
        assertEquals("46 GB", NombresCatalogo.peso(46L * 1024 * 1024 * 1024))
        assertEquals("0.3 GB", NombresCatalogo.peso(322_122_547L))
        assertEquals("Versión portable · v1.10", VistaCatalogo.tituloVersion("Elden Ring v1.10 [Portable]"))
        assertEquals("Versión completa", VistaCatalogo.tituloVersion("Balatro"))
    }

    @Test fun juntaLasEntradasDelMismoJuego() {
        val f1 = DownloadSource("f1", "Mi fuente 1", null, trust = SourceTrust.UNKNOWN)
        val f2 = DownloadSource("f2", "Mi fuente 2", null, favorite = true, trust = SourceTrust.TRUSTED)
        val entradas = listOf(
            SourceEntry("f1", "Hades II [FitGirl Repack]", listOf("magnet:?xt=urn:btih:1"), uploadMs = 10, sizeBytes = 10L shl 30),
            SourceEntry("f2", "Hades II (v1.0) - DODI Repack", listOf("https://ejemplo.com/a.zip"), uploadMs = 20, sizeBytes = 9L shl 30),
            SourceEntry("f2", "Hades II Update v1.1", listOf("https://ejemplo.com/u.zip"), uploadMs = 30),
            SourceEntry("f1", "Balatro", listOf("magnet:?xt=urn:btih:2"), uploadMs = 5),
        )
        val c = MotorDescubrir.agrupar(entradas, mapOf("f1" to f1, "f2" to f2)).associateBy { it.nombre }
        assertEquals(setOf("Hades II", "Balatro"), c.keys, "las actualizaciones sueltas no son otro juego")
        val h = c.getValue("Hades II")
        assertEquals(listOf("Mi fuente 2", "Mi fuente 1"), h.fuentes.map { it.name }, "la fuente favorita primero")
        assertEquals(9L shl 30, h.bytes)
        assertEquals(20, h.agregadoMs)
        val d = VistaCatalogo.descarga(h, null, "D:\\Juegos", ahora = 20 + 2 * 86_400_000L)
        assertEquals(EstadoFuente.Favorita, d.opciones[0].estado)
        assertEquals(EstadoFuente.SinVerificar, d.opciones[1].estado)
        assertTrue(d.opciones[0].rapida && !d.opciones[1].rapida, "enlace directo vs. torrent")
        assertEquals("Carpeta: D:\\Juegos\\Hades II", d.carpeta)
        assertTrue(d.opciones[0].detalle.endsWith("Actualizado hace 2 días"), d.opciones[0].detalle)
    }

    private fun tarjeta(nombre: String, gb: Double?, generos: Set<GeneroJuego> = emptySet(), precio: Double? = null, fuentes: List<String> = listOf("F1")) =
        TarjetaDescubrir(nombre, nombre, "", Color.Gray, fuentes.map { FuenteJuego(it) }, pesoGb = gb, generos = generos, precioMxn = precio)

    @Test fun filtrosYOrdenDeDescubrir() {
        val todas = listOf(
            tarjeta("Pokémon Legends", 12.0, setOf(GeneroJuego.RPG), 999.0),
            tarjeta("Ábaco", 0.5, setOf(GeneroJuego.Indie), 0.0),
            tarjeta("Zeta", 120.0, setOf(GeneroJuego.Accion), 1200.0, listOf("F1", "F2")),
            tarjeta("Beta", null),
        )
        val e = EstadoDescubrir()
        assertEquals(listOf("Ábaco", "Beta", "Pokémon Legends", "Zeta"), e.aplicar(todas).map { it.nombre }, "A–Z con acentos en su lugar")
        e.busqueda = "pokemon"
        assertEquals(listOf("Pokémon Legends"), e.aplicar(todas).map { it.nombre }, "buscar sin acentos")
        e.busqueda = ""
        e.pesos = setOf(PesoJuego.Menos10, PesoJuego.De10a30)
        assertEquals(listOf("Ábaco", "Pokémon Legends"), e.aplicar(todas).map { it.nombre }, "sin peso conocido no entra")
        e.generos = setOf(GeneroJuego.RPG, GeneroJuego.Accion)
        assertEquals(listOf("Pokémon Legends"), e.aplicar(todas).map { it.nombre })
        assertEquals(2, e.cuantosFiltros())
        e.quitarFiltros()
        e.precios = setOf(PrecioJuego.Gratis, PrecioJuego.Mas1000)
        assertEquals(listOf("Ábaco", "Zeta"), e.aplicar(todas).map { it.nombre })
        e.quitarFiltros()
        e.orden = OrdenDescubrir.MasFuentes
        assertEquals("Zeta", e.aplicar(todas).first().nombre)
        e.orden = OrdenDescubrir.PesoMenor
        assertEquals(listOf("Ábaco", "Pokémon Legends", "Zeta", "Beta"), e.aplicar(todas).map { it.nombre }, "sin peso al final")
        e.moverOrden(1)
        assertEquals(OrdenDescubrir.PesoMayor, e.orden)
        val hoy = LocalDate.of(2026, 6, 1)
        assertEquals("2026", LanzamientoJuego.EsteAnio.titulo(hoy))
        assertEquals("2020–2024", LanzamientoJuego.AniosAntes.titulo(hoy))
        assertTrue(LanzamientoJuego.Recientes.incluye(LocalDate.of(2026, 5, 1), hoy))
        assertTrue(LanzamientoJuego.Proximos.incluye(LocalDate.of(2026, 9, 1), hoy))
        assertEquals("9 870", numeroConEspacios(9870))
    }

    @Test fun filtroDeFuentesEnLaDescarga() {
        val o = listOf(
            OpcionDescarga("a", "A", "", "", EstadoFuente.SinVerificar, 28.0, confianza = 1),
            OpcionDescarga("b", "B", "", "", EstadoFuente.Favorita, 46.0, espanol = true, confianza = 13),
            OpcionDescarga("c", "C", "", "", EstadoFuente.Disponible, 61.0, espanol = true, rapida = true, confianza = 3),
        )
        val e = EstadoDescarga()
        assertEquals(listOf("b", "c", "a"), e.aplicar(o).map { it.id }, "de fábrica: más confiables primero")
        assertEquals("Filtro: Más confiables", e.textoFiltro())
        e.alternar(FiltroFuente.Confiables); e.alternar(FiltroFuente.MenorTamano)
        assertEquals(listOf("a", "b", "c"), e.aplicar(o).map { it.id })
        e.alternar(FiltroFuente.Espanol)
        assertEquals(listOf("b", "c"), e.aplicar(o).map { it.id })
        e.alternar(FiltroFuente.Favoritas)
        assertEquals(listOf("b"), e.aplicar(o).map { it.id })
    }

    @Test fun ajustesEnArchivo() {
        val dir = Files.createTempDirectory("aio-almacen")
        val a = AlmacenArchivo(dir.resolve("Ajustes.json"))
        a.putString("x", "1")
        a.putString("y", "dos")
        a.putString("y", null)
        val b = AlmacenArchivo(dir.resolve("Ajustes.json"))
        assertEquals("1", b.getString("x"))
        assertNull(b.getString("y"))
    }

    @Test fun carpetasYEjecutableDeLoQueSeBaja() {
        val raiz = Files.createTempDirectory("aio-dl")
        val dl = MotorDescargas(raiz, AlmacenArchivo(raiz.resolve("Ajustes.json")))
        assertEquals("Bodycam", dl.nombreJuego("Bodycam (v1.4, preinstalado) · Mi fuente 1"))
        assertEquals("Bodycam", dl.nombreJuego("Bodycam – actualización 1.4 · Mi fuente 2"))
        assertEquals("Hades II", dl.nombreJuego("Hades II [FitGirl Repack] · FitGirl"))
        assertEquals(raiz.toString(), dl.carpetaJuegos, "de fábrica, los juegos van en la carpeta Juegos de AIO")
        assertEquals(2, dl.ajustes.maxConcurrent, "dos descargas a la vez de fábrica (como en la ilustración)")
        assertEquals("Juegos\\Hades II", com.aio.app.carpetaCorta(raiz.resolve("Juegos").resolve("Hades II").toString()))
        val juego = Files.createDirectories(raiz.resolve("Bodycam").resolve("Binaries"))
        Files.write(juego.resolve("Bodycam.exe"), ByteArray(5000))
        Files.write(juego.resolve("UnityCrashHandler64.exe"), ByteArray(9000))
        Files.write(raiz.resolve("Bodycam").resolve("unins000.exe"), ByteArray(9000))
        Files.createDirectories(raiz.resolve("Bodycam").resolve("_CommonRedist"))
        Files.write(raiz.resolve("Bodycam").resolve("_CommonRedist").resolve("dxwebsetup2.exe"), ByteArray(99000))
        assertEquals("Bodycam.exe", EjecutableJuego.buscar(raiz.resolve("Bodycam"))?.fileName.toString())
    }
}
