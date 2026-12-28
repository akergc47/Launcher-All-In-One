package com.aio.shell

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.FamiliaControl
import com.aio.entrada.LocalDespachador
import com.aio.prueba.enHiloUi
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** La barra de botones: cómo se lee cada indicación, sus colores por marca, las teclas y que siempre quepa. */
class BarraBotonesTest {
    @Test fun cadaIndicacionSeParteEnSusBotones() {
        fun b(n: String) = ParteIndicacion.BotonDe(n)
        assertEquals(listOf(b("A")), partesDe("A"))
        assertEquals(listOf(b("LB"), b("RB")), partesDe("LB · RB"))
        assertEquals(listOf(ParteIndicacion.Palabra("Mantener"), b("L3")), partesDe("Mantener L3"))
        assertEquals(listOf(ParteIndicacion.Cruceta(setOf(Boton.Arriba, Boton.Abajo))), partesDe("↑ ↓"))
        assertEquals(listOf(ParteIndicacion.Cruceta(setOf(Boton.Izquierda, Boton.Derecha))), partesDe("← →"))
        assertEquals(listOf(b("Vista")), partesDe("View"))
        assertEquals(
            listOf(ParteIndicacion.Palabra("Mantener"), b("Vista"), ParteIndicacion.Palabra("y"), ParteIndicacion.Cruceta(setOf(Boton.Arriba, Boton.Abajo))), partesDe("Mantener Vista y ↑ ↓"),
        )
    }

    @Test fun losBotonesDeCaraTienenCuatroColoresDistintosEnCadaMarca() {
        for (f in FamiliaControl.entries) {
            assertEquals(4, listOf("A", "B", "X", "Y").map { colorDeCara(it, f) }.toSet().size, "$f")
            assertEquals(null, colorDeCara("LB", f))
        }
    }

    /** Las teclas que se muestran son las que de verdad hacen lo de cada botón. */
    @Test fun lasTeclasSonLasQueHacenLoMismo() {
        val teclas = mapOf(
            "Enter" to Key.Enter, "Esc" to Key.Escape, "X" to Key.X, "F" to Key.F, "Q" to Key.Q, "E" to Key.E, "RePág" to Key.PageUp, "AvPág" to Key.PageDown,
            "V" to Key.V, "Inicio" to Key.MoveHome, "M" to Key.M, "P" to Key.P,
        )
        val botones = mapOf("Vista" to Boton.Vista, "Menú" to Boton.Guia, "Guía" to Boton.Guia)
        for ((nombre, tecla) in TeclaDe) {
            var llego: Boton? = null
            val d = Despachador()
            d.agregar { e -> llego = e.boton; true }
            @OptIn(androidx.compose.ui.InternalComposeUiApi::class)
            for (t in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) d.tecla(KeyEvent(teclas.getValue(tecla), t))
            assertEquals(botones[nombre] ?: Boton.valueOf(nombre), llego, "$nombre se muestra como $tecla")
        }
    }

    /** En todas las pantallas el mismo orden: lo propio, el menú de inicio y, al final, B. */
    @Test fun siempreEstanElMenuDeInicioYB() {
        fun v(vararg p: Pista) = conMenuInicio(p.toList()).map { it.boton + " " + it.accion }
        assertEquals(listOf("A Elegir", "≡ Menú inicio", "B Atrás"), v(Pista("B", "Atrás"), Pista("A", "Elegir")))
        // en la raíz de una sección B también abre el menú: un solo letrero con los dos
        assertEquals(listOf("A Elegir", "≡ · B Menú inicio"), v(Pista("A", "Elegir")))
        assertEquals(listOf("A Elegir", "≡ · B Menú inicio"), v(Pista("A", "Elegir"), Pista("B", "Menú")))
        assertEquals(listOf(ParteIndicacion.BotonDe("Menú"), ParteIndicacion.BotonDe("B")), partesDe("≡ · B"))
    }

    /** Fuera de Cine: «Menú» y «Atrás» siempre, al final y con esas palabras. */
    @Test fun menuYAtrasEstanEnTodas() {
        fun v(vararg p: Pista) = conMenuYAtras(p.toList()).map { it.boton + " " + it.accion }
        assertEquals(listOf("A Abrir", "≡ Menú", "B Atrás"), v(Pista("A", "Abrir")))
        for (b in listOf("Regresar", "Salir", "Cerrar", "Cerrar (sube)", "Cerrar la búsqueda", "Regresar a la página del juego", "Inicio", "Menú")) assertEquals(listOf("A Abrir", "≡ Menú", "B Atrás"), v(Pista("B", b), Pista("A", "Abrir")), b)
        // lo que hace otra cosa lo sigue diciendo
        for (b in listOf("Cancelar", "Subir", "Regresarlo a su lugar", "Omitir guía")) assertEquals(listOf("≡ Menú", "B $b"), v(Pista("B", b)))
        assertEquals(listOf("≡ Cerrar menú", "B Atrás"), v(Pista("≡", "Cerrar menú"), Pista("B", "Cerrar menú")))
    }

    /** Todo lo que llevan los botones se dibuja a trazos: no depende de una tipografía. */
    @Test fun losGlifosNoDependenDeUnaTipografia() {
        for (f in FamiliaControl.entries) for (b in listOf("A", "B", "X", "Y", "LB", "RB", "LT", "RT")) {
            val t = com.aio.ui.GlifosBotones.etiqueta(b, f)
            assertTrue(seDibuja(t) || (f == FamiliaControl.PlayStation && colorDeCara(b, f) != null), "$f $b: $t")
        }
    }

    @Test fun nuncaSeSaleDeLaVentana() = enHiloUi {
        val pistas = List(9) { Pista("Mantener L3", "Una indicación más bien larga $it") }
        for (ancho in listOf(1440, 900)) {
            val registro = RegistroMedidas()
            val e = ImageComposeScene(ancho, 60, Density(1f)) {
                CompositionLocalProvider(LocalRegistroMedidas provides registro, LocalDespachador provides Despachador()) { ConEstiloBase { BarraBotones(pistas) } }
            }
            try {
                e.render(0); e.render(1_000_000L)
                val textos = registro.todas().filter { it.tipo == "txt" }
                assertTrue(textos.any { it.valor.endsWith("8") }, "sale la última")
                assertTrue(textos.all { it.x >= 0f && it.x < ancho }, "a $ancho: ${textos.map { it.x }}")
            } finally { e.close() }
        }
    }
}
