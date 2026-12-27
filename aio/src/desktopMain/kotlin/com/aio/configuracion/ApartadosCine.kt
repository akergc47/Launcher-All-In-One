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
    val alProbar: () -> Unit = {},
    val alAbrirLossless: () -> Unit = {},
)

private val PasosPerfil = listOf(
    "Lossless Scaling debe estar instalado (es de pago en Steam). AIO no lo instala ni crea el perfil.",
    "Cine debe estar en ventana o sin bordes, nunca en pantalla completa exclusiva. AIO ya abre Cine sin bordes.",
    "En Lossless Scaling crea un perfil llamado «Cine AIO» y elige el programa de AIO.",
    "Si ves un contador de fotogramas en la película es el de Lossless Scaling: apaga «Draw FPS» en ese perfil.",
    "Generación de fotogramas: LSFG 1.1, modo Fixed, ×2 (30 → 60 y 24 → 48; ×3 solo con un monitor de 144 Hz). Usuarios de foros la recomiendan para películas y series porque el ritmo de cuadros es constante; LSFG 3 queda para juegos.",
    "Escalado: Off. En video, el escalado da resultados irregulares según los reportes; aquí solo se generan fotogramas.",
    "Captura: prueba WGC y DXGI y deja la que no parpadee.",
    "Cierra overlays (Steam, Discord, grabación, RTSS). Un overlay encima puede cortar la generación de fotogramas.",
    "En la película, el botón «LS» es verde cuando Lossless Scaling está activado, y gris y tachado cuando no. Si quieres otro dibujo, guarda «lossless.png» o «lossless.svg» en la carpeta Iconos de los datos de AIO.",
    "Si al adelantar o cambiar de episodio se pierde el efecto, presiona tu atajo de Lossless Scaling en el teclado.",
)

/** 60 FPS con Lossless Scaling: si se enciende solo y, en su panel, el perfil que hay que crear y la prueba. */
fun apartadoSesentaFps(p: PreferenciasJuegos, a: AccionesSesentaFps = AccionesSesentaFps()) = ContenidoPagina(
    listOf(
        grupo(
            "60 FPS con Lossless Scaling",
            si("ls:auto", "Activar al empezar una película o serie", "AIO envía el atajo cuando el reproductor ya está en pantalla. El atajo y la ruta son los de Juegos › Mientras juegas.", p.losslessCineAlEmpezar) { p.losslessCineAlEmpezar = it },
            FilaPanel("ls:perfil", "Preparar Lossless Scaling para Cine", "Crear el perfil «Cine AIO» (una sola vez) y probarlo con un video corto.", "Ver pasos", cuerpo = { PasosDelPerfil() }) {
                listOf(
                    grupo(
                        "",
                        boton("ls:abrir", "Abrir Lossless Scaling", "", "Abrir", hacer = a.alAbrirLossless),
                        boton("ls:probar", "Probar con un video de muestra", "Abre Cine con un video corto para ver si el efecto funciona.", "Probar", hacer = a.alProbar),
                    ),
                )
            },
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
