package com.aio.cine.nuvio

import com.aio.cine.reproductor.CalidadFuente
import com.aio.cine.reproductor.DatosReproductor
import com.aio.cine.reproductor.FuenteAutomatica
import com.aio.cine.reproductor.PreferenciaFuente
import com.nuvio.app.features.player.AddonSubtitle
import com.nuvio.app.features.player.OwnSubtitleLanguages
import com.nuvio.app.features.player.PlayerSettingsUiState
import com.nuvio.app.features.player.filterAddonSubtitlesForSettings
import com.nuvio.app.features.streams.StreamAutoPlayMode
import com.nuvio.app.features.streams.StreamAutoPlaySelector
import com.nuvio.app.features.streams.StreamAutoPlaySource
import com.nuvio.app.features.streams.StreamBehaviorHints
import com.nuvio.app.features.streams.StreamBestMatch
import com.nuvio.app.features.streams.StreamItem
import kotlinx.coroutines.flow.first
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La fuente automática sobre los streams de Nuvio, y los idiomas que enseña el reproductor. */
class FuenteAutomaticaNuvioTest {
    private fun s(nombre: String, descripcion: String, url: String? = "https://ejemplo.test/${nombre.hashCode()}/${descripcion.hashCode()}.mkv", addon: String = "A") =
        StreamItem(name = nombre, description = descripcion, url = url, addonName = addon, addonId = addon, behaviorHints = StreamBehaviorHints(filename = null))

    private fun elegir(l: List<StreamItem>, p: PreferenciaFuente) = StreamAutoPlaySelector.run {
        StreamBestMatch.matching = { x, _ -> FuenteAutomatica.ordenar(x, p) { it.datos("en") }.filter { it.second.cumple }.map { it.first } }
        evaluateAutoPlayStream(l, StreamAutoPlayMode.BEST_MATCH, "", StreamAutoPlaySource.ALL_SOURCES, setOf("A"), emptySet(), emptySet())
    }

    @AfterTest fun limpiar() { StreamBestMatch.matching = { _, _ -> emptyList() }; OwnSubtitleLanguages.languages = null; OwnSubtitleLanguages.showAll = false }

    @Test fun abreLaMejorQueCumpleYDejaLasDemasDeRespaldo() {
        val ingles = s("4K", "Dune 2160p English 💾 20 GB")
        val latino = s("1080p", "Dune 1080p Latino 💾 6 GB")
        val generico = s("FHD", "Dune 1080p Español 💾 7 GB")
        val e = elegir(listOf(ingles, generico, latino), PreferenciaFuente(CalidadFuente.FullHd, "es-419", "es-419"))
        assertEquals(latino, e.stream)
        assertEquals(listOf(latino, generico), e.readyStreams, "si la primera falla sigue la otra que cumple; la inglesa no")
    }

    @Test fun siNingunaCumpleNoAbreNada() {
        val e = elegir(listOf(s("4K", "Dune 2160p English"), s("1080p", "Dune 1080p Latino")), PreferenciaFuente(CalidadFuente.CuatroK, "es-419", null))
        assertNull(e.stream); assertTrue(e.readyStreams.isEmpty())
    }

    @Test fun unaQueNoSePuedeAbrirSolaNoSeElige() {
        val externa = s("1080p", "Dune 1080p Latino", url = null)
        val directa = s("1080p", "Dune 1080p Español")
        assertEquals(directa, elegir(listOf(externa, directa), PreferenciaFuente(CalidadFuente.FullHd, "es-419", null)).stream)
    }

    @Test fun elReproductorSoloEnsenaTusIdiomas() {
        fun sub(l: String) = AddonSubtitle(id = l, url = "https://ejemplo.test/$l.srt", language = l, display = l)
        val todos = listOf(sub("spa"), sub("es-419"), sub("eng"), sub("fre"), sub("alb"))
        val ajustes = PlayerSettingsUiState()
        assertEquals(todos, filterAddonSubtitlesForSettings(todos, ajustes), "sin AIO, como en Nuvio")
        OwnSubtitleLanguages.languages = EleccionNuvio.idiomasDeSubtitulos(DatosReproductor(idiomas = listOf("es-419", "en")))
        assertEquals(listOf("spa", "es-419", "eng"), filterAddonSubtitlesForSettings(todos, ajustes).map { it.language }, "con el latino van los que solo dicen español")
        OwnSubtitleLanguages.showAll = true
        assertEquals(todos, filterAddonSubtitlesForSettings(todos, ajustes))
    }
}

/** Las filas nuevas de Configuración › Cine, armadas con los ajustes de Nuvio (solo cambia lo que guarda AIO). */
class AjustesFuenteTest {
    @Test fun lasPaginasSeArmanYOfrecenSoloTusIdiomas() {
        // antes de que Nuvio arranque, lo elegido solo se guarda para después
        ArranqueCine.preparar(); ArranqueCine.catalogos()
        kotlinx.coroutines.runBlocking { kotlinx.coroutines.withTimeout(20_000) { ArranqueCine.listo.first { it } } }
        val servicios = com.aio.cine.ServiciosCine()
        val muestra = com.aio.datos.MotorCineMuestra()
        val ajustes = AjustesCineNuvio({ muestra }) { servicios }
        val paginas = com.aio.cine.PaginaCine.entries
        val filas = HashMap<com.aio.cine.PaginaCine, List<com.aio.cine.FilaCineAjuste>>()
        val escena = androidx.compose.ui.ImageComposeScene(10, 10) { for (p in paginas) filas[p] = ajustes.pagina(p).flatMap { it.filas } }
        val modo = com.nuvio.app.features.player.PlayerSettingsRepository
        modo.ensureLoaded()
        val modoAntes = modo.uiState.value.streamAutoPlayMode; val antes = modo.uiState.value
        try {
            modo.setStreamAutoPlayMode(com.nuvio.app.features.streams.StreamAutoPlayMode.MANUAL)
            escena.render(0)
            for ((p, f) in filas) assertEquals(f.size, f.map { it.clave }.toSet().size, "claves repetidas en $p")
            fun opciones(p: com.aio.cine.PaginaCine, k: String) = (filas.getValue(p).first { it.clave == k } as com.aio.cine.FilaOpciones)
            val f = com.aio.cine.PaginaCine.Fuentes
            val claves = filas.getValue(f).map { it.clave }
            assertEquals(listOf("cine:calidad1", "cine:calidad2", "cine:audio", "cine:subs"), claves.filter { it.startsWith("cine:") && it != "cine:idiomaSubs" }, "arriba de todo")
            assertTrue(filas.getValue(com.aio.cine.PaginaCine.Idiomas).none { it.titulo in setOf("Idioma favorito", "Idioma de audio preferido", "Subtítulos", "Idioma de los subtítulos") }, "en un solo lugar")
            fun pintar(t: Long) { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); escena.render(t); escena.render(t + 1_000_000) }
            // son los ajustes de Nuvio: lo que se cambia aquí es lo que usa el reproductor
            opciones(f, "cine:audio").let { it.elegir(it.opciones.indexOf("Inglés")) }; pintar(1_000_000)
            assertEquals("en", modo.uiState.value.preferredAudioLanguage); assertEquals("Inglés", opciones(f, "cine:audio").let { it.opciones[it.elegida] })
            opciones(f, "cine:audio").let { it.elegir(3) }; pintar(4_000_000)
            assertEquals("original", modo.uiState.value.preferredAudioLanguage); assertEquals(com.aio.cine.reproductor.IdiomaOriginal, EleccionNuvio.preferencia(servicios.preferenciasReproductor.datos).idioma)
            opciones(f, "cine:audio").let { it.elegir(0) }; pintar(6_000_000)
            opciones(f, "cine:calidad2").elegir(CalidadFuente.Hd.ordinal); pintar(8_000_000)
            assertEquals(listOf(CalidadFuente.CuatroK, CalidadFuente.Hd), servicios.preferenciasReproductor.datos.calidades)
            assertEquals(listOf("4K Latino", "720p Latino"), EleccionNuvio.leer(servicios.preferenciasReproductor).objetivos.map { it.nombre })
            // los subtítulos: apagados no se piden, encendidos vuelven a su idioma y completos
            modo.setSubtitleStyle(modo.uiState.value.subtitleStyle.copy(useForcedSubtitles = true))
            fun subs(si: Boolean, t: Long) { val x = filas.getValue(f).first { it.clave == "cine:subs" } as com.aio.cine.FilaInterruptor; if (x.valor != si) x.cambiar(si); pintar(t) }
            subs(true, 12_000_000); opciones(f, "cine:idiomaSubs").let { it.elegir(it.opciones.indexOf("Inglés")) }; pintar(16_000_000)
            subs(false, 20_000_000)
            assertEquals("none", modo.uiState.value.preferredSubtitleLanguage); assertTrue(filas.getValue(f).none { it.clave == "cine:idiomaSubs" })
            subs(true, 24_000_000)
            assertEquals("en", modo.uiState.value.preferredSubtitleLanguage, "el de antes"); assertTrue(!modo.uiState.value.subtitleStyle.useForcedSubtitles)
            assertTrue("Albanés" !in opciones(f, "cine:audio").opciones)
            servicios.preferenciasReproductor.cambiar { it.copy(todosLosIdiomas = true) }; pintar(28_000_000)
            assertTrue("Albanés" in opciones(f, "cine:audio").opciones)
        } finally {
            modo.setStreamAutoPlayMode(modoAntes); modo.setPreferredAudioLanguage(antes.preferredAudioLanguage); modo.setPreferredSubtitleLanguage(antes.preferredSubtitleLanguage)
            modo.setSubtitleStyle(antes.subtitleStyle); escena.close()
        }
    }
}
