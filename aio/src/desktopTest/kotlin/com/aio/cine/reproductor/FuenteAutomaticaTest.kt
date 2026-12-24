package com.aio.cine.reproductor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La fuente automática: qué se abre solo con «Reproducir» y qué se sugiere cuando nada cumple. */
class FuenteAutomaticaTest {
    private val latino4k = PreferenciaFuente(CalidadFuente.CuatroK, "es-419", "es-419")
    private val latino1080 = PreferenciaFuente(CalidadFuente.FullHd, "es-419", "es-419")
    private fun f(t: String, semillas: Int? = null, gb: Double? = null, ya: Boolean = false, original: String? = "en") =
        DatosFuente(t, semillas, gb?.let { (it * 1_073_741_824).toLong() }, ya, idiomaOriginal = original)
    private fun orden(p: PreferenciaFuente, vararg l: DatosFuente) = FuenteAutomatica.ordenar(l.toList(), p) { it }
    private fun mejor(p: PreferenciaFuente, vararg l: DatosFuente) = orden(p, *l).first()

    @Test fun sin4kLatinoNoAbreNadaYSugiereEl4k() {
        val ingles = f("Dune 2021 2160p WEB-DL English", 900, 22.0)
        val latino = f("Dune 2021 1080p WEB-DL Latino", 40, 6.0)
        val (m, puntos) = mejor(latino4k, latino, ingles)
        assertEquals(ingles, m, "la calidad pesa más que el idioma")
        assertFalse(puntos.cumple, "pero no trae el audio pedido: no se abre sola")
        assertEquals("No hay 4K en español latino. La mejor: 4K, sin audio en español latino.", FuenteAutomatica.motivo(m, latino4k))
        // con 1080p pedido, la latina sí se abre sola
        val b = mejor(latino1080, ingles, latino)
        assertEquals(latino, b.first); assertTrue(b.second.cumple)
    }

    @Test fun siSoloHay1080LatinoSeSugiereConSuMotivo() {
        val l = f("1080p Latino", 10)
        val b = mejor(latino4k, l, f("720p Latino", 500))
        assertEquals(l, b.first); assertFalse(b.second.cumple)
        assertEquals("No hay 4K en español latino. La mejor: 1080p en español latino.", FuenteAutomatica.motivo(l, latino4k))
    }

    @Test fun el4kLatinoLeGanaATodo() {
        val buena = f("Pelicula.2024.2160p.DUAL.Lat-Eng.mkv", 12, 18.0)
        val b = mejor(latino4k, f("2160p English", 5000, 20.0, ya = true), f("1080p Latino", 900, 5.0, ya = true), buena)
        assertEquals(buena, b.first); assertTrue(b.second.cumple)
    }

    @Test fun variantesDelIdioma() {
        fun p(t: String, pedido: String?, original: String? = "en") = FuenteAutomatica.puntosIdioma(f(t, original = original), pedido)
        assertEquals(4, p("1080p 🇲🇽 / 🇬🇧", "es-419"))
        assertEquals(3, p("1080p Español", "es-419"), "español a secas puede ser latino")
        assertEquals(2, p("1080p Castellano", "es-419"))
        assertEquals(2, p("1080p Español Latino", "es"))
        assertEquals(1, p("1080p MULTi", "es-419"), "varios audios sin decir cuáles")
        assertEquals(0, p("1080p WEB-DL", "es-419"))
        assertEquals(3, p("1080p WEB-DL", "es-419", original = "es"), "una película mexicana sin más señas")
        assertEquals(3, p("1080p WEB-DL", "en"))
        assertEquals(0, p("1080p WEB-DL", "en", original = "ja"))
        assertEquals(4, p("lo que sea", null))
    }

    @Test fun losIdiomasDeLosSubtitulosNoSonDelAudio() {
        assertEquals(setOf("en"), FuenteAutomatica.idiomas("1080p English Subs: Español, Portugués"))
        assertEquals(setOf("ja"), FuenteAutomatica.idiomas("Anime 1080p Japanese [Sub Español]"))
        assertEquals(setOf("es-419"), FuenteAutomatica.idiomas("1080p Audio Latino Sub Español"))
        assertEquals(setOf("uk", "ru"), FuenteAutomatica.idiomas("1080p 🇺🇦🇷🇺"), "dentro va 🇦🇷, que no es una bandera de ahí")
        assertEquals(emptySet(), FuenteAutomatica.idiomas("Subido por Juan 1080p.mkv"))
    }

    @Test fun entreIgualesSubtitulosLuegoAlInstanteYSemillas() {
        val conSubs = f("1080p Latino Subs: Español", 5, 5.0)
        val enCache = f("1080p Latino", null, 5.0, ya = true)
        val muchas = f("1080p Latino", 800, 5.0)
        val pocas = f("1080p Latino", 3, 5.0)
        assertEquals(listOf(conSubs, enCache, muchas, pocas), orden(latino1080, pocas, muchas, enCache, conSubs).map { it.first })
        // sin querer subtítulos, da igual que los traiga
        assertEquals(enCache, mejor(latino1080.copy(subtitulos = null), conSubs, enCache).first)
    }

    @Test fun elTamanoRazonableDesempata() {
        val normal = f("1080p Latino", 100, 6.0); val remux = f("1080p Latino REMUX", 100, 60.0); val chica = f("1080p Latino", 100, 0.4)
        assertEquals(normal, mejor(latino1080, remux, chica, normal).first)
    }

    @Test fun nuncaUnaGrabadaEnElCineNiEn3DNiSinSemillas() {
        for (mala in listOf("1080p HDCAM Latino", "Pelicula.2026.TS.1080p.Latino", "1080p Latino 3D H-SBS")) {
            val b = mejor(latino1080, f(mala, 900), f("480p Latino", 2))
            assertEquals("480p Latino", b.first.texto, mala)
            assertFalse(b.second.cumple)
            assertFalse(orden(latino1080, f(mala, 900)).first().second.cumple, mala)
        }
        assertFalse(mejor(latino1080, f("1080p Latino", 0)).second.cumple, "0 semillas no va a bajar")
        // «.ts» al final es el tipo de archivo
        assertTrue(mejor(latino1080, f("Pelicula.1080p.Latino.ts", 9)).second.cumple)
    }

    @Test fun conFullHdSePrefiereBajarA720QueSubirA4k() {
        assertEquals(listOf("1080p", "720p", "4K", "sin decir", "480p"), orden(latino1080.copy(idioma = null), f("480p"), f("4K"), f("sin decir"), f("720p"), f("1080p")).map { it.first.texto })
    }

    @Test fun leeSemillasYTamanoDelTexto() {
        val t = "Torrentio\n1080p\nPelicula.2024.mkv\n👤 412 💾 9.8 GB ⚙️ RARBG"
        assertEquals(412, FuenteAutomatica.semillas(t))
        assertEquals((9.8 * 1_073_741_824).toLong(), FuenteAutomatica.bytes(t))
        assertNull(FuenteAutomatica.semillas("1080p")); assertNull(FuenteAutomatica.bytes("1080p"))
    }

    // ───── Los botones «4K Latino» y «1080p Latino» ─────

    @Test fun elBotonSoloAbreEsaCalidadYEseIdioma() {
        for (t in listOf("Dune.2160p.DUAL.Latino.mkv", "Dune 4K 🇲🇽 / 🇬🇧", "Dune UHD MULTi LAT ENG", "Dune 2160p Audio Español", "Dune 2160p Lat-Eng"))
            assertTrue(mejor(latino4k, f(t, 20)).second.cumple, t)
        for (t in listOf("Dune 1080p Latino", "Dune 2160p English", "Dune 2160p Castellano", "Dune 2160p MULTi", "Dune 2160p English Sub Latino", "Dune Latino"))
            assertFalse(mejor(latino4k, f(t, 20)).second.cumple, t)
        val hd = PreferenciaFuente(CalidadFuente.Hd, "en")
        assertTrue(mejor(hd, f("Dune 720p English", 20)).second.cumple); assertFalse(mejor(hd, f("Dune 1080p English", 20)).second.cumple)
    }

    @Test fun elIdiomaOriginalEsElDeLaPelicula() {
        val o = PreferenciaFuente(CalidadFuente.FullHd, IdiomaOriginal)
        fun cumple(t: String, original: String?) = mejor(o, f(t, 9, original = original)).second.cumple
        assertTrue(cumple("1080p WEB-DL", "ja")); assertTrue(cumple("1080p Japanese", "ja")); assertFalse(cumple("1080p English", "ja"))
        assertTrue(cumple("1080p Latino", "es")); assertTrue(cumple("1080p Castellano", "es"), "de España o de México, es el original")
        assertTrue(cumple("1080p WEB-DL", null)); assertFalse(cumple("1080p Latino", "en"))
    }

    @Test fun conReproducirSeUsaLaSegundaCalidadSiNoHayEnLaPrimera() {
        val p = latino4k.copy(segunda = CalidadFuente.FullHd)
        val ingles4k = f("2160p English", 900, 20.0); val latina = f("1080p Latino", 40, 6.0); val latina4k = f("2160p Latino", 5, 20.0)
        assertEquals(latina, mejor(p, ingles4k, latina).first, "antes la que cumple que un 4K en otro idioma")
        assertEquals(listOf(latina4k, latina), orden(p, latina, ingles4k, latina4k).filter { it.second.cumple }.map { it.first })
        assertEquals("No hay 4K ni 1080p en español latino. La mejor: 720p en español latino.", f("720p Latino", 3).let { FuenteAutomatica.motivo(it, p) })
    }

    @Test fun elHdrSePrefiereSoloSiLaPantallaLoMuestra() {
        val sdr = f("2160p Latino WEB-DL", 100, 20.0); val hdr = f("2160p Latino HDR10", 100, 20.0); val dv = f("2160p Latino DV", 100, 20.0); val av1 = f("2160p Latino AV1", 100, 20.0)
        assertEquals(listOf(hdr, dv, sdr, av1), orden(latino4k.copy(hdr = true), sdr, dv, av1, hdr).map { it.first })
        assertEquals(listOf(sdr, av1, hdr, dv), orden(latino4k, hdr, dv, av1, sdr).map { it.first }, "sin HDR, el Dolby Vision solo saldría con los colores mal")
        val enCache = f("2160p Latino WEB-DL", null, 20.0, ya = true)
        assertEquals(enCache, mejor(latino4k.copy(hdr = true), hdr, enCache).first, "la que abre al instante sigue ganando")
    }

    @Test fun lasAlternativasSonLasQueSiHay() {
        val pedido = ObjetivoFuente(CalidadFuente.CuatroK, "es-419")
        val l = listOf(f("2160p English", 90), f("2160p English", 9), f("2160p French", 5), f("2160p Hindi", 3), f("1080p Latino", 4), f("480p Latino", 4), f("1080p English", 4), f("720p Latino", 0), f("2160p CAM Italian", 9))
        assertEquals(listOf("4K Inglés" to 2, "4K Francés" to 1, "1080p Latino" to 1), FuenteAutomatica.alternativas(l, pedido).map { it.first.nombre to it.second })
        // lo que ofrece se vuelve a pedir tal cual y sí cumple
        for ((o, _) in FuenteAutomatica.alternativas(l, pedido)) assertTrue(l.any { FuenteAutomatica.puntuar(it, PreferenciaFuente(o.calidad, o.idioma)).cumple }, o.nombre)
        assertEquals(listOf(null), FuenteAutomatica.alternativas(listOf(f("2160p MULTi", 9)), pedido).map { it.first.idioma }, "varios audios sin decir cuáles")
        assertEquals(listOf("4K Español"), FuenteAutomatica.alternativas(listOf(f("2160p Castellano", 9)), pedido).map { it.first.nombre })
        assertEquals(emptyList(), FuenteAutomatica.alternativas(listOf(f("480p Hindi", 9)), pedido))
    }

    @Test fun losNombresDeLosBotonesYSuTexto() {
        val e = EleccionCine()
        assertEquals(listOf("4K Latino", "1080p Latino"), e.objetivos.map { it.nombre }, "de fábrica")
        assertTrue(e.conSubtitulos); assertEquals("es-419", e.subtitulos); assertEquals("Latino / Español", nombreDeSubtitulos(e.subtitulos))
        assertEquals(listOf("4K Inglés", "720p Inglés"), e.conCalidad(1, CalidadFuente.Hd).copy(audio = "en").objetivos.map { it.nombre })
        assertEquals(listOf("1080p Original", "4K Original"), e.conCalidad(0, CalidadFuente.FullHd).copy(audio = IdiomaOriginal).objetivos.map { it.nombre }, "la misma en las dos: se intercambian")
        assertEquals("4K Español", ObjetivoFuente(CalidadFuente.CuatroK, "es").nombre); assertEquals("4K Portugués", ObjetivoFuente(CalidadFuente.CuatroK, "pt-BR").nombre)
        for (o in e.objetivos + ObjetivoFuente(CalidadFuente.Hd, null)) assertEquals(o, ObjetivoFuente.de(o.texto))
        assertNull(ObjetivoFuente.de(null)); assertNull(ObjetivoFuente.de("8k|es"))
        assertEquals(listOf("es-419", "es", "en", "tr"), idiomasParaElegir(listOf("en", "es", "es-419", "tr", "sq"), listOf("tr"), false))
        assertTrue("sq" in idiomasParaElegir(listOf("en", "sq"), emptyList(), true))
    }

    @Test fun losIdiomasQueSeOfrecen() {
        val todos = listOf("de", "en", "es", "es-419", "fr")
        assertEquals(listOf("es-419", "en"), idiomasOfrecidos(todos, listOf("es-419", "en"), false, "en"))
        assertEquals(listOf("es-419", "en", "fr"), idiomasOfrecidos(todos, listOf("es-419", "en"), false, "fr"), "el elegido siempre sale")
        assertEquals(listOf("es-419", "de", "es", "fr", "en").toSet(), idiomasOfrecidos(todos, listOf("es-419"), true, null).toSet())
        assertEquals("Español latino", nombreIdioma("es-419")); assertEquals("Inglés", nombreIdioma("en"))
    }
}
