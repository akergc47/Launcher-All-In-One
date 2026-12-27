package com.aio.cine.nuvio

import com.aio.cine.reproductor.AspectoVideo
import com.aio.cine.reproductor.EstiloSubtitulos
import com.nuvio.app.features.player.SubtitleStyleState
import com.nuvio.app.features.player.desktop.NativePlayerBridge.PlayerUiFiles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** La página del reproductor viene completa y lo que se traduce entre Nuvio y AIO va y vuelve igual. */
class InterfazReproductorTest {
    private fun recurso(n: String) = javaClass.getResource("/player-ui/$n")?.readText()

    @Test fun laPaginaTraeTodosSusArchivosYNoPideOtros() {
        PlayerUiFiles.forEach { assertNotNull(recurso(it), "falta $it") }
        val html = recurso("reproductor.html")!!
        val pedidos = Regex("""(?:src|href)="([^"#:]+)"""").findAll(html).map { it.groupValues[1] }.toList()
        assertTrue(pedidos.isNotEmpty())
        assertEquals(emptyList(), pedidos.filter { it !in PlayerUiFiles }, "todo lo que pide la página se copia junto a ella")
        // las letras que pide la hoja de estilos son las de AIO
        Regex("""url\(["']?letras/([^"')]+)""").findAll(recurso("reproductor.css")!!).map { it.groupValues[1] }.forEach {
            assertNotNull(javaClass.getResource("/aio/fuentes/$it"), "falta la letra $it")
        }
    }

    @Test fun lasOpcionesDeAspectoDeLaPaginaSonLasDeAioYEnSuOrden() {
        val lista = recurso("ajustes.js")!!.substringAfter("const Aspectos = [").substringBefore("]];")
        assertEquals(AspectoVideo.entries.map { it.nombre }, Regex("""\["([^"]+)", "[^"]+"""").findAll(lista).map { it.groupValues[1] }.toList())
    }

    @Test fun unEstiloDeSubtitulosVaYVuelveIgual() {
        val base = SubtitleStyleState(stripSdh = true, useForcedSubtitles = false)
        EstiloSubtitulos.DeFabrica.forEach { e ->
            val puesto = base.conEstilo(e)
            assertTrue(puesto.comoEstilo().igualQue(e), "${e.nombre}: ${puesto.comoEstilo()}")
            assertTrue(puesto.stripSdh && !puesto.useForcedSubtitles, "lo que no es del estilo se queda")
        }
    }
}
