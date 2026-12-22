package com.aio.cine.nuvio

import com.aio.cine.AccionesCatalogos
import com.aio.cine.EstadoCatalogos
import com.aio.cine.FilaElemento
import com.aio.cine.gruposDeCatalogos
import com.nuvio.app.features.addons.AddonCatalog
import com.nuvio.app.features.addons.AddonExtraProperty
import com.nuvio.app.features.addons.AddonManifest
import com.nuvio.app.features.addons.AddonResource
import com.nuvio.app.features.addons.ManagedAddon
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionFolder
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.features.home.collectionFolderKey
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Configuración › Cine › Catálogos sobre los repositorios de Nuvio. */
class CatalogosCineNuvioTest {
    private val url = "https://plataformas.example/manifest.json"
    private val oculto = listOf(AddonExtraProperty("genre", isRequired = true, options = listOf("None", "Drama")))
    private val addon = ManagedAddon(
        url,
        AddonManifest(
            "mx.plataformas", "Plataformas", "", "1", resources = listOf(AddonResource("catalog", listOf("movie"))), types = listOf("movie", "series"),
            catalogs = listOf(
                AddonCatalog("movie", "tendencias", "Tendencias"),
                AddonCatalog("movie", "nfx", "Netflix", oculto), AddonCatalog("series", "nfx", "Netflix", oculto),
                AddonCatalog("movie", "dnp", "Disney+", oculto), AddonCatalog("series", "dnp", "Disney+", oculto),
                AddonCatalog("movie", "buscar", "Buscar", listOf(AddonExtraProperty("search", isRequired = true))),
            ),
            transportUrl = url,
        ),
    )
    private val r = HomeCatalogSettingsRepository
    private val claves get() = r.uiState.value.items.map { it.key.removePrefix("mx.plataformas:") }
    private val activos get() = r.uiState.value.items.filter { it.enabled }.map { it.key.removePrefix("mx.plataformas:") }

    @BeforeTest fun empezar() { r.clearLocalState(); r.resetToDefaults(); runBlocking { r.syncCatalogs(listOf(addon)) } }
    @AfterTest fun limpiar() { r.resetToDefaults(); r.clearLocalState() }

    @Test fun losQueElComplementoEscondeSalenApagadosYSeEncienden() {
        assertEquals(5, claves.size)
        assertEquals(listOf("movie:tendencias"), activos)
        r.setEnabled(setOf("mx.plataformas:movie:nfx", "mx.plataformas:series:nfx"), true)
        assertEquals(listOf("movie:tendencias", "movie:nfx", "series:nfx"), activos)
        // volver a leer los complementos no los apaga
        runBlocking { r.syncCatalogs(listOf(addon.copy(userSetName = "Otro"))) }
        assertEquals(3, activos.size)
    }

    @Test fun ordenarAManoDejaDeSeguirALosComplementos() {
        r.setFollowAddonsOrder(true)
        val nuevo = r.uiState.value.items.map { it.key }.reversed()
        r.setOrder(nuevo)
        assertFalse(r.uiState.value.followAddonsOrder)
        assertEquals(nuevo, r.uiState.value.items.map { it.key })
    }

    @Test fun lasColeccionesFijadasSiguenArribaYSusCarpetasSeEsconden() {
        val col = Collection("servicios", "Servicios", pinToTop = true, folders = listOf(CollectionFolder("n", "Netflix"), CollectionFolder("d", "Disney+")))
        runBlocking { r.syncCollections(listOf(col), listOf(addon)) }
        val nuevo = r.uiState.value.items.map { it.key }.filter { it != "collection_servicios" } + "collection_servicios"
        r.setOrder(nuevo)
        assertEquals("collection_servicios", r.uiState.value.items.first().key)
        r.setFolderVisible(collectionFolderKey("servicios", "d"), false)
        val c = catalogosDe(r.uiState.value, listOf(col)).first()
        assertEquals(listOf(true, false), c.carpetas.map { it.visible })
        assertTrue(c.fijo)
    }

    @Test fun laPantallaLosAgrupaPorComplementoYCarpeta() {
        val estado = EstadoCatalogos()
        val nada = object : AccionesCatalogos {
            override fun activar(claves: Set<String>, activo: Boolean) = r.setEnabled(claves, activo)
            override fun ordenar(claves: List<String>) = r.setOrder(claves)
            override fun renombrar(clave: String, nombre: String) = Unit
            override fun verCarpeta(clave: String, carpeta: String, visible: Boolean) = Unit
        }
        fun filas() = gruposDeCatalogos(catalogosDe(r.uiState.value, emptyList()), origenesDe(listOf(addon, ManagedAddon("https://apagado.example/manifest.json", addon.manifest!!.copy(name = "Apagado"), enabled = false))), estado, nada).last().filas
        assertEquals(listOf("Plataformas", "Tendencias - ", "Netflix", "Disney+", "Apagado"), filas().map { it.titulo.replaceAfter("- ", "") })
        assertTrue("1 más solo sirve para buscar" in filas().first().explicacion, filas().first().explicacion)
        assertTrue("desactivado" in filas().last().explicacion)
        // la carpeta entera, de una vez
        (filas()[2] as FilaElemento).cambiar(true)
        assertEquals(listOf("movie:tendencias", "movie:nfx", "series:nfx"), activos)
        estado.abrir("$url/Netflix", true)
        assertEquals(listOf("Películas", "Series"), filas().filter { (it as? FilaElemento)?.nivel == 2 }.map { it.titulo })
        // y se mueve entera
        (filas().first { it.titulo == "Netflix" } as FilaElemento).alSoltar!!(0)
        assertEquals(listOf("movie:nfx", "series:nfx", "movie:tendencias"), claves.take(3))
    }

    /** Un complemento de verdad en esta máquina: lo que se enciende se pide con su género y sale en el Inicio; lo apagado no se pide. */
    @Test fun loQueSeEnciendeSePideYSaleEnElInicio() {
        val pedidos = java.util.Collections.synchronizedList(mutableListOf<String>())
        val http = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { x ->
                pedidos += java.net.URLDecoder.decode(x.requestURI.rawPath, "UTF-8")
                val b = """{"metas":[{"id":"tt1160419","type":"movie","name":"Dune","poster":"https://x.example/p.jpg"}]}""".toByteArray()
                x.sendResponseHeaders(200, b.size.toLong()); x.responseBody.use { it.write(b) }
            }
            start()
        }
        val local = "http://127.0.0.1:${http.address.port}/manifest.json"
        val a = addon.copy(manifestUrl = local, manifest = addon.manifest!!.copy(transportUrl = local))
        val inicio = com.nuvio.app.features.home.HomeRepository
        fun esperar(que: () -> Boolean) { val t0 = System.nanoTime(); while (!que() && System.nanoTime() - t0 < 10_000_000_000) Thread.sleep(20) }
        fun filas() = inicio.uiState.value.sections.map { it.key.removePrefix("mx.plataformas:") }
        try {
            runBlocking { r.syncCatalogs(listOf(a)) }
            inicio.refresh(listOf(a))
            esperar { filas() == listOf("movie:tendencias") && !inicio.uiState.value.isLoading }
            assertEquals(listOf("movie:tendencias"), filas())
            assertTrue(pedidos.none { "nfx" in it || "dnp" in it }, "$pedidos")
            r.setEnabled(setOf("mx.plataformas:movie:nfx"), true)
            esperar { "movie:nfx" in filas() }
            assertEquals(listOf("movie:tendencias", "movie:nfx"), filas())
            assertTrue(pedidos.any { "nfx" in it && "genre=None" in it }, "$pedidos")
            r.setEnabled(setOf("mx.plataformas:movie:nfx"), false)
            esperar { "movie:nfx" !in filas() }
            assertEquals(listOf("movie:tendencias"), filas())
        } finally { inicio.clear(); http.stop(0) }
    }
}
