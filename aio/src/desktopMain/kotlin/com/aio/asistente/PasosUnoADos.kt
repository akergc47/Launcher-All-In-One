package com.aio.asistente

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.alinearCss
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.sombras
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/** «¿Cómo lo vas a usar más?»: decide el modo Big Picture (Configuración › Juegos › Menú rápido y Big Picture). */
enum class ModoUso(val titulo: String) {
    Control("Con control"),
    TecladoMouse("Con teclado y mouse"),
    Ambos("Con ambos"),
    Tactil("Pantalla táctil"),
}

/** Lo que dice el paso 1 debajo de los botones, según lo elegido. */
fun ModoUso.explicacion(): String = when (this) {
    ModoUso.Control -> "AIO se maneja siempre con control (Big Picture), conectado o no."
    ModoUso.TecladoMouse, ModoUso.Tactil -> "AIO se queda siempre en modo escritorio, con o sin control conectado."
    ModoUso.Ambos -> "Esto decide si AIO abre en Big Picture o en modo escritorio. Cambia solo cuando conectas o sueltas el control."
}

/**
 * Paso 1: «Bienvenido a AIO» (PrimerInicioBienvenida). El idioma es solo informativo: AIO está en español (México).
 * [avisoRespaldo]: lo que pasó con «Traer mis ajustes de otra PC».
 */
@Composable
fun PrimerInicioBienvenida(
    modo: ModoUso,
    modifier: Modifier = Modifier,
    avisoRespaldo: String? = null,
    alElegirModo: (ModoUso) -> Unit = {},
    alTraerAjustes: () -> Unit = {},
    nav: NavegacionPaso = NavegacionPaso(alAtras = null),
) {
    val acento = LocalAioTema.current.acento
    MarcoPaso(0, "Bienvenido a AIO", "Vamos a dejar todo listo en unos minutos.", nav, modifier) {
        FilaCss(separacion = 28.dp, alinear = AlinearCss.Centro) {
            CajaCss(
                Modifier.flexCss(encoger = 0f).size(150.dp)
                    .sombras(42f, Sombra(Color(0xFF7C5CFF).copy(alpha = 0.45f), y = 20f, desenfoque = 70f))
                    .clip(RoundedCornerShape(42.dp)).background(acento),
                alineacion = Alignment.Center,
            ) { Texto("AIO", titulo(52.sp, FontWeight.ExtraBold), sinCorte = true) }
            ColumnaCss(separacion = 10.dp) {
                Texto(
                    "Tus juegos, tu música y Cine en un solo lugar. Se maneja igual de bien con control o con teclado y mouse.",
                    texto(17.sp, color = AioColores.TextoSecundario, interlineado = 25.5.sp),
                )
            }
        }
        ColumnaCss(separacion = 10.dp) {
            Texto("Idioma", texto(14.sp, FontWeight.Bold))
            FilaCss(separacion = 10.dp) {
                FilaCss(
                    Modifier.height(48.dp).defaultMinSize(minWidth = 320.dp).clip(RoundedCornerShape(14.dp)).background(AioColores.Tarjeta).padding(horizontal = 16.dp),
                    separacion = 10.dp,
                ) {
                    AioIcono(AioIconos.Navegador, AioColores.Texto, 18.dp)
                    Texto("Español (México)", texto(14.sp, FontWeight.SemiBold), Modifier.pesoCss(), sinCorte = true)
                    Texto("Único idioma de AIO", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                }
            }
        }
        ColumnaCss(separacion = 10.dp) {
            Texto("¿Cómo lo vas a usar más?", texto(14.sp, FontWeight.Bold))
            FilaCss(separacion = 8.dp, envolver = true) {
                for (m in ModoUso.entries) {
                    val activo = m == modo
                    Boton(
                        Modifier.accion("modo:$m", 999.dp) { alElegirModo(m) },
                        fondo = if (activo) Color(0xFFF2F4F8) else AioColores.Boton,
                        forma = RoundedCornerShape(999.dp),
                        relleno = PaddingValues(vertical = 9.dp, horizontal = 16.dp),
                        clase = "chip",
                    ) {
                        Texto(
                            m.titulo,
                            texto(14.sp, if (activo) FontWeight.ExtraBold else FontWeight.Normal, if (activo) Color(0xFF0B0D12) else AioColores.TextoSecundario),
                            sinCorte = true,
                        )
                    }
                }
            }
            Texto(modo.explicacion(), texto(12.sp, color = AioColores.Apagado))
        }
        ColumnaCss(Modifier.alinearCss(AlinearCss.Inicio), separacion = 6.dp) {
            Boton(
                Modifier.accion("traerAjustes", 12.dp, alElegir = alTraerAjustes),
                fondo = Color.Transparent,
                relleno = PaddingValues(start = 0.dp, top = 10.dp, end = 16.dp, bottom = 10.dp),
            ) {
                AioIcono(AioIconos.Subir, AioColores.TextoSecundario, 16.dp)
                Texto("Traer mis ajustes de otra PC (archivo de respaldo)", texto(14.sp, color = AioColores.TextoSecundario), sinCorte = true)
            }
            if (avisoRespaldo != null) Texto(avisoRespaldo, texto(12.sp, color = AioColores.Verde))
        }
    }
}

/** Lo que dice el paso 2 de la carpeta elegida: su ruta y cuánto espacio hay en ese disco. */
class DatosCarpetaPrincipal(val ruta: String, val libre: String, val nombre: String)

/**
 * Paso 2: «¿Dónde guardamos todo?» (PrimerInicioCarpetas). Lo que se ve en «Así quedará organizado» es lo que de verdad
 * se guarda ahí: los juegos que bajes (Descargas de juegos), tus videos de inicio, la música descargada y los respaldos.
 */
@Composable
fun PrimerInicioCarpetas(
    carpeta: DatosCarpetaPrincipal,
    modifier: Modifier = Modifier,
    alCambiar: () -> Unit = {},
    nav: NavegacionPaso = NavegacionPaso(),
) {
    MarcoPaso(1, "¿Dónde guardamos todo?", "Elige una carpeta principal. AIO crea dentro una carpeta para cada cosa.", nav, modifier) {
        FilaCss(separacion = 12.dp) {
            FilaCss(
                Modifier.pesoCss().height(52.dp).clip(RoundedCornerShape(14.dp)).background(AioColores.Tarjeta).padding(horizontal = 16.dp),
                separacion = 10.dp,
            ) {
                AioIcono(AioIconos.Carpeta, AioColores.Texto, 19.dp)
                Texto(carpeta.ruta, texto(16.sp, FontWeight.SemiBold), Modifier.pesoCss(), lineas = 1)
                Texto(carpeta.libre, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
            Boton(
                Modifier.height(52.dp).accion("cambiarCarpeta", 12.dp, alElegir = alCambiar),
                relleno = PaddingValues(horizontal = 16.dp),
            ) { Texto("Cambiar…", texto(14.sp), sinCorte = true) }
        }
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(vertical = 12.dp, horizontal = 16.dp)) {
            Texto("ASÍ QUEDARÁ ORGANIZADO", texto(12.sp, FontWeight.Bold, AioColores.Apagado), Modifier.padding(top = 4.dp, bottom = 6.dp), sinCorte = true)
            @Composable fun Rama(sangria: Int, icono: androidx.compose.ui.graphics.vector.ImageVector, color: Color, nombre: String, negrita: Boolean, nota: String? = null) {
                FilaCss(Modifier.padding(start = sangria.dp, top = 7.dp, bottom = 7.dp), separacion = 10.dp) {
                    AioIcono(icono, color, 17.dp)
                    Texto(nombre, texto(14.sp, if (negrita) FontWeight.Bold else FontWeight.SemiBold), sinCorte = true)
                    if (nota != null) Texto(nota, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                }
            }
            Rama(14, AioIconos.Carpeta, AioColores.Naranja, carpeta.nombre, true)
            Rama(42, AioIconos.Juegos, AioColores.TextoSecundario, "Juegos", false)
            Rama(70, AioIconos.Carpeta, AioColores.Naranja, "<nombre del juego>", false, "— instalador y archivos de cada juego que bajes con AIO")
            Rama(70, AioIconos.Carpeta, AioColores.Naranja, "Videos de inicio", false, "— tus videos para abrir AIO")
            Rama(42, AioIconos.Musica, AioColores.TextoSecundario, "Música", false)
            Rama(70, AioIconos.Carpeta, AioColores.Naranja, "<artista> \\ <álbum>", false, "— canción + letra + portada")
            Rama(42, AioIconos.Sincronizar, AioColores.TextoSecundario, "Respaldos", false, "— los archivos de respaldo que guardes desde Configuración")
        }
        FilaCss(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF15202B)).padding(vertical = 12.dp, horizontal = 16.dp), separacion = 10.dp) {
            AioIcono(AioIconos.Destello, Color(0xFF4DA3FF), 18.dp)
            Texto(
                "Tus juegos ya instalados en Steam, Epic, Xbox, etc. se quedan donde están; AIO solo los encuentra y los agrega.",
                texto(12.sp, color = Color(0xFFC9D9EA)),
            )
        }
    }
}
