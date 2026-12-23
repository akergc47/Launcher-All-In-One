package com.aio.juegos

import com.aio.juegos.motor.CoincidenciaSteam
import com.aio.juegos.motor.DownloadSource
import com.aio.juegos.motor.InfoSteam
import com.aio.juegos.motor.PreciosJuego
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Descubrir lee la lista de tus fuentes una vez (no tiene páginas) pero a Steam solo le pregunta por lo que se ve:
 * al abrir no hay ninguna consulta, y pedir una ventana de juegos consulta solo esos, en dos pasos.
 */
class MotorDescubrirDemandaTest {
    private open class Falso : ProveedorCatalogo {
        val busquedas = Collections.synchronizedList(mutableListOf<String>())
        val detalles = Collections.synchronizedList(mutableListOf<String>())
        val ofertas = AtomicInteger(0)
        override fun buscar(nombre: String): CoincidenciaSteam? {
            busquedas += nombre
            return if (nombre.contains("Sin Steam")) null else CoincidenciaSteam("app-${nombre.takeLast(3)}", nombre, 29_900)
        }
        override fun detalles(appId: String): InfoSteam? { detalles += appId; return InfoSteam(appId, "juego $appId", generos = setOf(3), positivas = 90, negativas = 10) }
        override fun etiquetas(appId: String) = Triple(listOf("RPG"), 90, 10)
        override fun tiendas() = mapOf("1" to "Steam")
        override fun ofertas(appId: String, tiendas: Map<String, String>): PreciosJuego { ofertas.incrementAndGet(); return PreciosJuego(emptyList()) }
        override fun tipoCambio(): Double? = 17.0
    }

    private fun motorConCatalogo(n: Int, proveedor: Falso): MotorDescubrir {
        val raiz = Files.createTempDirectory("aio-descubrir")
        val motor = MotorDescubrir(raiz, proveedor)
        val fuente = DownloadSource(id = "f1", name = "Mi fuente 1", url = null, trust = com.aio.juegos.motor.SourceTrust.TRUSTED)
        motor.guardadas.upsert(fuente)
        val juegos = (0 until n).joinToString(",") { i ->
            val nombre = if (i == 5) "Juego Sin Steam $i" else "Juego %03d".format(i)
            """{"title":"$nombre","uris":["magnet:?xt=urn:btih:$i"],"uploadDate":"2026-01-%02dT10:00:00.000Z","fileSize":"10 GB"}""".format(1 + i % 28)
        }
        motor.guardadas.writeCache("f1", """{"name":"Mi fuente 1","downloads":[$juegos]}""")
        motor.iniciar(enLinea = false)
        val limite = System.currentTimeMillis() + 10_000
        while (!motor.cargado && System.currentTimeMillis() < limite) Thread.sleep(20)
        assertTrue(motor.cargado, "se leyó la lista de la fuente")
        return motor
    }

    @Test fun alAbrirNoConsultaANadieYLuegoSoloLaVentana() {
        val falso = Falso()
        val motor = motorConCatalogo(200, falso)
        assertEquals(200, motor.juegos.size, "la fuente se lee completa (no tiene páginas)")
        assertEquals(0, motor.consultasSteam.get(), "al abrir no se le pregunta nada a Steam")
        assertEquals(0, motor.pendientes())

        val ventana = motor.juegos.take(14).map { it.clave }
        motor.pedir(ventana)
        assertEquals(14, motor.pendientes(), "solo los de la ventana quedan pendientes")
        runBlocking { while (motor.procesarUno()) { /* hasta vaciar la cola */ } }
        // 14 búsquedas (dan portada y precio) + sus detalles (excepto el que no está en Steam)
        val sinSteam = ventana.count { k -> motor.datos[k]?.sinSteam == true }
        assertEquals(14, falso.busquedas.size, "una búsqueda por juego de la ventana")
        assertEquals(14 - sinSteam, falso.detalles.size, "los detalles solo de los que sí están en Steam")
        assertEquals(14 + falso.detalles.size, motor.consultasSteam.get())
        assertTrue(motor.consultasSteam.get() < 40, "de 200 juegos solo se consultaron los que se ven: ${motor.consultasSteam.get()}")
        assertEquals(0, motor.pendientes())
        val ultimo = ventana.last()
        assertTrue(motor.datos.getValue(ultimo).completo, "con detalles completos")
        assertNotNull(motor.datos.getValue(ultimo).appId.takeIf { it.isNotBlank() })
    }

    @Test fun laBusquedaDaLaPortadaYElPrecioAntesQueLosDetalles() {
        val falso = Falso()
        val motor = motorConCatalogo(30, falso)
        val clave = motor.juegos.first().clave
        motor.pedir(listOf(clave))
        runBlocking { assertTrue(motor.procesarUno()) }
        val parcial = motor.datos.getValue(clave)
        assertTrue(!parcial.completo, "el primer paso es parcial")
        assertEquals(29_900, parcial.precioCentavos)
        val tarjeta = VistaCatalogo.tarjeta(motor.juego(clave)!!, parcial, null)
        assertTrue(!tarjeta.datosListos, "sin géneros ni fecha todavía: los filtros de Steam no cuentan este juego")
        assertNotNull(tarjeta.portada, "pero ya tiene su portada")
        runBlocking { assertTrue(motor.procesarUno()) }
        val completa = VistaCatalogo.tarjeta(motor.juego(clave)!!, motor.datos.getValue(clave), null)
        assertTrue(completa.datosListos)
        assertEquals(0, falso.busquedas.size - 1, "los detalles no repiten la búsqueda")
    }

    @Test fun loQueNoEstaEnSteamLlevaLaPortadaDeOtraTienda() {
        var sinRed = true; var veces = 0
        val motor = motorConCatalogo(10, object : Falso() {
            override fun portada(nombre: String): Pair<String, String?>? { veces++; if (sinRed) throw java.io.IOException("sin red"); return "https://gog.test/p.jpg" to "https://gog.test/f.jpg" }
        })
        val clave = motor.juegos.first { "Sin Steam" in it.nombre }.clave
        fun tarjeta() = VistaCatalogo.tarjeta(motor.juego(clave)!!, motor.datos[clave], null)
        motor.pedir(listOf(clave)); runBlocking { while (motor.procesarUno()) { } }
        assertEquals(null, tarjeta().portada); assertEquals(null, motor.datos.getValue(clave).portada, "sin red queda por buscar")
        sinRed = false; motor.olvidarFallos()
        motor.pedir(listOf(clave)); runBlocking { while (motor.procesarUno()) { } }
        assertEquals("https://gog.test/p.jpg", tarjeta().portada); assertEquals("https://gog.test/f.jpg", tarjeta().fondo)
        motor.pedir(listOf(clave))
        assertEquals(0, motor.pendientes(), "ya no se vuelve a buscar"); assertEquals(2, veces)
        assertEquals("https://gog.test/p.jpg", InfoSteam.fromJson(motor.datos.getValue(clave).toJson()).portada, "y se guarda")
    }

    @Test fun pedirOtraVentanaReemplazaLaAnterior() {
        val falso = Falso()
        val motor = motorConCatalogo(100, falso)
        val claves = motor.juegos.map { it.clave }
        motor.pedir(claves.take(20))
        assertEquals(20, motor.pendientes())
        // el usuario bajó: lo que ya no se ve deja de pedirse
        motor.pedir(claves.drop(60).take(7))
        assertEquals(7, motor.pendientes())
        runBlocking { while (motor.procesarUno()) { } }
        assertTrue(falso.busquedas.none { n -> claves.take(20).any { motor.juego(it)?.nombre == n } }, "las de la ventana anterior no se consultaron")
        assertEquals(7, falso.busquedas.size)
    }

    @Test fun ordenarPorPrecioConsultaPrimeroLosMasNuevosSinDatos() {
        val falso = Falso()
        val motor = motorConCatalogo(100, falso)
        val e = EstadoDescubrir().apply { orden = OrdenDescubrir.Precio }
        val tarjetas = motor.juegos.map { VistaCatalogo.tarjeta(it, motor.datos[it.clave], null) }
        assertTrue(e.usaSteam(), "ordenar por precio necesita datos de Steam")
        val candidatas = e.candidatasSinDatos(tarjetas, 30)
        assertEquals(30, candidatas.size, "con un límite, no se consulta el catálogo entero")
        val agregados = tarjetas.associate { it.id to it.agregado }
        assertEquals(candidatas.map { agregados.getValue(it) }, candidatas.map { agregados.getValue(it) }.sortedDescending(), "los más nuevos primero")
    }
}
