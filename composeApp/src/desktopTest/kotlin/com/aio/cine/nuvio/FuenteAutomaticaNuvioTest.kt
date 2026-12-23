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
        StreamBestMatch.matching = { x -> FuenteAutomatica.ordenar(x, p) { it.datos("en") }.filter { it.second.cumple }.map { it.first } }
        evaluateAutoPlayStream(l, StreamAutoPlayMode.BEST_MATCH, "", StreamAutoPlaySource.ALL_SOURCES, setOf("A"), emptySet(), emptySet())
    }

    @AfterTest fun limpiar() { StreamBestMatch.matching = { emptyList() }; OwnSubtitleLanguages.languages = null; OwnSubtitleLanguages.showAll = false }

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
        val servicios = com.aio.cine.ServiciosCine()
        val muestra = com.aio.datos.MotorCineMuestra()
        val ajustes = AjustesCineNuvio({ muestra }) { servicios }
        val paginas = com.aio.cine.PaginaCine.entries
        val filas = HashMap<com.aio.cine.PaginaCine, List<com.aio.cine.FilaCineAjuste>>()
        val escena = androidx.compose.ui.ImageComposeScene(10, 10) { for (p in paginas) filas[p] = ajustes.pagina(p).flatMap { it.filas } }
        val modo = com.nuvio.app.features.player.PlayerSettingsRepository
        val modoAntes = modo.uiState.value.streamAutoPlayMode
        try {
            modo.setStreamAutoPlayMode(com.nuvio.app.features.streams.StreamAutoPlayMode.MANUAL)
            escena.render(0)
            for ((p, f) in filas) assertEquals(f.size, f.map { it.clave }.toSet().size, "claves repetidas en $p")
            fun opciones(p: com.aio.cine.PaginaCine, k: String) = (filas.getValue(p).first { it.clave == k } as com.aio.cine.FilaOpciones)
            val audio = opciones(com.aio.cine.PaginaCine.Idiomas, "audio1").opciones
            assertTrue("Español latino" in audio && "Albanés" !in audio, "$audio")
            // la calidad solo se ofrece con la fuente automática
            assertTrue(filas.getValue(com.aio.cine.PaginaCine.Fuentes).none { it.clave == "calidad" })
            modo.setStreamAutoPlayMode(com.nuvio.app.features.streams.StreamAutoPlayMode.BEST_MATCH)
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); escena.render(1_000_000); escena.render(2_000_000)
            opciones(com.aio.cine.PaginaCine.Fuentes, "calidad").elegir(1)
            assertEquals(CalidadFuente.CuatroK, servicios.preferenciasReproductor.datos.calidadFuente)
            servicios.preferenciasReproductor.cambiar { it.copy(todosLosIdiomas = true) }
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); escena.render(16_000_000); escena.render(32_000_000)
            assertTrue("Albanés" in opciones(com.aio.cine.PaginaCine.Idiomas, "audio1").opciones)
            assertEquals("4K", opciones(com.aio.cine.PaginaCine.Fuentes, "calidad").let { it.opciones[it.elegida] })
        } finally { modo.setStreamAutoPlayMode(modoAntes); escena.close() }
    }
}
