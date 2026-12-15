package com.aio.entrada

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** El servicio HID con un bus falso: sin Windows ni aparatos, comprueba que lo que llega se convierte en lecturas y que la vibración sale. */
class HidServicioTest {
    private class AparatoFalso(private val reportes: LinkedBlockingQueue<ByteArray>) : AparatoHid {
        val escritos = CopyOnWriteArrayList<ByteArray>()
        @Volatile var cerrado = false
        override fun leer(buffer: ByteArray, esperaMs: Int): Int {
            if (cerrado) return -1
            val r = reportes.poll(minOf(esperaMs, 50).toLong(), java.util.concurrent.TimeUnit.MILLISECONDS) ?: return 0
            if (r.isEmpty()) return -1 // el aparato se fue
            r.copyInto(buffer)
            return r.size
        }
        override fun escribir(datos: ByteArray): Boolean { escritos += datos.copyOf(); return true }
        override fun caracteristica(numero: Int, largo: Int): ByteArray? = null
        override fun cerrar() { cerrado = true }
    }

    private class BusFalso(val infos: List<InfoHid>, val aparatos: Map<String, AparatoFalso>) : BusHid {
        override fun listar() = infos
        override fun abrir(info: InfoHid): AparatoHid? = aparatos[info.ruta]
    }

    private fun dualSenseUsb(botones0: Int): ByteArray = ByteArray(64).also {
        it[0] = 0x01
        for (i in 1..4) it[i] = 128.toByte()
        it[8] = botones0.toByte()
        it[53] = 0x07
    }

    private fun esperar(maxMs: Long = 3000, cond: () -> Boolean): Boolean {
        val fin = System.currentTimeMillis() + maxMs
        while (System.currentTimeMillis() < fin) { if (cond()) return true; Thread.sleep(10) }
        return cond()
    }

    private val infoDs = InfoHid("\\\\?\\hid#vid_054c&pid_0ce6#1", 0x054C, 0x0CE6, "Wireless Controller", bluetooth = false, largoEntrada = 64, largoSalida = 64, largoCaracteristica = 0, pagina = 1, uso = 5)

    @Test fun unDualSenseConectadoSeLeeYVibra() {
        val cola = LinkedBlockingQueue<ByteArray>()
        val ap = AparatoFalso(cola)
        val servicio = ServicioHid(BusFalso(listOf(infoDs), mapOf(infoDs.ruta to ap)))
        assertTrue(servicio.habilitado)
        servicio.iniciar()
        try {
            assertTrue(esperar { servicio.fuentes().isNotEmpty() }, "se abre el aparato que lista el bus")
            val f = servicio.fuentes().single()
            cola += dualSenseUsb(0x08 or 0x20)
            assertTrue(esperar { f.lectura()?.botones == setOf(Boton.A) }, "✕ llega como A")
            val info = assertNotNull(f.info())
            assertEquals("DualSense", info.nombre)
            assertEquals(FamiliaControl.PlayStation, info.familia)
            assertEquals("USB", info.conexion)
            assertTrue(info.vibra)
            assertEquals("75 %", info.bateria)
            assertTrue(f.vibrar(100, 200), "se escribe el reporte de salida")
            val r = ap.escritos.last { it.size == 64 }
            assertEquals(0x02, r[0].toInt()); assertEquals(200, r[3].toInt() and 0xFF); assertEquals(100, r[4].toInt() and 0xFF)
        } finally { servicio.detener() }
        assertTrue(ap.cerrado, "al detener se cierra el aparato")
    }

    @Test fun siElAparatoSeVaDejaDeEstar() {
        val cola = LinkedBlockingQueue<ByteArray>()
        val ap = AparatoFalso(cola)
        val servicio = ServicioHid(BusFalso(listOf(infoDs), mapOf(infoDs.ruta to ap)))
        servicio.iniciar()
        try {
            assertTrue(esperar { servicio.fuentes().isNotEmpty() })
            cola += ByteArray(0)
            assertTrue(esperar { servicio.fuentes().isEmpty() }, "una lectura de −1 lo saca de la lista")
        } finally { servicio.detener() }
    }

    @Test fun unJoyConPideElReporteEstandarYSeLee() {
        val info = InfoHid("\\\\?\\hid#vid_057e&pid_2007#1", 0x057E, 0x2007, "Joy-Con (R)", bluetooth = true, largoEntrada = 49, largoSalida = 49, largoCaracteristica = 0, pagina = 1, uso = 5)
        val cola = LinkedBlockingQueue<ByteArray>()
        val ap = AparatoFalso(cola)
        val servicio = ServicioHid(BusFalso(listOf(info), mapOf(info.ruta to ap)))
        servicio.iniciar()
        try {
            assertTrue(esperar { servicio.fuentes().isNotEmpty() })
            assertTrue(esperar { ap.escritos.isNotEmpty() }, "al abrirlo se le pide el reporte 0x30")
            assertEquals(0x01, ap.escritos.first()[0].toInt())
            assertEquals(0x30, ap.escritos.first()[11].toInt())
            val f = servicio.fuentes().single()
            val r = ByteArray(49); r[0] = 0x30; r[2] = 0x80.toByte(); r[3] = 0x08 // A de Nintendo (derecha) = B
            cola += r
            assertTrue(esperar { f.lectura()?.botones == setOf(Boton.B) })
            val i = assertNotNull(f.info())
            assertEquals(FamiliaControl.Nintendo, i.familia)
            assertEquals("Joy-Con (D)", i.nombre)
            assertFalse(i.vibra, "con AIO el Joy-Con no vibra: no se promete")
            assertFalse(f.vibrar(200, 200))
        } finally { servicio.detener() }
    }

    @Test fun sinBusNoHayNada() {
        val s = ServicioHid(SinHid)
        assertFalse(s.habilitado)
        s.iniciar()
        assertTrue(s.fuentes().isEmpty())
        s.detener()
    }
}
