package com.aio.juegos

import com.aio.juegos.motor.HttpException
import com.aio.juegos.motor.JuegoTienda
import com.aio.juegos.motor.LecturaTienda
import com.aio.juegos.motor.RequisitosJuego
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.IOException
import java.nio.file.Files
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Descubrir: qué juego va en cada categoría, la ventana de 12 meses, lo guardado y lo que pasa sin internet. */
class TiendaDescubrirTest {
    private val hoy = LocalDate.of(2026, 12, 28)
    private fun j(
        id: Int, fecha: LocalDate? = LocalDate.of(2020, 5, 1), etiquetas: List<Int> = listOf(19), precio: Int? = 20_000, editor: String = "Un estudio", resenas: Int = 500, porcentaje: Int? = 85, descuento: Int = 0, adultos: Boolean = false,
    ) = JuegoTienda("$id", "Juego $id", fecha, etiquetas, porcentaje, resenas, precio, precio, descuento, editores = listOf(editor), fondo = "f$id", portada = "p$id", soloAdultos = adultos)

    private fun es(c: CategoriaTienda, x: JuegoTienda, ram: Int? = null) = ClasificarTienda.es(c, x, hoy, ram?.let { RequisitosJuego(it, null, 1) })

    @Test fun estrenosSonLosDeLosUltimosDoceMeses() {
        for ((f, si) in listOf(hoy to true, hoy.minusMonths(12) to true, hoy.minusMonths(12).minusDays(1) to false, hoy.plusDays(1) to false, LocalDate.of(2026, 1, 1) to true, null to false))
            assertEquals(si, es(CategoriaTienda.Estrenos, j(1, f)), "$f")
        // un 29 de febrero no se cae
        assertTrue(ClasificarTienda.estreno(j(1, LocalDate.of(2027, 2, 28)), LocalDate.of(2028, 2, 29)))
    }

    @Test fun lasDeEtiquetaLaPidenEntreLasQueMasPesan() {
        assertTrue(es(CategoriaTienda.FPS, j(1, etiquetas = listOf(19, 1663))))
        assertFalse(es(CategoriaTienda.FPS, j(1, etiquetas = (1..12).map { 5000 + it } + 1663)), "de paso tiene algo de FPS")
        assertTrue(es(CategoriaTienda.Estrategia, j(1, etiquetas = listOf(9)))); assertTrue(es(CategoriaTienda.RPG, j(1, etiquetas = listOf(122)))); assertTrue(es(CategoriaTienda.Carreras, j(1, etiquetas = listOf(699))))
        assertTrue(es(CategoriaTienda.Indie, j(1, etiquetas = listOf(19, 492)))); assertFalse(es(CategoriaTienda.Indie, j(1, etiquetas = listOf(492), editor = "Electronic Arts")))
    }

    @Test fun ligerosMandanLosRequisitosYSinEllosElEstilo() {
        val pixel = j(1, etiquetas = listOf(3964, 3871)); val realista = j(2, etiquetas = listOf(3871, 4175)); val otro = j(3, etiquetas = listOf(19))
        assertTrue(es(CategoriaTienda.Ligeros, pixel)); assertFalse(es(CategoriaTienda.Ligeros, realista)); assertFalse(es(CategoriaTienda.Ligeros, otro))
        assertFalse(es(CategoriaTienda.Ligeros, pixel, 8192), "pide 8 GB aunque sea pixelado")
        assertTrue(es(CategoriaTienda.Ligeros, realista, 4096)); assertTrue(es(CategoriaTienda.Ligeros, otro, 2048))
    }

    @Test fun tripleASaleDeQuienLoPublicaODeSuPrecio() {
        assertTrue(es(CategoriaTienda.TripleA, j(1, precio = 139_900, editor = "Ubisoft"))); assertTrue(es(CategoriaTienda.TripleA, j(1, precio = 0, editor = "Electronic Arts", resenas = 900_000)))
        assertTrue(es(CategoriaTienda.TripleA, j(1, precio = 120_000, editor = "NEOWIZ", resenas = 5_000)))
        assertFalse(es(CategoriaTienda.TripleA, j(1, precio = 359_499, resenas = 3)), "caro, pero nadie lo jugó"); assertFalse(es(CategoriaTienda.TripleA, j(1, precio = 1_339, editor = "Valve", resenas = 2_000)), "uno chico de una grande")
        assertFalse(es(CategoriaTienda.TripleA, j(1, precio = 139_900, editor = "Ubisoft", etiquetas = listOf(492)))); assertFalse(es(CategoriaTienda.TripleA, j(1, precio = 50_000, editor = "Eagle Games")), "«EA» no es cualquier nombre que empiece así")
    }

    @Test fun loDeAdultosYLosProgramasNoSalenEnNinguna() {
        for (c in CategoriaTienda.entries) for (x in listOf(j(1, hoy, listOf(492, 1663, 9, 122, 699, 3964), adultos = true), j(1, hoy, listOf(9130, 492, 3964)), j(1, hoy, listOf(87, 492, 3964)))) assertFalse(es(c, x, 2048), "$c")
    }

    private val respuesta = """{"response":{"metadata":{},"store_items":[
        {"item_type":0,"id":1,"success":1,"visible":true,"name":"Slay the Spire 2","appid":1,"type":0,"tagids":[1716,492],"categories":{"controller_categoryids":[28,57]},"content_descriptorids":[2,5],
         "reviews":{"summary_filtered":{"review_count":220172,"percent_positive":66}},"basic_info":{"short_description":"Un &quot;roguelike&quot;.","publishers":[{"name":"Mega Crit"}],"developers":[{"name":"Mega Crit"}]},
         "assets":{"asset_url_format":"steam/apps/1/${'$'}{FILENAME}?t=9","main_capsule":"a/capsule_616x353.jpg","library_capsule":"b/library_600x900.jpg","library_hero":"c/library_hero.jpg"},
         "release":{"steam_release_date":1772733048},"best_purchase_option":{"final_price_in_cents":"23200","original_price_in_cents":"29000","formatted_final_price":"Mex${'$'} 232.00","discount_pct":20}},
        {"success":1,"name":"Reedición","appid":2,"type":0,"content_descriptorids":[1,3],"is_free":true,"release":{"steam_release_date":1772733048,"original_release_date":1000000000}},
        {"success":1,"name":"Una demo","appid":3,"type":1},{"success":1,"name":"Oculto","appid":4,"type":0,"visible":false}]}}"""

    @Test fun seLeeLaRespuestaDeLaTiendaYSeGuardaIgual() {
        val (a, b) = LecturaTienda.juegos(JSONObject(respuesta)).also { assertEquals(2, it.size) }
        assertEquals(LocalDate.of(2026, 3, 5), a.lanzamiento); assertEquals(66, a.porcentaje); assertEquals(23200, a.precioCentavos); assertEquals(29000, a.precioNormal); assertEquals(20, a.descuento)
        assertEquals("Un \"roguelike\".", a.descripcion); assertTrue(a.conMando); assertFalse(a.soloAdultos); assertEquals("Roguelike · Indie", EtiquetaSteam.genero(a)); assertEquals("$ 232", a.precioTexto)
        assertEquals("https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/1/c/library_hero.jpg?t=9", a.fondo)
        assertEquals(2001, b.lanzamiento?.year, "vale su salida original, no la de la reedición"); assertTrue(b.soloAdultos); assertEquals("Gratis", b.precioTexto)
        assertEquals(listOf(a, b), listOf(a, b).map { JuegoTienda.fromJson(JSONObject(it.toJson().toString())) })
        val q = LecturaTienda.consulta(listOf(3964, 3871), 100, 50).getJSONObject("query")
        assertEquals("3871", q.getJSONObject("filters").getJSONArray("tagids_must_match").getJSONObject(0).getJSONArray("tagids").getString(1)); assertEquals(100, q.getInt("start"))
    }

    @Test fun seLeenLosRequisitosEnEspanolYEnIngles() {
        fun r(min: String) = LecturaTienda.requisitos(JSONObject().put("7", JSONObject().put("success", true).put("data", JSONObject().put("pc_requirements", JSONObject().put("minimum", min)))), "7", 5)
        assertEquals(RequisitosJuego(8192, 11264, 5), r("<strong>Mínimo:</strong><br><ul><li><strong>SO:</strong> Windows 10<br></li><li><strong>Memoria:</strong> 8 GB de RAM<br></li><li><strong>Gráficos:</strong> GTX 950 2 GB</li><li><strong>Almacenamiento:</strong> 11 GB de espacio disponible</li></ul>"))
        assertEquals(RequisitosJuego(512, 1536, 5), r("<li><strong>Memory:</strong> 512 MB RAM</li><li><strong>Storage:</strong> 1.5 GB available space</li>"))
        assertEquals(RequisitosJuego(null, null, 5), r("Cualquier PC"))
        assertEquals(RequisitosJuego(null, null, 5), LecturaTienda.requisitos(JSONObject("""{"7":{"success":true,"data":{"pc_requirements":[]}}}"""), "7", 5))
        assertNull(LecturaTienda.requisitos(JSONObject("""{"7":{"success":false}}"""), "7", 5))
    }

    private inner class Falsa : ProveedorTienda {
        var pedidos = 0; var falla: IOException? = null; var requisitosPedidos = 0
        override fun populares(etiquetas: List<Int>, desde: Int, cuantos: Int): List<JuegoTienda> {
            pedidos++; falla?.let { throw it }
            if (desde > 0) return emptyList()
            return (1..30).map { j(it, hoy.minusDays(it * 20L), etiquetas.ifEmpty { listOf(19) } + if (etiquetas.isEmpty()) emptyList() else listOf(19), precio = 139_900, editor = if (it % 2 == 0) "SEGA" else "Otro", resenas = 10) }
        }
        override fun buscar(texto: String): List<JuegoTienda> { falla?.let { throw it }; return listOf(j(1), j(2, adultos = true)) }
        override fun requisitos(appId: String): RequisitosJuego? { requisitosPedidos++; falla?.let { throw it }; return RequisitosJuego(if (appId.toInt() <= 5) 16_384 else 2_048, 500, ahora) }
    }
    private var ahora = hoy.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test fun loGuardadoValeDoceHorasYSirveSinInternet() = runBlocking<Unit> {
        val carpeta = Files.createTempDirectory("aio-tienda"); val p = Falsa(); val c = CategoriaTienda.Estrenos
        MotorTienda(carpeta, p) { ahora }.let { t ->
            t.ver(c); assertEquals(1, p.pedidos); assertNull(t.problema)
            assertEquals((1..18).map { "$it" }, t.listas[c]!!.map { it.appId }, "20 días entre uno y otro: 18 en 12 meses")
            // Triple A sale de la misma respuesta
            t.ver(CategoriaTienda.TripleA); assertEquals(1, p.pedidos); assertTrue(t.listas[CategoriaTienda.TripleA]!!.all { it.editores == listOf("SEGA") })
        }
        // otra sesión, a las 11 horas: del disco
        ahora += 11 * 3_600_000L
        MotorTienda(carpeta, p) { ahora }.let { t -> t.ver(c); assertEquals(1, p.pedidos); assertEquals(18, t.listas[c]!!.size) }
        // a las 13, sin internet: lo guardado y el aviso; a los pocos segundos no insiste
        ahora += 2 * 3_600_000L; p.falla = IOException("sin red")
        MotorTienda(carpeta, p) { ahora }.let { t ->
            t.ver(c); assertEquals(2, p.pedidos); assertEquals("Sin conexión", t.problema); assertEquals(18, t.listas[c]!!.size); assertNull(t.cargando)
            t.ver(c); assertEquals(2, p.pedidos)
            p.falla = null; t.ver(c, forzar = true); assertEquals(3, p.pedidos); assertNull(t.problema)
        }
        // un mes después, sin internet: los que ya cumplieron 12 meses no salen aunque sigan guardados
        ahora += 30 * 86_400_000L; p.falla = IOException("sin red")
        MotorTienda(carpeta, p) { ahora }.let { t -> t.ver(c); assertEquals(16, t.listas[c]!!.size) }
    }

    @Test fun sinNadaGuardadoLoDiceYUnErrorDeLaTiendaNoEsFaltaDeInternet() = runBlocking<Unit> {
        val p = Falsa().apply { falla = java.net.UnknownHostException("x") }
        val t = MotorTienda(Files.createTempDirectory("aio-tienda"), p) { ahora }
        t.ver(CategoriaTienda.FPS); assertNull(t.listas[CategoriaTienda.FPS]); assertEquals(MotorTienda.SinConexion, t.problema)
        p.falla = HttpException(503, "x"); t.ver(CategoriaTienda.FPS, forzar = true); assertTrue("no contestó" in t.problema!!)
        assertNull(t.buscar("algo")); p.falla = null; assertEquals(listOf("1"), t.buscar("algo")!!.map { it.appId }, "sin lo de adultos")
        // un archivo dañado se ignora
        val c = Files.createTempDirectory("aio-tienda"); Files.writeString(c.resolve("FPS.json"), "{roto"); MotorTienda(c, p) { ahora }.let { x -> x.ver(CategoriaTienda.FPS); assertNotNull(x.listas[CategoriaTienda.FPS]) }
    }

    @Test fun losLigerosSeConfirmanSinMoverLaLista() = runBlocking<Unit> {
        val carpeta = Files.createTempDirectory("aio-tienda"); val p = Falsa(); val c = CategoriaTienda.Ligeros
        val t = MotorTienda(carpeta, p) { ahora }
        t.ver(c); val antes = t.listas[c]!!; assertEquals(30, antes.size)
        t.revisarLigeros(); assertEquals(30, p.requisitosPedidos); assertEquals(antes, t.listas[c], "no se quita nada de donde estás")
        t.revisarLigeros(); assertEquals(30, p.requisitosPedidos, "ya se saben")
        t.ver(c); assertEquals((6..30).map { "$it" }, t.listas[c]!!.map { it.appId }, "al volver a entrar, los de 16 GB ya no están")
        MotorTienda(carpeta, p) { ahora }.let { it.ver(c); assertEquals(25, it.listas[c]!!.size); assertEquals(30, p.requisitosPedidos) }
    }

    @Test fun lasFilasNoRepitenElDestacado() {
        val l = (1..30).map { j(it, hoy.minusDays(it * 20L), porcentaje = if (it > 20) 97 else 70, resenas = 2_000, descuento = if (it < 3) 50 else 0) }
        val v = FilasTienda.de(CategoriaTienda.Estrenos, l, hoy)
        assertEquals((1..5).map { "$it" }, v.destacados.map { it.appId }); assertEquals(listOf("principal", "nuevos", "mejores"), v.filas.map { it.clave }, "dos ofertas no hacen una fila")
        assertEquals("6", v.filas[0].juegos.first().appId); assertEquals(FilasTienda.PorFila, v.filas[0].juegos.size)
        assertEquals("Estrenado hace 3 meses", cuandoSalio(LocalDate.of(2026, 9, 20), hoy)); assertEquals("Salió en 2020", cuandoSalio(LocalDate.of(2020, 1, 1), hoy)); assertEquals("Salió ayer", cuandoSalio(hoy.minusDays(1), hoy))
    }

    /** Con «-Paio.red=true»: la tienda de verdad. */
    @Test fun laTiendaDeVerdad() = runBlocking<Unit> {
        if (System.getProperty("aio.red") != "true") return@runBlocking
        val t = MotorTienda(Files.createTempDirectory("aio-tienda-red"))
        for (c in CategoriaTienda.entries) {
            val ms = System.currentTimeMillis(); t.ver(c)
            val l = t.listas[c].orEmpty()
            println("[E32] $c: ${l.size} en ${System.currentTimeMillis() - ms} ms · ${t.problema} · " + l.take(14).joinToString(" | ") { "${it.nombre} ${it.lanzamiento?.year}" })
            assertTrue(l.size >= 30, "$c"); assertTrue(l.count { it.portada != null && it.fondo != null } >= l.size * 9 / 10)
        }
        assertTrue(t.listas[CategoriaTienda.Estrenos]!!.all { !it.lanzamiento!!.isBefore(t.hoy().minusMonths(12)) })
        t.completar("1145350"); println("[E32] Hades II: ${t.requisitos["1145350"]}"); assertEquals(8192, t.requisitos["1145350"]?.ramMb)
        println("[E32] buscar: " + t.buscar("hollow knight")?.joinToString { it.nombre }); assertTrue(t.buscar("hollow knight")!!.any { it.nombre == "Hollow Knight" })
        t.revisarLigeros(); println("[E32] ligeros con requisitos: ${t.requisitos.size}, de 4 GB o menos: ${t.requisitos.values.count { (it.ramMb ?: 99999) <= 4096 }}, sin dato: ${t.requisitos.values.count { it.ramMb == null }}")
        t.ver(CategoriaTienda.Ligeros); println("[E32] ligeros confirmados: ${t.listas[CategoriaTienda.Ligeros]!!.size}")
    }
}
