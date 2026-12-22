package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.aio.cine.FilaPanel
import com.aio.juegos.PreferenciasJuegos
import com.aio.ui.AioColores
import com.aio.ui.Texto
import com.aio.ui.texto

/* Cine: aquí solo está el apartado de los 60 FPS; las filas de los demás las arma el motor de Cine (MotorCine.ajustes). */

class AccionesSesentaFps(
    val alCambiarAtajo: () -> Unit = {},
    val alProbar: () -> Unit = {},
    val alAbrirLossless: () -> Unit = {},
)

private val PasosPerfil = listOf(
    "Lossless Scaling debe estar instalado (es de pago en Steam). AIO no lo instala ni crea el perfil.",
    "Cine debe estar en ventana o sin bordes, nunca en pantalla completa exclusiva. AIO ya abre Cine sin bordes.",
    "En Lossless Scaling crea un perfil llamado «Cine AIO» y elige el programa de AIO.",
    "Generación de fotogramas: LSFG 1.1, modo Fixed, ×2. Usuarios de foros la recomiendan para películas y series porque el ritmo de cuadros es constante; LSFG 3 queda para juegos.",
    "Escalado: Off. En video, el escalado da resultados irregulares según los reportes; aquí solo se generan fotogramas.",
    "Captura: prueba WGC y DXGI y deja la que no parpadee.",
    "Cierra overlays (Steam, Discord, grabación, RTSS). Un overlay encima puede cortar la generación de fotogramas.",
    "Si al adelantar o cambiar de episodio se pierde el efecto, presiona tu atajo de Lossless Scaling en el teclado.",
)

/** 60 FPS con Lossless Scaling: cuándo se manda el atajo, a cuántos fotogramas, el perfil que hay que crear y las pruebas. */
fun apartadoSesentaFps(p: PreferenciasJuegos, atajo: String, capturando: Boolean, a: AccionesSesentaFps = AccionesSesentaFps()) = ContenidoPagina(
    listOf(
        grupo(
            "60 FPS con Lossless Scaling",
            si("ls:auto", "Activar al empezar una película o serie", "AIO envía el atajo cuando el reproductor ya está en pantalla.", p.losslessCineAlEmpezar) { p.losslessCineAlEmpezar = it },
            filaAtajoLossless("ls:atajo", "Atajo de Lossless Scaling en Cine", atajo, capturando, a.alCambiarAtajo),
            uno(
                "ls:destino", "Destino de fotogramas",
                "Lossless Scaling multiplica los fotogramas: 60 fps exactos salen de contenido a 30 fps. Una película a 24 fps queda en 48 (×2) o 72 (×3).",
                listOf(false, true), p.losslessCineTriple, { if (it) "Triple (×3)" else "Doble (×2)" },
                detalle = {
                    if (it) "24 → 72 fps. Solo si tu monitor llega a 144 Hz. Pon ×3 también en tu perfil de Lossless Scaling: AIO solo envía el atajo"
                    else "Recomendado. 30 → 60 fps y 24 → 48 fps. Es lo que menos artefactos deja"
                },
            ) { p.losslessCineTriple = it },
            FilaPanel("ls:perfil", "Crear el perfil «Cine AIO»", "Se hace una sola vez en Lossless Scaling, con estos pasos.", "Ver pasos", cuerpo = { PasosDelPerfil() }) {
                listOf(grupo("", boton("ls:abrir", "Abrir Lossless Scaling", "", "Abrir", hacer = a.alAbrirLossless)))
            },
            boton("ls:probar", "Probar con un video de muestra", "Abre Cine con un video corto para ver si el efecto funciona.", "Probar", hacer = a.alProbar),
        ),
    ),
)

@Composable
private fun PasosDelPerfil() {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.n)).background(AioColores.Fondo).padding(horizontal = 24.n, vertical = 18.n), verticalArrangement = Arrangement.spacedBy(10.n)) {
        PasosPerfil.forEachIndexed { i, p ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.n)) {
                Box(Modifier.size(28.n).clip(CircleShape).background(ColoresAjustes.Apagado), contentAlignment = Alignment.Center) { Texto("${i + 1}", texto(15.ns, FontWeight.Bold), sinCorte = true) }
                Texto(p, texto(16.ns, color = ColoresAjustes.Ayuda), Modifier.weight(1f).padding(top = 3.n))
            }
        }
    }
}
