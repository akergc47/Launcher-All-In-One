package com.aio.cine.reproductor

import org.json.JSONObject
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PreferenciasReproductorTest {
    private val carpeta: File = createTempDirectory("aio-reproductor").toFile()
    private val archivo = File(carpeta, "cine-reproductor.json")

    @AfterTest fun limpiar() { carpeta.deleteRecursively() }

    @Test fun todoSeGuardaYSeLeeIgual() {
        val p = PreferenciasReproductor(archivo)
        var avisos = 0
        p.alCambiar = { avisos++ }
        p.cambiar {
            it.copy(
                paso = 30, horaFin = false, horaActual = false, vistaPrevia = false, segmentosEnBarra = false, datosEncima = true, mantenerAcelera = false,
                gestosMouse = false, igualarFrecuencia = true, botonesOcultos = setOf(BotonReproductor.Velocidad), aspecto = AspectoVideo.Rellenar, retardoAudio = -150,
                recordarAudio = true, porDispositivo = true, retardos = mapOf("wasapi/{a}" to 120), ganancia = 6, suave = true, dialogo = 2, lugarSecundario = LugarSecundario.Encima,
            ).moverBoton(BotonReproductor.Audio, -1)
        }
        assertEquals(p.datos, PreferenciasReproductor(archivo).datos)
        assertEquals(1, avisos)
        p.cambiar { it }
        assertEquals(1, avisos, "sin cambios no avisa ni guarda")
    }

    @Test fun loQueFalteONoSeEntiendaQuedaComoDeFabrica() {
        archivo.writeText("""{"paso": 7, "ganancia": 99, "dialogo": -3, "botones": ["audio", "nada", "audio"], "estilos": [{"nombre": "sin id"}], "estiloElegido": null}""")
        val d = PreferenciasReproductor(archivo).datos
        assertEquals(10, d.paso)
        assertEquals(10, d.ganancia)
        assertEquals(0, d.dialogo)
        assertEquals(BotonReproductor.Audio, d.botones.first())
        assertEquals(BotonReproductor.entries.toSet(), d.botones.toSet(), "los que faltan van al final")
        assertEquals(BotonReproductor.entries.size, d.botones.size)
        assertEquals(EstiloSubtitulos.DeFabrica, d.estilos)
        assertNull(d.estiloElegido)
        archivo.writeText("no es json")
        assertEquals(DatosReproductor(), PreferenciasReproductor(archivo).datos)
    }

    @Test fun lasDosCalidadesYLoQueSeTeniaAntes() {
        fun de(j: String): List<CalidadFuente> { archivo.writeText(j); return PreferenciasReproductor(archivo).datos.calidades }
        val fabrica = listOf(CalidadFuente.CuatroK, CalidadFuente.FullHd)
        assertEquals(fabrica, DatosReproductor().calidades)
        for (antes in listOf("1080p", "4k", "otra")) assertEquals(fabrica, de("""{"calidadFuente": "$antes", "idiomas": ["en"]}"""), "de una sola calidad: $antes")
        assertEquals(listOf("en"), PreferenciasReproductor(archivo).datos.idiomas, "lo demás se queda")
        assertEquals(listOf(CalidadFuente.Hd, CalidadFuente.CuatroK), de("""{"calidades": ["720p", "720p"]}"""), "siempre dos distintas")
        val p = PreferenciasReproductor(archivo)
        p.cambiar { it.copy(calidades = listOf(CalidadFuente.FullHd, CalidadFuente.Hd), alDia = 20) }
        assertEquals(p.datos, PreferenciasReproductor(archivo).datos)
    }

    @Test fun losBotonesSeOrdenanYSeOcultan() {
        val d = DatosReproductor()
        assertEquals(d, d.moverBoton(d.botones.first(), -1), "el primero no sube más")
        assertEquals(listOf(BotonReproductor.Episodios, BotonReproductor.ImagenEnImagen), d.moverBoton(BotonReproductor.ImagenEnImagen, 1).botones.take(2))
        assertTrue(BotonReproductor.Fuentes !in d.copy(botonesOcultos = setOf(BotonReproductor.Fuentes)).visibles)
    }

    @Test fun elRetardoSeRecuerdaSoloSiSePideYPorDispositivo() {
        val d = DatosReproductor()
        assertEquals(0, d.conRetardo(200, "tv").retardoDe("tv"), "sin recordar no se guarda")
        val todos = d.copy(recordarAudio = true).conRetardo(200, "tv")
        assertEquals(200, todos.retardoDe("audífonos"))
        val uno = d.copy(recordarAudio = true, porDispositivo = true).conRetardo(200, "tv")
        assertEquals(200, uno.retardoDe("tv"))
        assertEquals(0, uno.retardoDe("audífonos"))
        assertTrue(uno.conRetardo(0, "tv").retardos.isEmpty(), "en cero ya no se guarda")
    }

    @Test fun losEstilosSeGuardanSeRenombranSeRecorrenYSeBorran() {
        val p = PreferenciasReproductor(archivo)
        val fabrica = EstiloSubtitulos.DeFabrica
        assertEquals(fabrica[1], p.siguienteEstilo(fabrica[0]))
        assertEquals(fabrica[0], p.siguienteEstilo(fabrica.last()), "da la vuelta")
        val grande = fabrica[1].copy(tamano = 40)
        assertNull(p.estiloDe(grande), "no está guardado")
        val mio = p.guardarEstilo(grande, "  ")
        assertEquals("Mi estilo 1", mio.nombre)
        assertEquals("Mi estilo 2", p.nombreSugerido())
        assertEquals(mio, p.estiloDe(grande))
        p.renombrarEstilo(mio.id, "Sala"); p.renombrarEstilo(mio.id, "   ")
        assertEquals("Sala", p.datos.estilos.last().nombre)
        // el guardado en uso cambia con lo que se le mueve
        p.actualizarElegido(grande.copy(tamano = 44))
        assertEquals(44, p.datos.estilos.last().tamano)
        assertEquals("Sala", p.datos.estilos.last().nombre)
        p.datos.estilos.map { it.id }.forEach(p::borrarEstilo)
        assertEquals(1, p.datos.estilos.size, "el último no se borra")
        assertEquals(mio.id, PreferenciasReproductor.leer(JSONObject(archivo.readText())).estiloElegido)
        val q = PreferenciasReproductor()
        q.elegirEstilo("caja"); q.borrarEstilo("caja")
        assertNull(q.datos.estiloElegido, "el elegido que se borra deja de estarlo")
    }
}
