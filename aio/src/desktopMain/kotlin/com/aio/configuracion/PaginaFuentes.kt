package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.juegos.CampoTexto
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.cajaCss
import com.aio.ui.flexCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto

/** Una de tus fuentes de juegos en Configuración. */
data class FuenteAjuste(
    val id: String,
    val nombre: String,
    /** El enlace o la ruta del archivo. */
    val direccion: String,
    /** «2 431 juegos · hace 3 h» o el problema. */
    val detalle: String,
    val error: Boolean = false,
    val activa: Boolean = true,
    /** Lo que pasó al leerla (para «Ver detalle»). */
    val informe: String? = null,
    /** 0 Confiable, 1 Sin evaluar, 2 Con precaución, 3 No confiable. */
    val confianza: Int = 1,
    val favorita: Boolean = false,
)

/** Un servicio de descarga (TorBox, Real-Debrid, AllDebrid). */
data class ServicioDescarga(val servicio: ServicioClave, val siglas: String, val nombre: String, val conectado: Boolean, val queHace: String)

/** «Al descargar». */
data class AjustesAlDescargar(val carpeta: String, val aLaVez: Int, val extraer: Boolean)

/** Lo que se abre en la página: agregar una fuente, el menú «⋮» o el detalle del problema de una fuente. */
class EstadoPaginaFuentes {
    var agregando by mutableStateOf(false)
    var direccion by mutableStateOf("")
    var menu by mutableStateOf<String?>(null)
    var detalle by mutableStateOf<String?>(null)
    val pedirDireccion = FocusRequester()
}

/** Lo que hacen los botones de la página. */
class AccionesFuentes(
    val alAgregar: (String) -> Unit = {},
    val alElegirArchivo: () -> String? = { null },
    val alActualizarTodas: () -> Unit = {},
    val alActivar: (FuenteAjuste, Boolean) -> Unit = { _, _ -> },
    val alActualizar: (FuenteAjuste) -> Unit = {},
    val alQuitar: (FuenteAjuste) -> Unit = {},
    val alConfianza: (FuenteAjuste, Int) -> Unit = { _, _ -> },
    val alFavorita: (FuenteAjuste) -> Unit = {},
    val alConectar: (ServicioDescarga) -> Unit = {},
    val alDesconectar: (ServicioDescarga) -> Unit = {},
    val alCambiarCarpeta: () -> Unit = {},
    val alCambiarALaVez: () -> Unit = {},
    val alExtraer: (Boolean) -> Unit = {},
)

private val Confianzas = listOf("Confiable", "Sin evaluar", "Con precaución", "No confiable")

/**
 * Configuración › Juegos › Descargas de otras fuentes (ilustración: AjustesFuentes.dc.html): el aviso, tus listas
 * JSON (agregar, actualizar, prender o apagar cada una y su menú), los servicios de descarga y qué pasa al descargar.
 * [ocupado]: «Leyendo Mi fuente 1…» mientras se lee una fuente.
 */
@Composable
fun PaginaFuentes(
    fuentes: List<FuenteAjuste>,
    servicios: List<ServicioDescarga>,
    ajustes: AjustesAlDescargar,
    estado: EstadoPaginaFuentes = remember { EstadoPaginaFuentes() },
    acciones: AccionesFuentes = AccionesFuentes(),
    ocupado: String? = null,
) {
    val acento = LocalAioTema.current.acento
    FilaCss(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF2B2113)).padding(vertical = 12.dp, horizontal = 16.dp),
        separacion = 10.dp,
    ) {
        AioIcono(AioIconos.i052, AioColores.Naranja, 18.dp)
        Texto(
            "AIO no trae fuentes incluidas. Solo se usan las listas JSON que tú agregues; tú eres responsable de lo que descargas.",
            texto(12.sp, color = Color(0xFFEBD9B8)), Modifier.pesoCss(1f),
        )
    }
    ColumnaCss(separacion = 8.dp) {
        FilaCss(Modifier.fillMaxWidth().padding(start = 4.dp), justificar = Justificar.Entre) {
            Texto("MIS FUENTES (JSON)", texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), sinCorte = true)
            FilaCss(separacion = 8.dp) {
                Boton(Modifier.accion("actualizarTodas", 12.dp, alElegir = acciones.alActualizarTodas), relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp)) {
                    AioIcono(AioIconos.i021, AioColores.Texto, 15.dp)
                    Texto("Actualizar todas", texto(13.sp), sinCorte = true)
                }
                Boton(
                    Modifier.accion("agregarFuente", 12.dp) {
                        estado.agregando = !estado.agregando
                        if (estado.agregando) runCatching { estado.pedirDireccion.requestFocus() }
                    },
                    fondo = acento, relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp),
                ) {
                    AioIcono(AioIconos.i053, AioColores.Texto, 15.dp)
                    Texto("Agregar fuente", texto(13.sp), sinCorte = true)
                }
            }
        }
        if (estado.agregando) AgregarFuente(estado, acciones)
        ocupado?.let { Texto(it, texto(12.sp, color = AioColores.TextoSecundario), Modifier.padding(start = 4.dp)) }
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(vertical = 2.dp, horizontal = 4.dp)) {
            if (fuentes.isEmpty()) {
                Texto(
                    "Todavía no tienes fuentes. Con «Agregar fuente» pega el enlace de una lista JSON (como las de Hydra) o elige un archivo de tu PC.",
                    texto(12.sp, color = AioColores.Apagado), Modifier.padding(vertical = 12.dp, horizontal = 14.dp),
                )
            }
            fuentes.forEach { f -> FilaFuente(f, estado, acciones) }
        }
    }
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Servicios de descarga (opcional)")
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(vertical = 2.dp, horizontal = 4.dp)) {
            servicios.forEach { s ->
                FilaCss(Modifier.fillMaxWidth().lineaAbajo().padding(vertical = 12.dp, horizontal = 14.dp), separacion = 12.dp) {
                    CajaCss(Modifier.flexCss(encoger = 0f).size(36.dp).clip(RoundedCornerShape(10.dp)).background(AioColores.Boton), alineacion = Alignment.Center) {
                        Texto(s.siglas, texto(12.sp, FontWeight.ExtraBold), sinCorte = true)
                    }
                    ColumnaCss(Modifier.pesoCss(1f)) {
                        Texto(s.nombre, texto(14.sp, FontWeight.Bold))
                        Texto(if (s.conectado) "Conectado · ${s.queHace}" else "Sin conectar", texto(12.sp, color = AioColores.Apagado))
                    }
                    Boton(
                        Modifier.accion("servicio:${s.servicio.name}", 12.dp) { if (s.conectado) acciones.alDesconectar(s) else acciones.alConectar(s) },
                        relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp),
                    ) { Texto(if (s.conectado) "Desconectar" else "Conectar", texto(13.sp), sinCorte = true) }
                }
            }
        }
    }
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Al descargar")
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(4.dp)) {
            FilaAjuste(
                AioIconos.i017, "Carpeta de juegos", ajustes.carpeta.trimEnd('\\', '/') + "\\<juego>", linea = true,
                Modifier.accion("carpetaJuegos", 12.dp, alElegir = acciones.alCambiarCarpeta),
            ) {
                Texto("Cambiar", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
            }
            FilaAjuste(
                AioIconos.Descargar, "Descargas a la vez", "", linea = true,
                Modifier.accion("aLaVez", 12.dp, alElegir = acciones.alCambiarALaVez),
            ) {
                Texto("${ajustes.aLaVez}", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
            }
            FilaAjuste(
                AioIconos.i039, "Instalar o extraer al terminar", "Y borrar los archivos temporales", linea = true,
                Modifier.accion("extraer", 12.dp) { acciones.alExtraer(!ajustes.extraer) },
            ) { Interruptor(ajustes.extraer) }
        }
    }
}

/** Pegar el enlace o elegir el archivo, y «Agregar». */
@Composable
private fun AgregarFuente(estado: EstadoPaginaFuentes, acciones: AccionesFuentes) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(14.dp), separacion = 10.dp) {
        FilaCss(
            Modifier.fillMaxWidth().accion("direccionFuente", 10.dp) { runCatching { estado.pedirDireccion.requestFocus() } }
                .height(40.dp).cajaCss(AioColores.Fondo, 10.dp).padding(horizontal = 12.dp),
            separacion = 8.dp,
        ) {
            AioIcono(AioIconos.Enlace, AioColores.Apagado, 16.dp)
            CampoTexto(
                estado.direccion, estado.direccion.ifEmpty { "Pega el enlace (https://…) o la ruta de un archivo .json" },
                texto(13.sp, color = if (estado.direccion.isEmpty()) AioColores.Apagado else AioColores.Texto),
                { estado.direccion = it }, Modifier.pesoCss(1f), estado.pedirDireccion,
            )
        }
        FilaCss(separacion = 8.dp) {
            Boton(
                Modifier.accion("elegirArchivoFuente", 12.dp) { acciones.alElegirArchivo()?.let { estado.direccion = it } },
                relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp),
            ) {
                AioIcono(AioIconos.Carpeta, AioColores.Texto, 15.dp)
                Texto("Elegir archivo…", texto(13.sp), sinCorte = true)
            }
            Boton(
                Modifier.accion("confirmarFuente", 12.dp) {
                    if (estado.direccion.isNotBlank()) {
                        acciones.alAgregar(estado.direccion)
                        estado.direccion = ""
                        estado.agregando = false
                    }
                },
                fondo = acento, relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp),
            ) { Texto("Agregar", texto(13.sp, FontWeight.Bold), sinCorte = true) }
            Boton(Modifier.accion("cancelarFuente", 12.dp) { estado.agregando = false; estado.direccion = "" }, relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp)) {
                Texto("Cancelar", texto(13.sp), sinCorte = true)
            }
        }
    }
}

/** Fila de una fuente: punto verde o rojo, nombre y dirección, cuántos juegos (o el problema), interruptor y «⋮». */
@Composable
private fun FilaFuente(f: FuenteAjuste, estado: EstadoPaginaFuentes, acciones: AccionesFuentes) {
    val rojo = Color(0xFFFF6B6B)
    ColumnaCss(Modifier.fillMaxWidth().lineaAbajo()) {
        FilaCss(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 14.dp), separacion = 12.dp) {
            CajaCss(Modifier.flexCss(encoger = 0f).size(10.dp).clip(CircleShape).background(if (f.error) rojo else AioColores.Verde)) {}
            ColumnaCss(Modifier.pesoCss(1f), separacion = 2.dp) {
                Texto(if (f.favorita) "${f.nombre} ★" else f.nombre, texto(14.sp, FontWeight.Bold), lineas = 1)
                Texto(f.direccion, texto(12.sp, color = AioColores.Apagado), lineas = 1)
            }
            val estilo = texto(12.sp, FontWeight.SemiBold, if (f.error) rojo else AioColores.Verde)
            if (f.error) {
                Texto(
                    "${f.detalle} · Ver detalle", estilo,
                    Modifier.accion("fuente:${f.id}:detalle", 6.dp) { estado.detalle = if (estado.detalle == f.id) null else f.id },
                    sinCorte = true,
                )
            } else {
                Texto(f.detalle, estilo, sinCorte = true)
            }
            Interruptor(f.activa, Modifier.accion("fuente:${f.id}:activa", 13.dp) { acciones.alActivar(f, !f.activa) })
            CajaCss(
                Modifier.medida("caja", "ib").flexCss(encoger = 0f).size(32.dp)
                    .accion("fuente:${f.id}:menu", 12.dp) { estado.menu = if (estado.menu == f.id) null else f.id }
                    .clip(RoundedCornerShape(12.dp)),
                alineacion = Alignment.Center,
            ) { AioIcono(AioIconos.i054, AioColores.TextoSecundario, 17.dp) }
        }
        if (estado.detalle == f.id && f.informe != null) {
            Texto(
                f.informe, texto(12.sp, color = AioColores.TextoSecundario, interlineado = 17.sp),
                Modifier.fillMaxWidth().padding(start = 36.dp, end = 14.dp, bottom = 12.dp),
            )
        }
        if (estado.menu == f.id) {
            ColumnaCss(Modifier.fillMaxWidth().padding(start = 36.dp, end = 14.dp, bottom = 12.dp), separacion = 8.dp) {
                FilaCss(separacion = 6.dp, envolver = true) {
                    Texto("Confianza:", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                    Confianzas.forEachIndexed { n, t ->
                        val elegido = f.confianza == n
                        Boton(
                            Modifier.accion("fuente:${f.id}:confianza:$n", 999.dp) { acciones.alConfianza(f, n) },
                            fondo = if (elegido) AioColores.Texto else AioColores.Boton, forma = RoundedCornerShape(999.dp),
                            relleno = PaddingValues(vertical = 6.dp, horizontal = 11.dp), clase = "chip",
                        ) { Texto(t, texto(12.sp, if (elegido) FontWeight.Bold else FontWeight.Normal, if (elegido) AioColores.Fondo else AioColores.TextoSecundario), sinCorte = true) }
                    }
                }
                FilaCss(separacion = 8.dp, envolver = true) {
                    MenuBoton(if (f.favorita) "Quitar de favorita" else "Hacer favorita", "fuente:${f.id}:favorita") { acciones.alFavorita(f) }
                    MenuBoton("Actualizar", "fuente:${f.id}:actualizar") { acciones.alActualizar(f) }
                    MenuBoton("Quitar fuente", "fuente:${f.id}:quitar", Color(0xFFFF8A8E)) { estado.menu = null; acciones.alQuitar(f) }
                }
            }
        }
    }
}

@Composable
private fun MenuBoton(t: String, clave: String, color: Color = AioColores.Texto, alElegir: () -> Unit) {
    Boton(Modifier.accion(clave, 12.dp, alElegir = alElegir), relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp)) {
        Texto(t, texto(13.sp, color = color), sinCorte = true)
    }
}
