package com.aio.juegos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.BarraProgreso
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.cajaCss
import com.aio.ui.contornoCss
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/** Qué se ve a la izquierda de Descargas. */
enum class ModoDescargas { Buscar, MisDescargas, MisFuentes }

/** Filtros de la búsqueda en tus fuentes. */
enum class FiltroBusqueda(val titulo: String) {
    SoloConfianza("Solo fuentes de confianza"), Portable("Portable"), Preinstalado("Preinstalado"), Espanol("Español"),
    MasReciente("Más reciente"),
}

/** Un resultado de buscar en tus fuentes. */
data class ResultadoBusqueda(
    val id: String,
    val titulo: String,
    /** «Mi fuente 1», «18.2 GB», «hace 3 días». */
    val datos: List<String>,
    /** Pastillas: «Preinstalado», «Español», «Actualización»… */
    val etiquetas: List<String>,
    /** «Detalles del archivo» (X): enlaces, fecha y qué tanto cuidado tener. */
    val detalles: List<String> = emptyList(),
)

/** Cómo va una descarga (para la tarjeta «Descargando» y «Mis descargas»). */
enum class EstadoFila { Descargando, Pausada, EnCola, Lista, Enviada, Error, Cancelada }

data class FilaDescarga(
    val id: String,
    val titulo: String,
    /** «62%». */
    val porcentaje: String,
    val avance: Float,
    /** «11.3 de 18.2 GB · faltan 3 min · …», «Listo · instalado en Juegos\Hades II». */
    val detalle: String,
    val estado: EstadoFila,
    val instalable: Boolean = false,
)

/** Una descarga guardada para después. */
data class FilaDespues(val id: String, val titulo: String)

/** Una de tus fuentes (tarjeta y «Mis fuentes»). */
data class FilaFuente(
    val id: String,
    val nombre: String,
    val direccion: String,
    /** «8 420 juegos · hace 2 h» o el problema. */
    val detalle: String,
    val error: Boolean = false,
    /** 0 Confiable, 1 Sin evaluar, 2 Con precaución, 3 No confiable. */
    val confianza: Int = 1,
    val favorita: Boolean = false,
    val activa: Boolean = true,
)

/** Lo que se elige en Descargas mientras AIO está abierto. */
class EstadoDescargas {
    var modo by mutableStateOf(ModoDescargas.Buscar)
    var busqueda by mutableStateOf("")
    var filtros by mutableStateOf(emptySet<FiltroBusqueda>())
    /** El resultado con «Detalles del archivo» abiertos (X). */
    var detalle by mutableStateOf<String?>(null)
    val pedirBusqueda = FocusRequester()

    fun alternar(f: FiltroBusqueda) {
        filtros = if (f in filtros) filtros - f else filtros + f
    }
}

/** Lo que hacen los botones de Descargas. */
class AccionesDescargas(
    val alDescargar: (ResultadoBusqueda) -> Unit = {},
    val alPausar: (FilaDescarga) -> Unit = {},
    val alReanudar: (FilaDescarga) -> Unit = {},
    val alCancelar: (FilaDescarga) -> Unit = {},
    val alQuitar: (FilaDescarga) -> Unit = {},
    val alInstalar: (FilaDescarga) -> Unit = {},
    val alAbrirCarpeta: (FilaDescarga) -> Unit = {},
    val alDescargarDespues: (FilaDespues) -> Unit = {},
    val alQuitarDespues: (FilaDespues) -> Unit = {},
    val alAgregarFuente: () -> Unit = {},
    val alActualizarFuente: (FilaFuente) -> Unit = {},
    val alConfianza: (FilaFuente, Int) -> Unit = { _, _ -> },
    val alFavorita: (FilaFuente) -> Unit = {},
)

private val PistasDescargas = listOf(Pista("A", "Descargar"), Pista("X", "Detalles del archivo"), Pista("Y", "Buscar"), Pista("B", "Atrás"))

private val Confianzas = listOf("Confiable", "Sin evaluar", "Con precaución", "No confiable")

/** Clave de enfoque de un resultado. */
fun claveResultado(r: ResultadoBusqueda) = "resultado:${r.id}"

/**
 * Descargas (ilustración: JuegosDescargas.dc.html): a la izquierda Buscar en tus fuentes, Mis descargas o Mis fuentes;
 * a la derecha lo que se está descargando y tus fuentes. [enfocadoSinMapa]: el resultado enfocado en las capturas.
 */
@Composable
fun DescargasJuegos(
    estado: EstadoDescargas,
    resultados: List<ResultadoBusqueda>,
    enCurso: List<FilaDescarga>,
    /** «TorBox · 48 MB/s». */
    resumen: String?,
    fuentes: List<FilaFuente>,
    modifier: Modifier = Modifier,
    todas: List<FilaDescarga> = enCurso,
    despues: List<FilaDespues> = emptyList(),
    acciones: AccionesDescargas = AccionesDescargas(),
    /** En lugar de los resultados (sin fuentes, escribe algo, nada coincide). */
    aviso: String? = null,
    enfocadoSinMapa: Int? = null,
) {
    ColumnaCss(modifier) {
        FilaCss(
            Modifier.pesoCss(1f).fillMaxWidth().clipToBounds().verticalScroll(rememberScrollState())
                .padding(start = 32.dp, end = 32.dp, top = 6.dp, bottom = 16.dp),
            separacion = 20.dp,
            alinear = AlinearCss.Inicio,
            envolver = true,
        ) {
            ColumnaCss(Modifier.flexCss(crecer = 1f, base = 700.dp, minimo = 0.dp), separacion = 12.dp) {
                FilaCss(separacion = 8.dp, envolver = true) {
                    ModoDescargas.entries.forEach { m ->
                        val t = when (m) {
                            ModoDescargas.Buscar -> "Buscar"
                            ModoDescargas.MisDescargas -> "Mis descargas"
                            ModoDescargas.MisFuentes -> "Mis fuentes (${fuentes.size})"
                        }
                        ChipJuegos(t, estado.modo == m, Modifier.accion("modo:${m.name}", 999.dp) { estado.modo = m })
                    }
                }
                when (estado.modo) {
                    ModoDescargas.Buscar -> Buscar(estado, resultados, acciones, aviso, enfocadoSinMapa)
                    ModoDescargas.MisDescargas -> MisDescargas(todas, despues, acciones)
                    ModoDescargas.MisFuentes -> MisFuentes(fuentes, acciones)
                }
            }
            TarjetaDescargando(enCurso, resumen, fuentes, acciones)
        }
        FilaPistas(PistasDescargas)
    }
}

@Composable
private fun Buscar(estado: EstadoDescargas, resultados: List<ResultadoBusqueda>, acciones: AccionesDescargas, aviso: String?, enfocadoSinMapa: Int?) {
    val mapa = LocalMapaEnfoque.current
    val activa = estado.busqueda.isNotEmpty() || mapa?.enfocado == "buscarDescargas"
    // caja de 46 con borde de 2 (blanco mientras buscas)
    FilaCss(
        Modifier.fillMaxWidth().accion("buscarDescargas", 12.dp, anillo = false) { runCatching { estado.pedirBusqueda.requestFocus() } }
            .height(46.dp).cajaCss(AioColores.Tarjeta, 12.dp, 2.dp, if (activa) AioColores.Texto else Color.Transparent)
            .padding(horizontal = 14.dp),
        separacion = 8.dp,
    ) {
        AioIcono(AioIconos.Buscar, AioColores.Apagado, 18.dp)
        CampoTexto(
            estado.busqueda, estado.busqueda.ifEmpty { "Buscar en tus fuentes" },
            texto(14.sp, color = if (estado.busqueda.isEmpty()) AioColores.Apagado else AioColores.Texto),
            { estado.busqueda = it }, Modifier.pesoCss(1f), estado.pedirBusqueda,
        )
    }
    FilaCss(separacion = 8.dp, envolver = true) {
        FiltroBusqueda.entries.forEach { f ->
            val on = f in estado.filtros
            Boton(
                Modifier.accion("filtroDescargas:${f.name}", 999.dp) { estado.alternar(f) },
                clase = "chip",
                fondo = if (on) Color(0xFF2A3142) else AioColores.Boton,
                forma = RoundedCornerShape(999.dp),
                relleno = PaddingValues(vertical = 7.dp, horizontal = 13.dp),
            ) { Texto(f.titulo, texto(13.sp, color = AioColores.TextoSecundario), sinCorte = true) }
        }
    }
    if (aviso != null) Texto(aviso, texto(14.sp, color = AioColores.Apagado), Modifier.padding(vertical = 6.dp))
    val acento = LocalAioTema.current.acento
    resultados.forEachIndexed { i, r ->
        val clave = claveResultado(r)
        val k = mapa?.enfocado as? String
        val enfocado = if (mapa != null) k == clave || k?.startsWith("$clave:") == true else i == enfocadoSinMapa
        FilaCss(
            Modifier.fillMaxWidth().accion(clave, 12.dp, anillo = false) { acciones.alDescargar(r) }
                .let { if (enfocado) it.contornoCss(3.dp, Color.White, 12.dp, 2.dp) else it }
                .clip(RoundedCornerShape(12.dp)).background(if (enfocado) AioColores.Boton else AioColores.Tarjeta)
                .padding(vertical = 12.dp, horizontal = 14.dp),
            separacion = 14.dp,
        ) {
            ColumnaCss(Modifier.pesoCss(1f), separacion = 5.dp) {
                Texto(r.titulo, texto(14.sp, FontWeight.Bold))
                FilaCss(separacion = 10.dp, envolver = true) {
                    r.datos.forEach { Texto(it, texto(12.sp, color = AioColores.Apagado), sinCorte = true) }
                    r.etiquetas.forEach { e ->
                        CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Circulo).padding(vertical = 2.dp, horizontal = 8.dp)) {
                            Texto(e, texto(11.sp, color = AioColores.Apagado), sinCorte = true)
                        }
                    }
                }
                if (estado.detalle == r.id) ColumnaCss(Modifier.padding(top = 4.dp), separacion = 3.dp) {
                    r.detalles.forEach { Texto(it, texto(12.sp, color = AioColores.TextoSecundario)) }
                }
            }
            Boton(Modifier.accion("$clave:descargar", 12.dp) { acciones.alDescargar(r) }, fondo = acento) {
                AioIcono(AioIconos.Descargar, AioColores.Texto, 16.dp)
                Texto("Descargar", texto(14.sp, FontWeight.Bold), sinCorte = true)
            }
        }
    }
    Texto(
        "Las fuentes son archivos JSON que tú agregas en Configuración → Juegos → Descarga de juegos de otras fuentes " +
            "(igual que en Hydra). AIO no trae fuentes propias.",
        texto(12.sp, color = AioColores.Apagado),
    )
}

/** Todas tus descargas (las que van, las que esperan y las terminadas) y las guardadas para después. */
@Composable
private fun MisDescargas(todas: List<FilaDescarga>, despues: List<FilaDespues>, acciones: AccionesDescargas) {
    val acento = LocalAioTema.current.acento
    if (todas.isEmpty()) Texto("Todavía no has descargado nada. Busca un juego en tus fuentes o en Descubrir.", texto(14.sp, color = AioColores.Apagado), Modifier.padding(vertical = 6.dp))
    todas.forEach { f ->
        FilaCss(
            Modifier.fillMaxWidth().accion("trabajo:${f.id}", 12.dp) {
                when (f.estado) {
                    EstadoFila.Descargando, EstadoFila.EnCola -> acciones.alPausar(f)
                    EstadoFila.Pausada, EstadoFila.Error -> acciones.alReanudar(f)
                    EstadoFila.Lista -> if (f.instalable) acciones.alInstalar(f) else acciones.alAbrirCarpeta(f)
                    else -> {}
                }
            }.clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).padding(vertical = 12.dp, horizontal = 14.dp),
            separacion = 14.dp,
        ) {
            ColumnaCss(Modifier.pesoCss(1f), separacion = 6.dp) {
                FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                    Texto(f.titulo, texto(14.sp, FontWeight.SemiBold), Modifier.pesoCss(1f), lineas = 1)
                    Texto(f.porcentaje, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                }
                BarraProgreso(f.avance, Modifier.fillMaxWidth(), alto = 6.dp)
                Texto(f.detalle, texto(12.sp, color = if (f.estado == EstadoFila.Error) AioColores.Naranja else AioColores.Apagado))
            }
            when (f.estado) {
                EstadoFila.Descargando, EstadoFila.EnCola -> {
                    BotonChico("Pausar", "trabajo:${f.id}:pausar") { acciones.alPausar(f) }
                    BotonChico("Cancelar", "trabajo:${f.id}:cancelar") { acciones.alCancelar(f) }
                }
                EstadoFila.Pausada -> {
                    BotonChico("Reanudar", "trabajo:${f.id}:reanudar") { acciones.alReanudar(f) }
                    BotonChico("Cancelar", "trabajo:${f.id}:cancelar") { acciones.alCancelar(f) }
                }
                EstadoFila.Error -> {
                    BotonChico("Reintentar", "trabajo:${f.id}:reanudar") { acciones.alReanudar(f) }
                    BotonChico("Quitar", "trabajo:${f.id}:quitar") { acciones.alQuitar(f) }
                }
                EstadoFila.Lista -> {
                    if (f.instalable) Boton(Modifier.accion("trabajo:${f.id}:instalar", 12.dp) { acciones.alInstalar(f) }, fondo = acento) {
                        Texto("Instalar", texto(14.sp, FontWeight.Bold), sinCorte = true)
                    }
                    BotonChico("Abrir carpeta", "trabajo:${f.id}:carpeta") { acciones.alAbrirCarpeta(f) }
                    BotonChico("Quitar", "trabajo:${f.id}:quitar") { acciones.alQuitar(f) }
                }
                EstadoFila.Enviada, EstadoFila.Cancelada -> BotonChico("Quitar", "trabajo:${f.id}:quitar") { acciones.alQuitar(f) }
            }
        }
    }
    if (despues.isNotEmpty()) {
        Texto("Descargar después", texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario), Modifier.padding(top = 6.dp))
        despues.forEach { d ->
            FilaCss(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).padding(vertical = 12.dp, horizontal = 14.dp),
                separacion = 14.dp,
            ) {
                Texto(d.titulo, texto(14.sp, FontWeight.SemiBold), Modifier.pesoCss(1f), lineas = 1)
                Boton(Modifier.accion("despues:${d.id}:descargar", 12.dp) { acciones.alDescargarDespues(d) }, fondo = acento) {
                    AioIcono(AioIconos.Descargar, AioColores.Texto, 16.dp)
                    Texto("Descargar", texto(14.sp, FontWeight.Bold), sinCorte = true)
                }
                BotonChico("Quitar", "despues:${d.id}:quitar") { acciones.alQuitarDespues(d) }
            }
        }
    }
}

/** Tus fuentes: qué tanto confías en cada una, cuál es la favorita y actualizarlas. Agregar y quitar, en Configuración. */
@Composable
private fun MisFuentes(fuentes: List<FilaFuente>, acciones: AccionesDescargas) {
    if (fuentes.isEmpty()) Texto("Todavía no tienes fuentes.", texto(14.sp, color = AioColores.Apagado), Modifier.padding(vertical = 6.dp))
    fuentes.forEach { f ->
        ColumnaCss(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).padding(vertical = 12.dp, horizontal = 14.dp),
            separacion = 8.dp,
        ) {
            FilaCss(Modifier.fillMaxWidth(), separacion = 14.dp) {
                ColumnaCss(Modifier.pesoCss(1f), separacion = 3.dp) {
                    Texto(f.nombre, texto(14.sp, FontWeight.Bold), lineas = 1)
                    Texto(f.direccion, texto(12.sp, color = AioColores.Apagado), lineas = 1)
                    Texto(f.detalle, texto(12.sp, color = if (f.error) AioColores.Naranja else AioColores.Apagado), lineas = 2)
                }
                BotonChico(if (f.favorita) "★ Favorita" else "Favorita", "fuente:${f.id}:favorita") { acciones.alFavorita(f) }
                BotonChico("Actualizar", "fuente:${f.id}:actualizar") { acciones.alActualizarFuente(f) }
            }
            FilaCss(separacion = 6.dp, envolver = true) {
                Confianzas.forEachIndexed { n, t ->
                    ChipJuegos(
                        t, f.confianza == n, Modifier.accion("fuente:${f.id}:confianza:$n", 999.dp) { acciones.alConfianza(f, n) },
                        relleno = PaddingValues(vertical = 6.dp, horizontal = 11.dp), tamano = 12.sp,
                    )
                }
            }
        }
    }
    Boton(Modifier.accion("agregarFuenteLista", 12.dp, alElegir = acciones.alAgregarFuente)) {
        AioIcono(AioIconos.i053, AioColores.Texto, 16.dp)
        Texto("Agregar o quitar fuentes", texto(14.sp), sinCorte = true)
    }
}

/** «.smb» de esta pantalla: 12 px, relleno 7×11, radio 10. */
@Composable
private fun BotonChico(t: String, clave: String, alElegir: () -> Unit) {
    Boton(
        Modifier.accion(clave, 10.dp, alElegir = alElegir),
        forma = RoundedCornerShape(10.dp), relleno = PaddingValues(vertical = 7.dp, horizontal = 11.dp), clase = "smb",
    ) { Texto(t, texto(12.sp, color = AioColores.TextoVidrio), sinCorte = true) }
}

/** «Descargando»: lo que va (y lo último que terminó) y tus fuentes con «Agregar fuente». */
@Composable
private fun TarjetaDescargando(enCurso: List<FilaDescarga>, resumen: String?, fuentes: List<FilaFuente>, acciones: AccionesDescargas) {
    ColumnaCss(Modifier.flexCss(crecer = 0f, encoger = 1f, base = 380.dp, minimo = 300.dp).tarjeta().padding(18.dp)) {
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            Texto("Descargando", titulo(18.sp), sinCorte = true)
            resumen?.let { Texto(it, texto(12.sp, color = AioColores.Apagado), sinCorte = true) }
        }
        if (enCurso.isEmpty()) {
            Texto("No hay descargas en curso.", texto(12.sp, color = AioColores.Apagado), Modifier.padding(vertical = 12.dp))
        }
        enCurso.forEach { f ->
            // padding 12 0 y border-bottom de 1 (la raya ocupa su propio pixel abajo)
            ColumnaCss(Modifier.fillMaxWidth().bordeAbajo().padding(top = 12.dp, bottom = 13.dp), separacion = 6.dp) {
                FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                    Texto(f.titulo, texto(14.sp, FontWeight.SemiBold), Modifier.pesoCss(1f), lineas = 1)
                    Texto(f.porcentaje, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                }
                BarraProgreso(f.avance, Modifier.fillMaxWidth(), alto = 6.dp)
                Texto(f.detalle, texto(12.sp, color = if (f.estado == EstadoFila.Error) AioColores.Naranja else AioColores.Apagado))
            }
        }
        ColumnaCss(Modifier.fillMaxWidth().padding(top = 12.dp), separacion = 8.dp) {
            Texto("Mis fuentes", texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
            val buenas = fuentes.filter { it.activa && !it.error }
            buenas.forEachIndexed { i, f ->
                FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                    Texto(f.nombre, texto(12.sp), lineas = 1)
                    // la unidad («juegos») solo en el primer renglón
                    Texto(if (i == 0) f.detalle else f.detalle.replaceFirst(" juegos", ""), texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                }
            }
            Boton(
                Modifier.fillMaxWidth().padding(top = 6.dp).accion("agregarFuente", 12.dp, alElegir = acciones.alAgregarFuente),
                justificar = Justificar.Centro,
            ) {
                AioIcono(AioIconos.i053, AioColores.Texto, 16.dp)
                Texto("Agregar fuente", texto(14.sp), sinCorte = true)
            }
        }
    }
}

/** border-bottom: 1px solid #232A39. */
private fun Modifier.bordeAbajo(): Modifier = this.drawBehind {
    val g = 1.dp.toPx()
    drawRect(AioColores.Circulo, topLeft = Offset(0f, size.height - g), size = Size(size.width, g))
}
